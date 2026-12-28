begin;
do $test$
declare
 uid text := 'presence-test-'||gen_random_uuid();
 a uuid; b uuid; c uuid; info jsonb;
 dir jsonb := '{"directory":true}';
 media jsonb := '{"watching":true,"activity":{"title":"Dark · T2 E5","media":"tt5753856","series":true,"state":"playing","url":"ignored"}}';
begin
 insert into nuvio.room_sessions(owner,username,friends) values(uid,'A','{}') returning ticket into a;
 insert into nuvio.room_sessions(owner,username,friends) values(uid||'b','B',jsonb_build_object('a',uid)) returning ticket into b;
 insert into nuvio.room_sessions(owner,username,friends) values(uid||'c','C','{}') returning ticket into c;
 perform public.social_room(a,'poll',media);
 info:=public.social_room(b,'poll',dir)#>'{friends,a,activity}';
 if info is distinct from ((media->'activity')-'url') then raise exception 'playing %',info; end if;
 if public.social_room_poll(b,dir || '{"feed":{}}'::jsonb)#>'{friends,a,activity}' is distinct from info then
   raise exception 'feed';
 end if;
 if public.social_room(b,'poll','{}')#>'{friends,a,activity}' is not null then raise exception 'directory opt out'; end if;
 if public.social_room(c,'poll',dir)#>'{friends,a}' is not null then raise exception 'not mutual'; end if;
 perform public.social_room(a,'poll',jsonb_set(media,'{activity,state}','"paused"'));
 if public.social_room(b,'poll',dir)#>>'{friends,a,activity,state}' is distinct from 'paused' then raise exception 'pause'; end if;
 update nuvio.room_people set seen=now()-interval '46 seconds' where owner=uid;
 if public.social_room(b,'poll',dir)#>>'{friends,a,activity,title}' is not null then raise exception 'timeout'; end if;
 perform public.social_room(a,'poll',media);
 perform public.social_room(a,'poll','{"watching":false}');
 if public.social_room(b,'poll',dir)#>>'{friends,a,activity,title}' is not null then raise exception 'stop'; end if;
 perform public.social_room(a,'poll','{"watching":true}');
 info:=public.social_room(b,'poll',dir)#>'{friends,a}';
 if info->>'status' is distinct from 'watching' or info#>>'{activity,title}' is not null then raise exception 'legacy'; end if;
 perform public.social_room(a,'poll',jsonb_set(media,'{activity,title}','"https://example.invalid"'));
 if public.social_room(b,'poll',dir)#>>'{friends,a,activity,title}' is not null then raise exception 'url'; end if;
end $test$;
select 'presence checks passed' as result;
rollback;
