begin;
create table nuvio.room_sessions (
 ticket uuid primary key default gen_random_uuid(), owner text not null, username text not null,
 photo text, friends jsonb not null, expires timestamptz not null default now()+interval '10 minutes'
);
create table nuvio.rooms (
 id uuid primary key default gen_random_uuid(), host text unique not null,
 code text unique not null default upper(left(replace(gen_random_uuid()::text,'-',''),10)),
 playback text, title text, poster text, touched timestamptz not null default now()
);
create table nuvio.room_people (
 owner text primary key, username text not null, photo text, seen timestamptz not null default now(),
 watching boolean not null default false, playing_together boolean not null default false,
 room uuid references nuvio.rooms on delete set null,
 last_join timestamptz, last_chat timestamptz
);
create table nuvio.room_invites (
 id uuid primary key default gen_random_uuid(), room uuid not null references nuvio.rooms on delete cascade,
 recipient text not null, sent timestamptz not null default now(), pending boolean default true,
 unique(room,recipient)
);
create table nuvio.room_chat (
 id bigint generated always as identity primary key, room uuid not null references nuvio.rooms on delete cascade,
 username text not null, body text not null, sent timestamptz default now()
);
create index on nuvio.room_invites(recipient);
create table nuvio.room_limits (
 sender text, recipient text, last_sent timestamptz not null, primary key(sender,recipient)
);
revoke all on nuvio.room_limits from public,anon,authenticated;
create index on nuvio.room_chat(room,id);
revoke all on nuvio.room_sessions,nuvio.rooms,nuvio.room_people,nuvio.room_invites,nuvio.room_chat from public,anon,authenticated;

create function public.social_room_session(p_owner text,p_username text,p_photo text,p_friends jsonb)
returns uuid language plpgsql security definer set search_path='' as $$
declare t uuid;
begin
 delete from nuvio.room_sessions where expires<now();
 delete from nuvio.room_limits where last_sent<now()-interval '5 minutes';
 delete from nuvio.rooms where touched<now()-interval '2 minutes';
 delete from nuvio.room_people where seen<now()-interval '3 minutes';
 delete from nuvio.room_chat where sent<now()-interval '2 hours';
 insert into nuvio.room_sessions(owner,username,photo,friends) values(p_owner,p_username,p_photo,p_friends)
 returning ticket into t;
 return t;
end $$;
revoke all on function public.social_room_session from public,anon,authenticated;
grant execute on function public.social_room_session to service_role;

create function public.social_room(p_ticket uuid,p_action text,p_data jsonb)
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
   'members',members,'sent',invites,'messages',messages,'incoming',incoming,'friends',statuses);
end $$;
revoke all on function public.social_room from public;
grant execute on function public.social_room to anon,authenticated,service_role;
commit;
