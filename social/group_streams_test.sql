begin;
do $test$
declare
 uid text := 'privacy-test-'||gen_random_uuid();
 a uuid; b uuid; c uuid; gid uuid; info jsonb;
 data jsonb; first_room text;
begin
 insert into nuvio.profiles(owner,preferences) values(uid,'{}');
 insert into nuvio.room_sessions(owner,username,friends) values(uid,'A','{}') returning ticket into a;
 insert into nuvio.room_sessions(owner,username,friends) values(uid||'b','B',jsonb_build_object('a',uid)) returning ticket into b;
 insert into nuvio.room_sessions(owner,username,friends) values(uid||'c','C','{}') returning ticket into c;
 insert into nuvio.watch_groups(owner,name) values(uid,'Demo') returning id into gid;
 insert into nuvio.watch_members(gid,account,username,accepted) values(gid,uid,'A',true),(gid,uid||'b','B',true);
 data:=jsonb_build_object('group',gid);
 info:=public.social_group(a,'group_start',data);
 first_room:=info->>'room';
 if first_room is null or exists(select from nuvio.inbox where recipient=uid||'b')
   or public.social_room(b,'poll','{}')->>'incoming' is not null then raise exception 'silent start %',info; end if;
 if public.social_room(c,'join',jsonb_build_object('code',info->>'code'))->>'error' is distinct from 'membership' then raise exception 'outsider'; end if;
 if public.social_group(b,'group_join',data)->>'room' is distinct from first_room then raise exception 'join'; end if;
 data:=data||jsonb_build_object('room',first_room);
 perform public.social_room(a,'broadcast',data||'{"playback":"ABC234","title":"Dark","art":"tt123"}');
 info:=public.social_room(b,'broadcast',data||'{"playback":"DEF567","title":"Lost"}');
 if not coalesce(info->'members' @> '[{"stream":{"title":"Dark"}},{"stream":{"title":"Lost"}}]',false) then raise exception 'streams %',info; end if;
 info:=public.social_group(b,'group_progress',data||'{"playback":"DEF567","kind":"movie","media":"tt123","name":"Lost","position":"500","video":"tt123"}');
 if info ? 'error' then raise exception 'progress %',info; end if;
 info:=public.social_group(b,'group_list','{}');
 if info#>>'{groups,0,members,0,stream,art}' is distinct from 'tt123' or info::text like '%ABC234%' then raise exception 'cover %',info; end if;
 perform public.social_room(a,'leave',data);
 info:=public.social_group(a,'group_join',data);
 if info->>'room' is distinct from first_room or not coalesce(info->'members' @> '[{"stream":{"title":"Lost"}},{"self":true,"stream":null}]',false)
 then raise exception 'return %',info; end if;
 perform public.social_room(b,'unbroadcast',data);
 if public.social_room(a,'poll','{}')::text like '%DEF567%' then raise exception 'stop'; end if;
 perform public.social_room(b,'leave',data);
 perform public.social_room(a,'leave',data);
 if public.social_group(a,'group_list','{}')#>>'{groups,0,room}' is not null then raise exception 'last'; end if;
 info:=public.social_room(a,'create','{}');
 if public.social_room(a,'publish',info||'{"playback":"ABC234","title":"Quick"}')->>'playback' is distinct from 'ABC234' then raise exception 'quick'; end if;
end $test$;
select 'group streams OK' as result;
rollback;
