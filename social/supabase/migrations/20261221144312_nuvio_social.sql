begin;
create schema nuvio;
revoke all on schema nuvio from public,anon,authenticated;
create table nuvio.profiles(
 owner text primary key, preferences jsonb not null default '{}', activated_at timestamptz default now()
);
create table nuvio.medals(
 owner text references nuvio.profiles on delete cascade, collection text, title text not null,
 total int check(total>0), completed int check(completed between 0 and total),
 legacy boolean not null, registered date, primary key(owner,collection)
);
create table nuvio.events(
 owner text, collection text, day date, rank int, happened timestamptz,
 primary key(owner,collection,day),foreign key(owner,collection) references nuvio.medals on delete cascade
);
create table nuvio.sessions(
 ticket uuid primary key default gen_random_uuid(), owner text unique references nuvio.profiles on delete cascade,
 film text not null, duration int check(duration between 1 and 86400), last_seen timestamptz not null default clock_timestamp(),
 seq int not null default 0
);
create table nuvio.progress(
 owner text references nuvio.profiles on delete cascade,film text,duration int not null,
 coverage int4multirange not null default '{}',verified boolean default false,
 primary key(owner,film)
);
create function nuvio.rank_for(n int,t int) returns int language sql immutable as $$
 select case when t<=8 then case when n=8 then 6 else greatest(0,least(5,n-1)) end
 else floor(6.0*n/t)::int end
$$;
create function public.social_start(who text,media text,seconds int) returns uuid
language plpgsql security invoker set search_path='' as $$
declare id uuid;
begin
 insert into nuvio.sessions(owner,film,duration) values(who,media,seconds)
 on conflict(owner) do update set ticket=gen_random_uuid(),film=media,duration=seconds,last_seen=clock_timestamp(),seq=0
 returning ticket into id;
 return id;
end $$;
-- Only the owner of a random, short-lived session ticket can submit intervals.
create function nuvio.receive_segments(token uuid,step int,segments jsonb) returns text
language plpgsql security definer set search_path='' as $$
declare s nuvio.sessions; elapsed numeric; stamp timestamptz; covered int4multirange; n int; done boolean;
begin
 if token is null or jsonb_typeof(segments) is distinct from 'array' or pg_column_size(segments)>16384 then return 'invalid'; end if;
 select * into strict s from nuvio.sessions where ticket=token for update;
 if step is null or step<>s.seq+1 then return 'sequence'; end if;
 stamp:=clock_timestamp();
 elapsed:=extract(epoch from stamp-s.last_seen);
 if elapsed>900 then
    delete from nuvio.sessions where ticket=token;
    return 'expired';
 end if;
 if jsonb_array_length(segments)>128 or segments is null then raise exception 'invalid payload'; end if;
 select coalesce(range_agg(int4range((v->>0)::int,(v->>1)::int,'[)')),'{}'::int4multirange)
 into covered from jsonb_array_elements(segments) v;
 select coalesce(sum(upper(r)-lower(r)),0) into n from unnest(covered) r;
 if not (covered <@ int4multirange(int4range(0,s.duration))) or n>ceil(elapsed*2) or elapsed<1 then
    return 'invalid';
 end if;
 update nuvio.sessions set last_seen=stamp,seq=step where ticket=token;
 insert into nuvio.progress as p(owner,film,duration,coverage)
 values(s.owner,s.film,s.duration,covered)
 on conflict(owner,film) do update set coverage=case when p.verified then p.coverage
 when p.duration=excluded.duration then p.coverage+excluded.coverage else excluded.coverage end,
 duration=excluded.duration;
 update nuvio.progress p set verified=true,coverage='{}'
 where owner=s.owner and film=s.film and not verified and
 (select sum(upper(r)-lower(r)) from unnest(p.coverage) r)*10>=s.duration*9;
 select verified into done from nuvio.progress where owner=s.owner and film=s.film;
 return case when done then 'verified' else 'ok' end;
end $$;
create function public.social_save(who text,prefs jsonb,items jsonb,initial boolean) returns boolean
language plpgsql security invoker set search_path='' as $$
declare item jsonb; oldrank int; newrank int; k text; nowutc date:=(now() at time zone 'UTC')::date;
begin
 if initial then
   insert into nuvio.profiles(owner,preferences) values(who,prefs) on conflict do nothing;
   if not found then return false; end if;
 else
   perform 1 from nuvio.profiles where owner=who for update;
   if not found then return false; end if;
   if prefs is not null then update nuvio.profiles set preferences=prefs where owner=who; end if;
 end if;
 for item in select value from jsonb_array_elements(items) loop
    k:=item->>'id';
    select nuvio.rank_for(completed,total) into oldrank from nuvio.medals where owner=who and collection=k;
    insert into nuvio.medals values(who,k,item->>'name',(item->>'total')::int,(item->>'completed')::int,initial,(item->>'date')::date)
    on conflict(owner,collection) do update set total=excluded.total,completed=excluded.completed,title=excluded.title
    returning nuvio.rank_for(completed,total) into newrank;
    if k like 'series:%' and (item->>'total')::int=1 and (item->>'completed')::int=1 then newrank:=1; end if;
    if not initial and newrank<>coalesce(oldrank,0) then
      update nuvio.medals set legacy=false where owner=who and collection=k;
    end if;
    if not initial and newrank>coalesce(oldrank,0) and
       (select preferences->>'feed'='true' and preferences->>'share'='true' from nuvio.profiles where owner=who) then
       insert into nuvio.events values(who,k,nowutc,newrank,now())
       on conflict(owner,collection,day) do update set rank=excluded.rank,happened=excluded.happened
       where nuvio.events.rank<excluded.rank;
    end if;
 end loop;
 return true;
end $$;
create function public.social_read(who text) returns jsonb language sql security invoker set search_path='' as $$
 select jsonb_build_object('prefs',preferences,
 'medals',coalesce((select jsonb_agg(to_jsonb(m)-'owner') from nuvio.medals m where m.owner=who),'[]'),
 'verified',coalesce((select jsonb_agg(film) from nuvio.progress where owner=who and verified),'[]'),
 'events',coalesce((select jsonb_agg(to_jsonb(e)-'owner') from nuvio.events e where owner=who and day>=current_date-30),'[]'))
  from nuvio.profiles where owner=who
$$;
alter table nuvio.profiles enable row level security;
alter table nuvio.medals enable row level security;
alter table nuvio.events enable row level security;
alter table nuvio.sessions enable row level security;
alter table nuvio.progress enable row level security;
revoke all on all tables in schema nuvio from public,anon,authenticated;
revoke all on all functions in schema nuvio from public,anon,authenticated;
grant usage on schema nuvio to service_role,anon;
grant select,insert,update on all tables in schema nuvio to service_role;
grant execute on function nuvio.rank_for(int,int) to service_role;
grant execute on function nuvio.receive_segments(uuid,int,jsonb) to anon;
create function public.social_tick(token uuid,step int,segments jsonb) returns text
language sql security invoker set search_path='' as $$
 select nuvio.receive_segments(token,step,segments)
$$;
revoke all on function public.social_start(text,text,int),public.social_save(text,jsonb,jsonb,boolean),public.social_read(text),public.social_tick(uuid,int,jsonb) from public,anon,authenticated;
grant execute on function public.social_start(text,text,int),public.social_save(text,jsonb,jsonb,boolean),public.social_read(text) to service_role;
grant execute on function public.social_tick(uuid,int,jsonb) to anon;
commit;
