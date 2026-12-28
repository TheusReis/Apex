begin;
-- Each accepted invitation gets its own id so a stale confirmation cannot
-- remove a new membership for the same account.
alter table nuvio.watch_members add column member_id uuid not null default gen_random_uuid() unique;

create or replace function public.social_group(p_ticket uuid,p_action text,p_data jsonb)
returns jsonb language plpgsql security definer set search_path='' as $$
declare
 s nuvio.room_sessions; g nuvio.watch_groups; r nuvio.rooms;
 gid_in uuid := (p_data->>'group')::uuid;
 label text := btrim(p_data->>'name'); target text;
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
   select * into r from nuvio.rooms where id=g.room and touched>now()-interval '2 minutes';
   if p_action='group_accept' and not joined then
     update nuvio.watch_members set accepted=true,username=s.username where gid=gid_in and account=s.owner;
   elsif p_action='group_leave' then
     if r.id is not null and (g.owner=s.owner or exists(select from nuvio.room_people where owner=s.owner and room=r.id))
       then return '{"error":"active"}'; end if;
     delete from nuvio.room_invites where room=g.room and recipient=s.owner;
     if g.owner=s.owner then delete from nuvio.watch_groups where id=gid_in;
     else delete from nuvio.watch_members where gid=gid_in and account=s.owner; end if;
   elsif not joined then return '{"error":"membership"}';
   elsif p_action='group_remove_member' then
     if g.owner<>s.owner then return '{"error":"owner"}'; end if;
     select account into target from nuvio.watch_members
       where gid=gid_in and accepted and account<>g.owner and member_id::text=p_data->>'memberId';
     if not found then return '{"error":"missing_member"}'; end if;
     -- A membership change must not disconnect a running playback session.
     if r.id is not null then
       perform 1 from nuvio.room_invites where room=r.id and recipient=target for update;
       if r.host=target or exists(select from nuvio.room_people where owner=target and room=r.id
           and seen>now()-interval '2 minutes') then return '{"error":"member_active"}'; end if;
     end if;
     delete from nuvio.room_invites where room=g.room and recipient=target;
     delete from nuvio.watch_members where gid=gid_in and account=target;
   elsif p_action='group_invite' then
     if g.owner<>s.owner then return '{"error":"owner"}'; end if;
     target:=s.friends->>lower(p_data->>'slug');
     if target is null or target=s.owner then return '{"error":"friend"}'; end if;
     if (select count(*) from nuvio.watch_members where gid=gid_in)>=12 then return '{"error":"full"}'; end if;
     if exists(select from nuvio.watch_members where gid=gid_in and account=target) then return '{"error":"member"}'; end if;
     insert into nuvio.room_limits values(s.owner,target,now())
       on conflict(sender,recipient) do update set last_sent=now()
       where nuvio.room_limits.last_sent<now()-interval '30 seconds';
     if not found then return '{"error":"slow"}'; end if;
     insert into nuvio.watch_members(gid,account,username,accepted) values(gid_in,target,lower(p_data->>'slug'),false);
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
         'video',p_data->>'video','season',p_data->>'season','episode',p_data->>'episode','position',p_data->>'position')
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
       insert into nuvio.room_invites(room,recipient)
         select (result->>'room')::uuid,account from nuvio.watch_members where gid=gid_in and accepted and account<>s.owner;
     else
       if r.id is null then return '{"error":"expired"}'; end if;
       result:=public.social_room(p_ticket,'join',p_data || jsonb_build_object('code',r.code));
       if result ? 'error' then return result; end if;
     end if;
   else return '{"error":"action"}'; end if;
 end if;
 select jsonb_agg(jsonb_build_object('id',w.id,'name',w.name,'owner',w.owner=s.owner,'accepted',m.accepted,
   'creator',creator.username,'room',l.id,'title',l.title,
   'members',case when m.accepted then (select jsonb_agg(jsonb_build_object('name',u.username,'owner',u.account=w.owner,
     'memberId',case when w.owner=s.owner and u.accepted and u.account<>w.owner then u.member_id end,
     'self',u.account=s.owner,'accepted',u.accepted,'online',u.accepted and coalesce(p.seen>now()-interval '45 seconds',false),
     'aliases',case when w.owner=s.owner then (select jsonb_agg(f.key) from jsonb_each_text(s.friends) f where f.value=u.account) end)
     order by (u.account=w.owner) desc,u.username) from nuvio.watch_members u left join nuvio.room_people p on p.owner=u.account
     where u.gid=w.id and (u.accepted or w.owner=s.owner)) end,
   'progress',case when m.accepted then w.progress end,
   'titles',case when m.accepted and w.id=gid_in then (select jsonb_agg(jsonb_build_object('kind',t.kind,'media',t.media,
     'name',t.title) order by t.added desc) from nuvio.watch_titles t where t.gid=w.id) end)
   order by m.accepted,(l.id is not null) desc,w.name,w.id) into listing
 from nuvio.watch_members m join nuvio.watch_groups w on w.id=m.gid
 join nuvio.watch_members creator on creator.gid=w.id and creator.account=w.owner
 left join nuvio.rooms l on m.accepted and l.id=w.room and l.touched>now()-interval '2 minutes'
 where m.account=s.owner;
 return result || jsonb_build_object('groups',coalesce(listing,'[]'),'selected',gid_in);
end $$;
revoke all on function public.social_group from public;
grant execute on function public.social_group to anon,authenticated,service_role;
commit;
