begin;

-- The group owns the object, independently of any personal profile.
create function nuvio.retire_group_photo() returns trigger
language plpgsql security definer set search_path='' as $$
begin
 if old.picture like 'r2:%' and (tg_op='DELETE' or old.picture is distinct from new.picture) then
   update nuvio.social_avatars set delete_after=now()
     where owner='group:'||old.id::text and 'r2:'||object_id::text=old.picture and delete_after is null;
 end if;
 return null;
end $$;
revoke all on function nuvio.retire_group_photo from public,anon,authenticated,service_role;
create trigger retire_group_photo after update of picture or delete on nuvio.watch_groups
for each row execute function nuvio.retire_group_photo();

create function public.social_group_photo_prepare(p_ticket uuid,p_group uuid) returns uuid
language plpgsql security definer set search_path='' as $$
declare
 k uuid;
 ref text := 'group:'||p_group::text;
begin
 perform 1 from nuvio.watch_groups g join nuvio.room_sessions s on s.owner=g.owner
 where g.id=p_group and s.ticket=p_ticket and s.expires>now() for update of g;
 if not found then return null; end if;
 if exists(select from nuvio.social_avatars where owner=ref and created_at>now()-interval '5 seconds')
    or (select count(*) from nuvio.social_avatars where owner=ref) >= 8 then return null; end if;
 insert into nuvio.social_avatars(owner) values(ref) returning object_id into k;
 return k;
end $$;

create function public.social_group_photo_commit(p_ticket uuid,p_group uuid,p_cover text,p_id uuid,p_file text)
returns boolean language plpgsql security definer set search_path='' as $$
begin
 if p_cover is null or p_cover !~ '^($|tt[0-9]{1,12}|/[A-Za-z0-9_-]{1,100}[.](jpg|png|webp))$'
 then return false; end if;
 perform 1 from nuvio.watch_groups g join nuvio.room_sessions s on s.owner=g.owner
 where g.id=p_group and s.ticket=p_ticket and s.expires>now() for update of g;
 if not found then return false; end if;
 if p_id is not null then
   if p_file is null or length(p_file) not between 1 and 128 then return false; end if;
   update nuvio.social_avatars set delete_after=null,file_id=p_file
   where owner='group:'||p_group::text and object_id=p_id and delete_after>now();
   if not found then return false; end if;
 elsif p_file is not null then return false;
 end if;
 update nuvio.watch_groups set cover=nullif(p_cover,''),picture='r2:'||p_id::text where id=p_group;
 return true;
end $$;
revoke all on function public.social_group_photo_prepare,public.social_group_photo_commit from public,anon,authenticated;
grant execute on function public.social_group_photo_prepare,public.social_group_photo_commit to service_role;

create or replace function public.social_group(p_ticket uuid,p_action text,p_data jsonb)
returns jsonb language plpgsql security definer set search_path='' as $$
declare
 s nuvio.room_sessions; g nuvio.watch_groups; r nuvio.rooms;
 gid_in uuid := (p_data->>'group')::uuid;
 label text := btrim(p_data->>'name'); target text; successor text;
 kind_in text := p_data->>'kind'; media_in text := p_data->>'media';
 result jsonb := '{}'; listing jsonb; joined boolean;
begin
 select * into s from nuvio.room_sessions where ticket=p_ticket and expires>now();
 if not found then return '{"error":"session"}'; end if;
 if p_action='group_create' then
   if coalesce(length(label),0) not between 1 and 48 then return '{"error":"name"}'; end if;
   perform pg_advisory_xact_lock(hashtext(s.owner));
   if (select count(*) from nuvio.watch_groups where owner=s.owner)>=20 then return '{"error":"limit"}'; end if;
   insert into nuvio.watch_groups(owner,name) values(s.owner,label) returning id into gid_in;
   insert into nuvio.watch_members(gid,account,username,accepted) values(gid_in,s.owner,s.username,true);
 elsif p_action<>'group_list' then
   select * into g from nuvio.watch_groups where id=gid_in for update;
   select accepted into joined from nuvio.watch_members where gid=gid_in and account=s.owner;
   if joined is null then return '{"error":"membership"}'; end if;
   if p_action in ('group_accept','group_leave') and p_data ? 'invite' and
     (joined or not exists(select from nuvio.watch_members where gid=gid_in and account=s.owner
       and member_id::text=p_data->>'invite')) then return '{"error":"expired"}'; end if;
   if not joined and p_action in ('group_accept','group_leave') then
     update nuvio.inbox set read_at=now() where recipient=s.owner and gid=gid_in and read_at is null;
   end if;
   select * into r from nuvio.rooms where id=g.room and touched>now()-interval '2 minutes';
   if p_action='group_accept' and not joined then
     -- Only acceptance clears the restriction. Declining or cancelling keeps it.
     delete from nuvio.watch_removals where gid=gid_in and account=s.owner;
     update nuvio.rooms set removed_accounts=array_remove(removed_accounts,s.owner)
       where id=g.room and s.owner=any(removed_accounts);
     update nuvio.watch_members set accepted=true,username=s.username where gid=gid_in and account=s.owner;
   elsif p_action='group_leave' then
     if r.id is not null and (g.owner=s.owner or exists(select from nuvio.room_people where owner=s.owner and room=r.id))
       then return '{"error":"active"}'; end if;
     delete from nuvio.room_invites where room=g.room and recipient=s.owner;
     if g.owner=s.owner then delete from nuvio.watch_groups where id=gid_in;
     else delete from nuvio.watch_members where gid=gid_in and account=s.owner; end if;
   elsif not joined then return '{"error":"membership"}';
   elsif p_action='group_appearance' then
     if g.owner<>s.owner then return '{"error":"owner"}'; end if;
     -- A cover edit may preserve the current photo, never attach another group's file.
     if coalesce(p_data->>'cover','') !~ '^($|tt[0-9]{1,12}|/[A-Za-z0-9_-]{1,100}[.](jpg|png|webp))$'
        or (p_data->>'picture' is distinct from g.picture and coalesce(p_data->>'picture','') !~ '^($|tt[0-9]{1,12}|/[A-Za-z0-9_-]{1,100}[.](jpg|png|webp)|avatar:[A-Za-z0-9_-]{1,100})$')
       then return '{"error":"appearance"}'; end if;
     update nuvio.watch_groups set cover=nullif(p_data->>'cover',''),picture=nullif(p_data->>'picture','')
       where id=gid_in;
   elsif p_action='group_remove_member' then
     if g.owner<>s.owner then return '{"error":"owner"}'; end if;
     select account into target from nuvio.watch_members
       where gid=gid_in and accepted and account<>g.owner and member_id::text=p_data->>'memberId';
     if not found then return '{"error":"missing_member"}'; end if;
     insert into nuvio.watch_removals(gid,account) values(gid_in,target) on conflict do nothing;
     -- Lock the participant before the lobby, matching the join and accept paths.
     if g.room is not null then
       perform 1 from nuvio.room_people where owner=target for update;
       delete from nuvio.room_invites where room=g.room and recipient=target;
       select * into r from nuvio.rooms where id=g.room for update;
       if found then
         update nuvio.rooms set removed_accounts=array_append(removed_accounts,target) where id=r.id;
         update nuvio.room_people set room=null,removed_room=r.id,playing_together=false
           where owner=target and room=r.id;
         if r.host=target then
           select p.owner into successor from nuvio.room_people p
             join nuvio.watch_members m on m.gid=g.id and m.account=p.owner and m.accepted
             where p.room=r.id and p.owner<>target and p.seen>now()-interval '2 minutes'
             order by (p.owner=g.owner) desc,p.seen desc,p.owner limit 1;
           if successor is null then
             delete from nuvio.rooms where id=r.id;
           else
             update nuvio.rooms set host=successor,transferred=true,touched=now() where id=r.id;
           end if;
         end if;
       end if;
     end if;
     delete from nuvio.watch_members where gid=gid_in and account=target;
   elsif p_action='group_invite' then
     target:=s.friends->>lower(p_data->>'slug');
     if target is null or target=s.owner then return '{"error":"friend"}'; end if;
     if g.owner<>s.owner and exists(select from nuvio.watch_removals where gid=gid_in and account=target)
       then return '{"error":"reinvite_owner"}'; end if;
     if (select count(*) from nuvio.watch_members where gid=gid_in)>=12 then return '{"error":"full"}'; end if;
     if exists(select from nuvio.watch_members where gid=gid_in and account=target) then return '{"error":"member"}'; end if;
     insert into nuvio.room_limits values(s.owner,target,now())
       on conflict(sender,recipient) do update set last_sent=now()
       where nuvio.room_limits.last_sent<now()-interval '30 seconds';
     if not found then return '{"error":"slow"}'; end if;
     with invited as (
       insert into nuvio.watch_members(gid,account,username,accepted) values(gid_in,target,lower(p_data->>'slug'),false)
       returning member_id
     ) insert into nuvio.inbox(id,recipient,gid,actor,title) select member_id,target,gid_in,s.username,g.name from invited;
   elsif p_action='group_cancel' then
     if g.owner<>s.owner then return '{"error":"owner"}'; end if;
     delete from nuvio.watch_members where gid=gid_in and not accepted and username=p_data->>'slug';
   elsif p_action in ('group_add','group_remove','group_progress') then
     if coalesce(kind_in,'') not in ('movie','series') or coalesce(media_in,'') !~ '^[A-Za-z0-9_:-]{1,120}$'
       then return '{"error":"title"}'; end if;
     if p_action='group_remove' then
       delete from nuvio.watch_titles where gid=gid_in and kind=kind_in and media=media_in;
     elsif coalesce(length(label),0) not between 1 and 180 then return '{"error":"title"}';
     elsif p_action='group_add' then
       if (select count(*) from nuvio.watch_titles where gid=gid_in)>=100 then return '{"error":"limit"}'; end if;
       insert into nuvio.watch_titles(gid,kind,media,title) values(gid_in,kind_in,media_in,label) on conflict do nothing;
     else
       if r.host is distinct from s.owner or r.id::text is distinct from p_data->>'room' or r.playback is null
         or r.playback is distinct from p_data->>'playback' then return '{"error":"host"}'; end if;
       if coalesce(p_data->>'position','') !~ '^[0-9]{1,9}$' or coalesce(p_data->>'video','') !~ '^[A-Za-z0-9_:-]{1,180}$'
         or coalesce(p_data->>'season','') !~ '^[0-9]{0,5}$' or coalesce(p_data->>'episode','') !~ '^[0-9]{0,5}$'
         then return '{"error":"title"}'; end if;
       update nuvio.watch_groups set progress=jsonb_build_object('kind',kind_in,'media',media_in,'name',label,
         'video',p_data->>'video','season',p_data->>'season','episode',p_data->>'episode','position',p_data->>'position',
         'duration',case when p_data->>'duration' ~ '^[1-9][0-9]{0,11}$' then p_data->>'duration' end)
         where id=gid_in;
       return '{}';
     end if;
   elsif p_action in ('group_start','group_join') then
     result:=public.social_room(p_ticket,'poll',p_data);
     if result ? 'error' then return result; end if;
     if result->>'room' is not null or p_data->>'party'='true' then return '{"error":"busy"}'; end if;
     if p_action='group_start' then
       if r.id is not null then return '{"error":"active"}'; end if;
       if g.last_start>now()-interval '30 seconds' then return '{"error":"slow"}'; end if;
       result:=public.social_room(p_ticket,'create',p_data);
       if result ? 'error' then return result; end if;
       update nuvio.watch_groups set room=(result->>'room')::uuid,last_start=now() where id=gid_in;
       update nuvio.rooms set removed_accounts=array(
         select account from nuvio.watch_removals where gid=gid_in
       ) where id=(result->>'room')::uuid;
       with invited as (
         insert into nuvio.room_invites(room,recipient)
         select (result->>'room')::uuid,account from nuvio.watch_members where gid=gid_in and accepted and account<>s.owner
         returning id,recipient
       ) insert into nuvio.inbox(id,recipient,actor,title) select id,recipient,s.username,g.name from invited;
     else
       if r.id is null then return '{"error":"expired"}'; end if;
       result:=public.social_room(p_ticket,'join',p_data || jsonb_build_object('code',r.code));
       if result ? 'error' then return result; end if;
     end if;
   else return '{"error":"action"}'; end if;
 end if;
 select jsonb_agg(jsonb_build_object('id',w.id,'name',w.name,'owner',w.owner=s.owner,'accepted',m.accepted,
   'cover',w.cover,'picture',w.picture,'creator',creator.username,'room',l.id,'title',l.title,
   'removedFriends',case when m.accepted and w.id=gid_in then (
     select jsonb_agg(f.key order by f.key) from jsonb_each_text(s.friends) f
     join nuvio.watch_removals x on x.gid=w.id and x.account=f.value
   ) end,
   'members',case when m.accepted then (select jsonb_agg(jsonb_build_object('name',u.username,'owner',u.account=w.owner,
     'avatar',case when u.accepted then a.preferences->>'avatar' end,
     'photo',case when u.accepted then p.photo end,
     'memberId',case when w.owner=s.owner and u.accepted and u.account<>w.owner then u.member_id end,
     'self',u.account=s.owner,'accepted',u.accepted,'online',u.accepted and coalesce(p.seen>now()-interval '45 seconds',false),
     'aliases',(select jsonb_agg(f.key) from jsonb_each_text(s.friends) f where f.value=u.account))
     order by (u.account=w.owner) desc,u.username) from nuvio.watch_members u left join nuvio.room_people p on p.owner=u.account
     left join nuvio.friendship_trakt_identities ti on ti.trakt_id::text=u.account
     left join nuvio.profiles a on a.owner=coalesce(ti.owner,u.account)
     where u.gid=w.id and (u.accepted or w.owner=s.owner or exists(select from jsonb_each_text(s.friends) f where f.value=u.account))) end,
   'progress',case when m.accepted then w.progress end,
   'titles',case when m.accepted and w.id=gid_in then (select jsonb_agg(jsonb_build_object('kind',t.kind,'media',t.media,
     'name',t.title) order by t.added desc) from nuvio.watch_titles t where t.gid=w.id) end)
   order by m.accepted,(l.id is not null) desc,w.name,w.id) into listing
 from nuvio.watch_members m join nuvio.watch_groups w on w.id=m.gid
 join nuvio.watch_members creator on creator.gid=w.id and creator.account=w.owner
 left join nuvio.rooms l on m.accepted and l.id=w.room and l.touched>now()-interval '2 minutes'
 where m.account=s.owner;
 return result || jsonb_build_object('groups',coalesce(listing,'[]'),'selected',gid_in) || nuvio.social_inbox(s.owner,p_data->>'inbox'='true',coalesce(p_data->>'followers'='true',false));
end $$;
revoke all on function public.social_group from public;
grant execute on function public.social_group to anon,authenticated,service_role;
commit;
