-- Room-scoped identifiers never expose account IDs. Replacing a suggestion invalidates old votes.
alter table nuvio.room_people
  add column seat uuid default gen_random_uuid(),
  add column suggestion text,
  add column suggestion_id uuid,
  add column vote uuid;

create function nuvio.reset_room_vote() returns trigger language plpgsql set search_path='' as $$
begin
  if new.room is distinct from old.room or old.seen < now()-interval '2 minutes' then
    new.seat := gen_random_uuid();
    new.suggestion := null;
    new.suggestion_id := null;
    new.vote := null;
  end if;
  return new;
end $$;
create trigger reset_room_vote before update of room,seen on nuvio.room_people
for each row execute function nuvio.reset_room_vote();

do $migration$
declare
  room_fn regprocedure := 'public.social_room(uuid,text,jsonb)'::regprocedure;
  room_sql text := pg_get_functiondef(room_fn);
  limited boolean := (select pg_get_userbyid(proowner)='apex_room' from pg_proc where oid=room_fn);
begin
  -- Serialize changes with publish, leave and invite so a previous host cannot act on stale data.
  room_sql := replace(room_sql,$old$elsif p_action<>'poll' then$old$,$new$elsif p_action<>'poll' then
   select * into r from nuvio.rooms where id=me.room for update;$new$);
  room_sql := replace(room_sql,$old$elsif p_action='chat' then$old$,$new$elsif p_action in ('suggest','vote','handoff') then
     if r.playback is not null or exists(select from nuvio.watch_groups where room=r.id)
       then return '{"error":"active"}'; end if;
     if p_action='handoff' then
       if r.host<>s.owner then return '{"error":"host"}'; end if;
       select p.owner into successor from nuvio.room_people p where p.room=r.id and p.owner<>s.owner
         and p.seat::text=p_data->>'seat' and p.seen>now()-interval '45 seconds';
       if successor is null then return '{"error":"stale"}'; end if;
       update nuvio.rooms set host=successor,touched=now() where id=r.id returning * into r;
       update nuvio.room_invites set pending=false where room=r.id and pending;
     elsif p_action='suggest' then
       target:=btrim(p_data->>'title');
       if jsonb_typeof(p_data->'title') is distinct from 'string' or length(target) not between 1 and 80
          or target ~ '[[:cntrl:]]|://' then return '{"error":"suggestion"}'; end if;
       if exists(select from nuvio.room_people p where p.room=r.id and p.seen>now()-interval '2 minutes'
          and lower(p.suggestion)=lower(target)) then return '{"error":"duplicate"}'; end if;
       update nuvio.room_people set suggestion=target,suggestion_id=gen_random_uuid() where owner=s.owner;
     elsif p_data->>'option'='' then
       update nuvio.room_people set vote=null where owner=s.owner;
     else
       select p.suggestion_id into dest from nuvio.room_people p where p.room=r.id
         and p.seen>now()-interval '2 minutes' and p.suggestion_id::text=p_data->>'option';
       if dest is null then return '{"error":"stale"}'; end if;
       update nuvio.room_people set vote=dest where owner=s.owner;
     end if;
     select * into me from nuvio.room_people where owner=s.owner;
   elsif p_action='chat' then$new$);
  room_sql := replace(room_sql,$old$'host',p.owner=r.host,'self',p.owner=s.owner)$old$,
    $new$'host',p.owner=r.host,'self',p.owner=s.owner) ||
     case when session_group is null and r.playback is null then jsonb_build_object(
       'seat',p.seat,'suggestion',p.suggestion,'option',p.suggestion_id,
       'selected',coalesce(me.vote=p.suggestion_id,false),
       'votes',(select count(*) from nuvio.room_people voter where voter.room=r.id
          and voter.seen>now()-interval '2 minutes' and voter.vote=p.suggestion_id))
     else '{}'::jsonb end$new$);
  if position('voter.vote' in room_sql)=0 or position('handoff' in room_sql)=0 or
     position($check$elsif p_action<>'poll' then
   select * into r$check$ in room_sql)=0 then raise exception 'Unexpected room function'; end if;
  if limited then
    grant select(seat,suggestion,suggestion_id,vote),update(suggestion,suggestion_id,vote) on nuvio.room_people to apex_room;
    grant apex_room to postgres with inherit true, set true;
  end if;
  execute room_sql;
  if limited then revoke apex_room from postgres; end if;
end $migration$;
