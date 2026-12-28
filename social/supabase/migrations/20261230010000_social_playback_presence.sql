-- Ephemeral playback metadata lives only on the existing private presence row.
alter table nuvio.room_people add column activity jsonb;

-- Follow the ownership model installed by apex_b1..b5, where present.
do $roles$
begin
 if (select pg_get_userbyid(proowner) from pg_proc where oid='public.social_room(uuid,text,jsonb)'::regprocedure)='apex_room' then
   grant update(activity) on nuvio.room_people to apex_room;
   grant apex_room to postgres with inherit true, set true;
 end if;
end $roles$;

create or replace function public.social_room(p_ticket uuid,p_action text,p_data jsonb)
returns jsonb language plpgsql security definer set search_path='' as $$
declare
 s nuvio.room_sessions; me nuvio.room_people; r nuvio.rooms; target text; dest uuid;
 incoming jsonb; members jsonb; invites jsonb; messages jsonb; statuses jsonb;
 utterance text := btrim(p_data->>'body'); native text := p_data->>'playback';
begin
 select * into s from nuvio.room_sessions where ticket=p_ticket and expires>now();
 if not found then return '{"error":"session"}'; end if;
 insert into nuvio.room_people(owner,username,photo,watching,playing_together,activity)
 values(s.owner,s.username,s.photo,coalesce((p_data->>'watching')::boolean,false),coalesce((p_data->>'party')::boolean,false),
   case when p_data->'watching'='true'::jsonb and p_data#>>'{activity,state}' in ('playing','paused')
     and jsonb_typeof(p_data#>'{activity,title}')='string'
     and length(btrim(p_data#>>'{activity,title}')) between 1 and 180
     and p_data#>>'{activity,title}' !~ '[[:cntrl:]]|://'
   then jsonb_build_object('state',p_data#>>'{activity,state}', 'title',btrim(p_data#>>'{activity,title}'),
     'series',coalesce(p_data#>'{activity,series}'='true'::jsonb,false),
     'media',case when p_data#>>'{activity,media}' ~ '^(tt[0-9]{1,12}|tmdb:[0-9]{1,10})$'
        then p_data#>>'{activity,media}' end) end)
 on conflict(owner) do update set seen=now(),username=excluded.username,photo=excluded.photo,
    activity=excluded.activity,watching=excluded.watching,playing_together=excluded.playing_together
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
     when p.watching then 'watching' else 'online' end,'activity',case when p.seen>=now()-interval '45 seconds' and p.watching then p.activity end,
      'avatar',a.preferences->>'avatar','photo',p.photo))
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

do $roles$
begin
 if (select pg_get_userbyid(proowner) from pg_proc where oid='public.social_room(uuid,text,jsonb)'::regprocedure)='apex_room' then
   revoke apex_room from postgres;
 end if;
end $roles$;
