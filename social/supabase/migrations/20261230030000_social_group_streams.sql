-- Each player publishes only its native party code and display title.
alter table nuvio.room_people add column stream jsonb;

create function nuvio.clear_room_stream() returns trigger language plpgsql set search_path='' as $$
begin
  if new.room is distinct from old.room or old.seen < now()-interval '45 seconds' then new.stream := null; end if;
  return new;
end $$;
create trigger clear_room_stream before update of room,seen on nuvio.room_people
for each row execute function nuvio.clear_room_stream();

do $migration$
declare
  room_fn regprocedure := 'public.social_room(uuid,text,jsonb)'::regprocedure;
  room_sql text := pg_get_functiondef(room_fn);
  group_sql text := pg_get_functiondef('public.social_group(uuid,text,jsonb)'::regprocedure);
  limited boolean := (select pg_get_userbyid(proowner)='apex_room' from pg_proc where oid=room_fn);
  invites text := $old$       with invited as (
         insert into nuvio.room_invites(room,recipient)
         select (result->>'room')::uuid,account from nuvio.watch_members where gid=gid_in and accepted and account<>s.owner
         returning id,recipient
       ) insert into nuvio.inbox(id,recipient,actor,title) select id,recipient,s.username,g.name from invited;$old$;
begin
  if position(invites in group_sql)=0 then raise exception 'Unexpected group_start'; end if;
  group_sql := replace(group_sql,invites,'');
  group_sql := replace(group_sql,$old$'self',u.account=s.owner,$old$,$new$'stream',case when u.accepted and p.room=l.id and p.seen>now()-interval '45 seconds'
       then p.stream - 'playback' end,
     'self',u.account=s.owner,$new$);
  group_sql := replace(group_sql,$old$if g.last_start>now()-interval '30 seconds' then return '{"error":"slow"}'; end if;$old$,'');
  group_sql := replace(group_sql,$old$if r.host is distinct from s.owner or r.id::text is distinct from p_data->>'room' or r.playback is null
         or r.playback is distinct from p_data->>'playback'$old$,$new$if r.id is null or r.id::text is distinct from p_data->>'room' or not (
         (r.host=s.owner and r.playback is not null and r.playback is not distinct from p_data->>'playback')
         or exists(select from nuvio.room_people p where p.owner=s.owner and p.room=r.id
           and p.stream->>'playback'=p_data->>'playback'))$new$);
  room_sql := replace(room_sql,'utterance text :=','successor text; session_group uuid; utterance text :=');
  room_sql := replace(room_sql,$old$if me.last_join>now()-interval '3 seconds' then$old$,$new$if me.last_join>now()-interval '3 seconds' and not exists(
       select from nuvio.watch_groups w join nuvio.watch_members m on m.gid=w.id
       join nuvio.rooms l on l.id=w.room where m.account=s.owner and m.accepted and l.code=upper(p_data->>'code')) then$new$);
  room_sql := replace(room_sql,$old$update nuvio.room_people set room=null where room=r.id and seen<$old$,$new$if exists(select from nuvio.watch_groups w where w.room=r.id and not exists(
     select from nuvio.watch_members m where m.gid=w.id and m.accepted and m.account=s.owner))
     then return '{"error":"membership"}'; end if;
   update nuvio.room_people set room=null where room=r.id and seen<$new$);
  room_sql := replace(room_sql,$old$if p_action='leave' then
     if r.host=s.owner then delete from nuvio.rooms where id=r.id;
     else update nuvio.room_people set room=null where owner=s.owner; end if;$old$,$new$select w.id into session_group from nuvio.watch_groups w join nuvio.watch_members m on m.gid=w.id
     where w.room=r.id and m.account=s.owner and m.accepted;
   if p_action in ('broadcast','unbroadcast') then
     if session_group is null then return '{"error":"membership"}'; end if;
     if p_action='broadcast' and (coalesce(native,'') !~ '^[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{6}$'
       or coalesce(length(btrim(p_data->>'title')),0) not between 1 and 180
       or p_data->>'title' ~ '[[:cntrl:]]|://') then return '{"error":"title"}'; end if;
     update nuvio.room_people set stream=case when p_action='broadcast'
       then jsonb_build_object('playback',native,'title',btrim(p_data->>'title'),
         'art',case when p_data->>'art' ~ '^(tt[0-9]{1,12}|/[A-Za-z0-9_-]{1,100}[.](jpg|png|webp))$' then p_data->>'art' end) end
       where owner=s.owner and room=r.id;
   elsif p_action='leave' then
     if session_group is not null then
       select * into r from nuvio.rooms where id=me.room for update;
       update nuvio.room_people set room=null,playing_together=false where owner=s.owner;
       select p.owner into successor from nuvio.room_people p where p.room=r.id
         and p.seen>now()-interval '2 minutes' order by p.seen desc,p.owner limit 1;
       if successor is null then delete from nuvio.rooms where id=r.id;
       elsif r.host=s.owner then
         update nuvio.rooms set host=successor,touched=now(),playback=null,title=null,poster=null where id=r.id;
       end if;
     elsif r.host=s.owner then delete from nuvio.rooms where id=r.id;
     else update nuvio.room_people set room=null where owner=s.owner; end if;$new$);
  room_sql := replace(room_sql,'if r.host=s.owner then update nuvio.rooms set touched=now()',$new$select w.id into session_group from nuvio.watch_groups w join nuvio.watch_members m on m.gid=w.id
     where w.room=r.id and m.account=s.owner and m.accepted;
   -- Reassign the internal legacy slot when its user disconnected without leaving.
   if session_group is not null and r.host<>s.owner and not exists(
     select from nuvio.room_people p where p.owner=r.host and p.room=r.id and p.seen>now()-interval '2 minutes'
   ) then
     update nuvio.rooms set host=s.owner,touched=now(),playback=null,title=null,poster=null
       where id=r.id and host=r.host;
     select * into r from nuvio.rooms where id=me.room;
   end if;
   if r.host=s.owner or session_group is not null and r.touched<now()-interval '15 seconds' then update nuvio.rooms set touched=now()$new$);
  room_sql := replace(room_sql,$old$'host',p.owner=r.host,$old$,$new$'stream',case when session_group is not null and p.seen>now()-interval '45 seconds'
       and exists(select from nuvio.watch_members m where m.gid=session_group and m.accepted and m.account=p.owner)
       then coalesce(p.stream,case when p.owner=r.host and r.playback is not null
         then jsonb_build_object('playback',r.playback,'title',r.title) end) end,
     'host',p.owner=r.host,$new$);
  if position('session_group uuid' in room_sql)=0 or position('unbroadcast' in room_sql)=0
     or position('coalesce(p.stream' in room_sql)=0 or position('p.stream' in group_sql)=0
     or position('or session_group is not null' in room_sql)=0 then raise exception 'Unexpected RPC definition'; end if;
  if limited then
    grant select(stream),update(stream) on nuvio.room_people to apex_room;
    grant select(stream) on nuvio.room_people to apex_group;
    grant update(host) on nuvio.rooms to apex_room;
    grant apex_room, apex_group to postgres with inherit true, set true;
  end if;
  execute room_sql;
  execute group_sql;
  if limited then revoke apex_room, apex_group from postgres; end if;
end $migration$;
