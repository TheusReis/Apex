begin;
do $test$
declare
 uid text := 'privacy-test-'||gen_random_uuid();
 a uuid; b uuid; c uuid; gid uuid; info jsonb;
 dir jsonb := '{"directory":true}';
 media jsonb := '{"watching":true,"activity":{"title":"Dark · T2 E5","media":"tt5753856","series":true,"state":"paused"}}';
begin
 insert into nuvio.profiles(owner,preferences) values(uid,'{}');
 insert into nuvio.room_sessions(owner,username,friends) values(uid,'A','{}') returning ticket into a;
 insert into nuvio.room_sessions(owner,username,friends) values(uid||'b','B',jsonb_build_object('a',uid)) returning ticket into b;
 insert into nuvio.room_sessions(owner,username,friends) values(uid||'c','C','{}') returning ticket into c;
 insert into nuvio.watch_groups(owner,name) values(uid,'Demo') returning id into gid;
 insert into nuvio.watch_members(gid,account,username,accepted) values(gid,uid,'A',true),(gid,uid||'b','B',true),(gid,uid||'c','C',true);
 if public.social_room(a,'poll',media)->'presencePrefs' is distinct from '{}'::jsonb then raise exception 'initial'; end if;
 if public.social_room(b,'poll',dir)#>>'{friends,a,activity,state}' is distinct from 'paused' then raise exception 'default'; end if;
 if public.social_group(b,'group_list','{}')#>>'{groups,0,members,0,online}' is distinct from 'true' then raise exception 'friend'; end if;
 if public.social_group(c,'group_list','{}')#>>'{groups,0,members,0,online}' is distinct from 'false' then raise exception 'nonfriend'; end if;
 update nuvio.profiles set preferences='{"showPause":false}' where owner=uid;
 if public.social_room(a,'poll',media)#>>'{presencePrefs,showPause}' is distinct from 'false' then raise exception 'prefs'; end if;
 info:=public.social_room_poll(b,dir||'{"feed":{}}')#>'{friends,a,activity}';
 if info->>'state' is distinct from 'active' or info->>'title' is distinct from 'Dark · T2 E5' then raise exception 'pause'; end if;
 update nuvio.profiles set preferences='{"showPlayback":false}' where owner=uid;
 info:=public.social_room(b,'poll',dir)#>'{friends,a}';
 if info->>'status' is distinct from 'online' or info->>'activity' is not null or info->>'activityHidden' is distinct from 'true' then raise exception 'title'; end if;
 update nuvio.profiles set preferences='{"showOnline":false}' where owner=uid;
 info:=public.social_room(b,'poll',dir)#>'{friends,a}';
 if info->>'status' is distinct from 'offline' or info->>'activity' is not null or info->>'activityHidden' is distinct from 'true' then raise exception 'hidden'; end if;
 if public.social_group(b,'group_list','{}')#>>'{groups,0,members,0,online}' is distinct from 'false' then raise exception 'group'; end if;
end $test$;
select 'privacy checks passed' as result;
rollback;
