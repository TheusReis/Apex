-- Only patch the presence projections. Keep the existing owners, search paths and grants.
do $migration$
declare
  room_fn regprocedure := 'public.social_room(uuid,text,jsonb)'::regprocedure;
  group_fn regprocedure := 'public.social_group(uuid,text,jsonb)'::regprocedure;
  room_sql text := pg_get_functiondef(room_fn);
  group_sql text := pg_get_functiondef(group_fn);
  limited boolean := (select pg_get_userbyid(proowner)='apex_room' from pg_proc where oid=room_fn);
  old_status text := $before$when p.seen is null or p.seen<now()-interval '45 seconds' then 'offline'
     when p.room=r.id then 'here' when p.room is not null or p.playing_together then 'room'
     when p.watching then 'watching' else 'online' end,'activity',case when p.seen>=now()-interval '45 seconds' and p.watching then p.activity end,$before$;
  old_group text := $before$'online',u.accepted and coalesce(p.seen>now()-interval '45 seconds',false)$before$;
  old_result text := $before$'removedRoom',me.removed_room,$before$;
begin
  if position(old_status in room_sql)=0 or position(old_result in room_sql)=0 or position(old_group in group_sql)=0 then
    raise exception 'Review changed room or group projections before applying presence privacy';
  end if;
  room_sql := replace(room_sql,old_status,$after$when a.preferences->>'showOnline'='false' or p.seen is null or p.seen<now()-interval '45 seconds' then 'offline'
     when p.room=r.id then 'here' when p.room is not null or p.playing_together then 'room'
     when p.watching and a.preferences->>'showPlayback' is distinct from 'false' then 'watching' else 'online' end,
     'activityHidden',coalesce(a.preferences->>'showOnline'='false' or a.preferences->>'showPlayback'='false',false),
     'activity',case when p.seen>=now()-interval '45 seconds' and p.watching
       and a.preferences->>'showOnline' is distinct from 'false'
       and a.preferences->>'showPlayback' is distinct from 'false'
       then case when a.preferences->>'showPause'='false' then jsonb_set(p.activity,'{state}','"active"') else p.activity end end,$after$);
  room_sql := replace(room_sql,old_result,$after$'removedRoom',me.removed_room,
   'presencePrefs',(select jsonb_strip_nulls(jsonb_build_object('showOnline',a.preferences->'showOnline',
     'showPlayback',a.preferences->'showPlayback','showPause',a.preferences->'showPause'))
     from nuvio.profiles a where a.owner=coalesce(
       (select t.owner from nuvio.friendship_trakt_identities t where t.trakt_id::text=s.owner),s.owner)),$after$);
  group_sql := replace(group_sql,old_group,$after$'online',u.accepted
     and (u.account=s.owner or exists(select from jsonb_each_text(s.friends) f where f.value=u.account))
     and a.preferences->>'showOnline' is distinct from 'false'
     and coalesce(p.seen>now()-interval '45 seconds',false)$after$);
  if limited then
    grant apex_room, apex_group to postgres with inherit true, set true;
  end if;
  execute room_sql;
  execute group_sql;
  if limited then
    revoke apex_room, apex_group from postgres;
  end if;
end $migration$;
