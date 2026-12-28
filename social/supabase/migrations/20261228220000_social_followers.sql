begin;
alter table nuvio.inbox add column follower text, add column follow_slug text;

-- A complete authenticated snapshot, including the empty set. Never infer
-- removals from a missing page or notify for the initial list.
create table nuvio.follower_state (
 recipient text primary key,
 checked_at timestamptz not null,
 ids text[] not null
);
revoke all on nuvio.follower_state from public,anon,authenticated,service_role;

create function public.social_followers(p_owner text,p_checked timestamptz,p_followers jsonb)
returns boolean language plpgsql security definer set search_path='' as $$
declare
 previous nuvio.follower_state;
 current_ids text[];
 changed boolean := false;
begin
 if p_owner is null or p_owner='' or p_checked is null or
    jsonb_typeof(p_followers) is distinct from 'object' then raise exception 'invalid snapshot'; end if;
 perform pg_advisory_xact_lock(hashtext('followers:' || p_owner));
 select * into previous from nuvio.follower_state where recipient=p_owner;
 if previous.checked_at >= p_checked then return false; end if;
 current_ids := array(select jsonb_object_keys(p_followers) order by 1);
 if previous.recipient is not null then
   -- A renamed account keeps its notification. An unfollow disables the action.
   update nuvio.inbox n set follow_slug=p_followers->n.follower->>'slug',
     actor=coalesce(p_followers->n.follower->>'name',n.actor)
   where n.recipient=p_owner and n.follow_slug is not null and (
     n.follow_slug is distinct from p_followers->n.follower->>'slug' or
     n.actor is distinct from p_followers->n.follower->>'name');
   changed := found;
   insert into nuvio.inbox(id,recipient,actor,follower,follow_slug,sent)
     select gen_random_uuid(),p_owner,f.value->>'name',f.key,f.value->>'slug',p_checked
     from jsonb_each(p_followers) f
     where not exists(select from unnest(previous.ids) old(id) where old.id=f.key)
     order by f.key limit 50;
   changed := changed or found;
 end if;
 insert into nuvio.follower_state values(p_owner,p_checked,current_ids)
 on conflict(recipient) do update set checked_at=excluded.checked_at,ids=excluded.ids;
 return changed;
end $$;
revoke all on function public.social_followers from public,anon,authenticated;
grant execute on function public.social_followers to service_role;

-- Only clients that advertise support should render follower notices.
create function nuvio.social_inbox(p_owner text,p_full boolean,p_followers boolean) returns jsonb
language sql stable set search_path='' as $$
 select jsonb_build_object('unread',exists(select from nuvio.inbox where recipient=p_owner and read_at is null and (p_followers or follower is null)))
 || case when p_full then jsonb_build_object('inbox',coalesce((
   select jsonb_agg(jsonb_build_object(
     'id',n.id,'follower',n.follower,'slug',n.follow_slug,'kind',case when n.follower is not null then 'follow' when n.gid is null then 'session' else 'group' end,
     'group',n.gid,'title',coalesce(n.title,l.title),'actor',n.actor,'read',n.read_at is not null,
     'minutes',floor(extract(epoch from now()-n.sent)/60)::bigint,
     'active',m.member_id is not null or l.id is not null
   ) order by n.sent desc,n.id)
   from nuvio.inbox n
   left join nuvio.watch_members m on m.member_id=n.id and m.account=p_owner and not m.accepted
   left join nuvio.room_invites i on i.id=n.id and i.recipient=p_owner and i.pending and i.sent>now()-interval '5 minutes'
   left join nuvio.rooms l on l.id=i.room and l.touched>now()-interval '2 minutes'
   where n.recipient=p_owner and (p_followers or n.follower is null)
 ),'[]'::jsonb)) else '{}'::jsonb end
$$;
revoke all on function nuvio.social_inbox(text,boolean,boolean) from public,anon,authenticated,service_role;

create or replace function public.social_room(p_ticket uuid,p_action text,p_data jsonb)
returns jsonb language plpgsql security definer set search_path='' as $$
declare
 s nuvio.room_sessions; me nuvio.room_people; r nuvio.rooms; target text; dest uuid;
 incoming jsonb; members jsonb; invites jsonb; messages jsonb; statuses jsonb;
 utterance text := btrim(p_data->>'body'); native text := p_data->>'playback';
begin
 select * into s from nuvio.room_sessions where ticket=p_ticket and expires>now();
 if not found then return '{"error":"session"}'; end if;
 insert into nuvio.room_people(owner,username,photo,watching,playing_together)
 values(s.owner,s.username,s.photo,coalesce((p_data->>'watching')::boolean,false),coalesce((p_data->>'party')::boolean,false))
 on conflict(owner) do update set seen=now(),username=excluded.username,photo=excluded.photo,
    watching=excluded.watching,playing_together=excluded.playing_together
 returning * into me;
 select * into r from nuvio.rooms where id=me.room;
 if r.touched<now()-interval '2 minutes' then
   delete from nuvio.rooms where id=r.id and touched<now()-interval '2 minutes';
   r:=null;
 end if;
 if p_action='create' and r.id is null then
   insert into nuvio.rooms(host) values(s.owner) returning * into r;
   update nuvio.room_people set room=r.id where owner=s.owner;
 elsif p_action in ('accept','join') then
   if r.id is not null then return '{"error":"busy"}'; end if;
   if p_action='accept' then
     select room into dest from nuvio.room_invites where recipient=s.owner and pending
       and id=(p_data->>'id')::uuid and sent>now()-interval '5 minutes' for update;
   else
     if me.last_join>now()-interval '3 seconds' then return '{"error":"slow"}'; end if;
     update nuvio.room_people set last_join=now() where owner=s.owner;
     select id into dest from nuvio.rooms where code=upper(p_data->>'code');
   end if;
   select * into r from nuvio.rooms where id=dest and touched>now()-interval '2 minutes' for update;
   if not found then return '{"error":"expired"}'; end if;
   if s.owner=any(r.removed_accounts) then return '{"error":"removed"}'; end if;
   update nuvio.room_people set room=null where room=r.id and seen<now()-interval '2 minutes';
   if (select count(*) from nuvio.room_people where room=r.id)>=12 then return '{"error":"full"}'; end if;
   update nuvio.room_people set room=r.id where owner=s.owner;
   update nuvio.inbox set read_at=now() where recipient=s.owner and read_at is null and id in
     (select id from nuvio.room_invites where recipient=s.owner and room=r.id);
   update nuvio.room_invites set pending=false where recipient=s.owner and room=r.id;
 elsif p_action='decline' then
   update nuvio.room_invites set pending=false where recipient=s.owner and id=(p_data->>'id')::uuid;
   update nuvio.inbox set read_at=now() where recipient=s.owner and gid is null and id=(p_data->>'id')::uuid and read_at is null;
 elsif p_action='inbox_read' then
   -- Only acknowledge the IDs displayed, preserving concurrent deliveries.
   update nuvio.inbox set read_at=now() where recipient=s.owner and read_at is null
     and id::text=any(string_to_array(left(p_data->>'ids',1850),','));
 elsif p_action<>'poll' then
   if r.id is null or r.id::text is distinct from p_data->>'room' then return '{"error":"expired"}'; end if;
   if p_action='leave' then
     if r.host=s.owner then delete from nuvio.rooms where id=r.id;
     else update nuvio.room_people set room=null where owner=s.owner; end if;
     r:=null;
   elsif p_action='chat' then
     if me.last_chat>now()-interval '800 milliseconds' then return '{"error":"slow"}'; end if;
     if length(utterance) between 1 and 300 and r.playback is null then
       insert into nuvio.room_chat(room,username,body) values(r.id,s.username,utterance);
       update nuvio.room_people set last_chat=now() where owner=s.owner;
     end if;
   elsif r.host<>s.owner then return '{"error":"host"}';
   elsif p_action='publish' then
     if native is null or native !~ '^[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{6}$' then return '{"error":"code"}'; end if;
     update nuvio.rooms set playback=native,title=left(p_data->>'title',180),
       poster=case when p_data->>'poster' like 'https://image.tmdb.org/%' then left(p_data->>'poster',500) end
       where id=r.id returning * into r;
   elsif p_action in ('invite','cancel') then
     target:=s.friends->>lower(p_data->>'slug');
     if target is null or target=s.owner then return '{"error":"friend"}'; end if;
     if target=any(r.removed_accounts) then return '{"error":"removed"}'; end if;
     if p_action='cancel' then
       update nuvio.room_invites set pending=false where room=r.id and recipient=target;
     else
       if exists(select from nuvio.room_people where owner=target and room=r.id) then return '{"error":"busy"}'; end if;
       insert into nuvio.room_limits values(s.owner,target,now())
       on conflict(sender,recipient) do update set last_sent=now()
       where nuvio.room_limits.last_sent<now()-interval '30 seconds';
       if not found then return '{"error":"slow"}'; end if;
       insert into nuvio.room_invites(room,recipient) values(r.id,target)
       on conflict(room,recipient) do update set sent=now(),pending=true,id=gen_random_uuid()
       where nuvio.room_invites.sent<now()-interval '30 seconds' returning id into dest;
       if not found then return '{"error":"slow"}'; end if;
       insert into nuvio.inbox(id,recipient,actor,title) values(dest,target,s.username,r.title);
     end if;
   else return '{"error":"action"}'; end if;
 end if;
 if r.id is not null then
   if r.host=s.owner then update nuvio.rooms set touched=now() where id=r.id; end if;
   select jsonb_agg(jsonb_build_object('name',p.username,'photo',p.photo,'avatar',a.preferences->>'avatar',
     'host',p.owner=r.host,'self',p.owner=s.owner) order by (p.owner=r.host) desc,p.username)
   into members from nuvio.room_people p
   left join nuvio.friendship_trakt_identities t on t.trakt_id::text=p.owner
   left join nuvio.profiles a on a.owner=coalesce(t.owner,p.owner)
   where p.room=r.id and p.seen>now()-interval '2 minutes';
   if r.playback is null then
     select jsonb_agg(jsonb_build_object('name',m.username,'body',m.body) order by m.id) into messages
     from (select * from nuvio.room_chat where room=r.id order by id desc limit 50) m;
   end if;
   if r.host=s.owner then
     select jsonb_agg(f.key) into invites from jsonb_each_text(s.friends) f join nuvio.room_invites i
       on i.recipient=f.value where i.room=r.id and i.pending and i.sent>now()-interval '5 minutes';
   end if;
 end if;
 select jsonb_agg(jsonb_build_object('id',i.id,'read',exists(select from nuvio.inbox n where n.id=i.id and n.read_at is not null),'name',p.username,'title',l.title,'poster',l.poster)
   order by i.sent desc) into incoming from nuvio.room_invites i join nuvio.rooms l on l.id=i.room
   join nuvio.room_people p on p.owner=l.host where i.recipient=s.owner and i.pending
   and i.sent>now()-interval '5 minutes' and l.touched>now()-interval '2 minutes';
 if p_data->>'directory'='true' then
   select jsonb_object_agg(f.key,jsonb_build_object('status',case
     when p.seen is null or p.seen<now()-interval '45 seconds' then 'offline'
     when p.room=r.id then 'here' when p.room is not null or p.playing_together then 'room'
     when p.watching then 'watching' else 'online' end,'avatar',a.preferences->>'avatar','photo',p.photo))
   into statuses from jsonb_each_text(s.friends) f left join nuvio.room_people p on p.owner=f.value
     left join nuvio.friendship_trakt_identities t on t.trakt_id::text=f.value
     left join nuvio.profiles a on a.owner=coalesce(t.owner,f.value);
 end if;
 return jsonb_build_object('room',r.id,'host',s.owner=r.host,'code',r.code,'playback',r.playback,
   'removedRoom',me.removed_room,'transferred',r.transferred,
   'groupId',(select w.id from nuvio.watch_groups w join nuvio.watch_members m on m.gid=w.id
      where w.room=r.id and m.account=s.owner and m.accepted),
   'members',members,'sent',invites,'messages',messages,'incoming',incoming,'friends',statuses) || nuvio.social_inbox(s.owner,p_data->>'inbox'='true' or p_action='inbox_read',coalesce(p_data->>'followers'='true',false));
end $$;
revoke all on function public.social_room from public;
grant execute on function public.social_room to anon,authenticated,service_role;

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
     -- Only catalogue references are shared. Never store a client-supplied URL.
     if coalesce(p_data->>'cover','') !~ '^($|tt[0-9]{1,12}|/[A-Za-z0-9_-]{1,100}[.](jpg|png|webp))$'
        or coalesce(p_data->>'picture','') !~ '^($|tt[0-9]{1,12}|/[A-Za-z0-9_-]{1,100}[.](jpg|png|webp)|avatar:[A-Za-z0-9_-]{1,100})$'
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
drop function nuvio.social_inbox(text,boolean);
commit;
