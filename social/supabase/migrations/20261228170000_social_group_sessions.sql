begin;
alter table nuvio.rooms add column removed_accounts text[] not null default '{}',
  add column transferred boolean not null default false;
alter table nuvio.room_people add column removed_room uuid;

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
   update nuvio.room_invites set pending=false where recipient=s.owner and room=r.id;
 elsif p_action='decline' then
   update nuvio.room_invites set pending=false where recipient=s.owner and id=(p_data->>'id')::uuid;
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
       where nuvio.room_invites.sent<now()-interval '30 seconds';
       if not found then return '{"error":"slow"}'; end if;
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
 select jsonb_agg(jsonb_build_object('id',i.id,'name',p.username,'title',l.title,'poster',l.poster)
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
   'members',members,'sent',invites,'messages',messages,'incoming',incoming,'friends',statuses);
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
   select * into r from nuvio.rooms where id=g.room and touched>now()-interval '2 minutes';
   if p_action='group_accept' and not joined then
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
   elsif p_action='group_remove_member' then
     if g.owner<>s.owner then return '{"error":"owner"}'; end if;
     select account into target from nuvio.watch_members
       where gid=gid_in and accepted and account<>g.owner and member_id::text=p_data->>'memberId';
     if not found then return '{"error":"missing_member"}'; end if;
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
     'aliases',(select jsonb_agg(f.key) from jsonb_each_text(s.friends) f where f.value=u.account))
     order by (u.account=w.owner) desc,u.username) from nuvio.watch_members u left join nuvio.room_people p on p.owner=u.account
     where u.gid=w.id and (u.accepted or w.owner=s.owner or exists(select from jsonb_each_text(s.friends) f where f.value=u.account))) end,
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
