begin;

create table nuvio.friendship_tickets (
  ticket uuid primary key default gen_random_uuid(),
  owner text not null references nuvio.profiles on delete cascade,
  room uuid not null,
  member uuid not null,
  proof uuid not null default gen_random_uuid(),
  media text not null,
  duration_seconds int not null check (duration_seconds between 1 and 86400),
  friends text[] not null,
  issued_at timestamptz not null default clock_timestamp(),
  expires_at timestamptz not null default clock_timestamp() + interval '5 minutes'
);
create index on nuvio.friendship_tickets (expires_at);

create table nuvio.friendship_samples (
  owner text primary key references nuvio.profiles on delete cascade,
  room uuid not null,
  member uuid not null,
  ticket uuid not null references nuvio.friendship_tickets on delete cascade,
  seq bigint not null,
  segment bigint not null,
  media text not null,
  position_ms bigint not null,
  rate double precision not null,
  sampled_at timestamptz not null,
  interval_start timestamptz,
  interval_ticket uuid references nuvio.friendship_tickets on delete set null,
  peer_proofs uuid[] not null,
  interval_peer_proofs uuid[] not null,
  unique (room, member)
);
create index on nuvio.friendship_samples (ticket);
create index on nuvio.friendship_samples (interval_ticket);

create table nuvio.friendship_levels (
  friend_a text references nuvio.profiles on delete cascade,
  friend_b text references nuvio.profiles on delete cascade,
  watched_ms bigint not null check (watched_ms >= 0),
  credited_until timestamptz not null,
  check (friend_a < friend_b),
  primary key (friend_a, friend_b)
);

create function public.social_friendship_ticket(
  p_owner text, p_room uuid, p_member uuid, p_friends text[], p_media text, p_duration int, p_previous uuid
) returns jsonb language plpgsql security definer set search_path = '' as $$
declare result nuvio.friendship_tickets%rowtype;
declare previous_proof uuid;
begin
  if not exists (select from nuvio.profiles where owner = p_owner) then return null; end if;
  delete from nuvio.friendship_tickets where expires_at <= clock_timestamp();
  select proof into previous_proof from nuvio.friendship_tickets where ticket = p_previous
    and owner = p_owner and room = p_room and member = p_member and media = p_media;
  insert into nuvio.friendship_tickets (owner, room, member, proof, friends, media, duration_seconds)
    values (p_owner, p_room, p_member, coalesce(previous_proof, gen_random_uuid()), p_friends, p_media, p_duration)
    returning * into result;
  return jsonb_build_object('ticket', result.ticket, 'proof', result.proof, 'seconds', result.duration_seconds);
end;
$$;

create function public.social_friendship_read(p_owner text, p_friends text[])
returns jsonb language sql stable security definer set search_path = '' as $$
  select coalesce(jsonb_object_agg(f.owner, jsonb_build_object(
    'watched_ms', coalesce(l.watched_ms, 0), 'level', least(20, coalesce(l.watched_ms, 0) / 18000000)
  )), '{}'::jsonb)
  from nuvio.profiles me
  join nuvio.profiles f on f.owner = any(p_friends) and f.owner <> me.owner
  left join nuvio.friendship_levels l on l.friend_a = least(me.owner, f.owner)
    and l.friend_b = greatest(me.owner, f.owner)
  where me.owner = p_owner;
$$;

create function public.social_friendship_sample(
  p_ticket uuid, p_seq bigint, p_segment bigint, p_position bigint, p_rate double precision,
  p_duration bigint, p_peers uuid[]
) returns boolean language plpgsql security definer set search_path = '' as $$
declare
  current_ticket nuvio.friendship_tickets%rowtype;
  previous_ticket nuvio.friendship_tickets%rowtype;
  previous nuvio.friendship_samples%rowtype;
  peer record;
  observed_at timestamptz := clock_timestamp();
  start_at timestamptz;
  overlap_start timestamptz;
  overlap_end timestamptz;
  elapsed_ms double precision;
  advanced_ms bigint;
begin
  if p_seq is null or p_seq < 1 or p_segment is null or p_segment < 0 or p_position is null
     or p_rate is null or p_rate not between 0.25 and 2 or p_duration is null
     or p_duration not between 1 and 86520000 or p_peers is null or cardinality(p_peers) > 10 then
    return false;
  end if;
  select * into current_ticket from nuvio.friendship_tickets
    where ticket = p_ticket and expires_at > observed_at for key share;
  if not found then return false; end if;
  if abs(p_duration - current_ticket.duration_seconds * 1000::bigint) >= 120000
     or p_position not between 0 and least(p_duration, current_ticket.duration_seconds * 1000::bigint) then
    return false;
  end if;

  -- Serialize updates to a room and to each account across rooms.
  perform pg_advisory_xact_lock(4101, hashtext(current_ticket.room::text));
  perform pg_advisory_xact_lock(4102, hashtext(current_ticket.owner));
  observed_at := clock_timestamp();
  if current_ticket.expires_at <= observed_at then return false; end if;
  select * into previous from nuvio.friendship_samples where owner = current_ticket.owner;
  if found then
    if previous.ticket <> p_ticket then
      select * into previous_ticket from nuvio.friendship_tickets where ticket = previous.ticket;
    end if;
    if observed_at <= previous.sampled_at or (previous.ticket = p_ticket and p_seq <= previous.seq)
       or previous_ticket.issued_at > current_ticket.issued_at then
      return true;
    end if;
    if (previous.room, previous.member) <> (current_ticket.room, current_ticket.member)
       and observed_at - previous.sampled_at <= interval '35 seconds' then return false; end if;
    elapsed_ms := extract(epoch from observed_at - previous.sampled_at) * 1000;
    advanced_ms := p_position - previous.position_ms;
    if previous.segment = p_segment and previous.media = current_ticket.media
       and previous.room = current_ticket.room and previous.member = current_ticket.member
       and abs(previous.rate - p_rate) <= 0.05 and elapsed_ms between 1 and 35000
       and advanced_ms > 0 and abs(advanced_ms - elapsed_ms * p_rate) <= greatest(1800, elapsed_ms * p_rate * 0.22) then
      start_at := previous.sampled_at;
    end if;
  end if;

  delete from nuvio.friendship_samples where room = current_ticket.room and member = current_ticket.member
    and owner <> current_ticket.owner and sampled_at < observed_at - interval '35 seconds';
  if exists (select from nuvio.friendship_samples where room = current_ticket.room
    and member = current_ticket.member and owner <> current_ticket.owner) then
    return false;
  end if;
  insert into nuvio.friendship_samples values (
    current_ticket.owner, current_ticket.room, current_ticket.member, p_ticket, p_seq, p_segment,
    current_ticket.media, p_position, p_rate, observed_at, start_at,
    case when start_at is not null and previous_ticket.expires_at >= current_ticket.issued_at then previous_ticket.ticket end,
    p_peers, array(select proof from unnest(p_peers) as proof where proof = any(previous.peer_proofs))
  ) on conflict (owner) do update set
    room = excluded.room, member = excluded.member,
    ticket = excluded.ticket, seq = excluded.seq, segment = excluded.segment, media = excluded.media,
    position_ms = excluded.position_ms, rate = excluded.rate, sampled_at = excluded.sampled_at,
    interval_start = excluded.interval_start, interval_ticket = excluded.interval_ticket, peer_proofs = excluded.peer_proofs,
    interval_peer_proofs = excluded.interval_peer_proofs;
  if start_at is null then return true; end if;

  for peer in
    select s.*, t.issued_at, prior.friends as previous_friends from nuvio.friendship_samples s
    join nuvio.friendship_tickets t on t.ticket = s.ticket and t.expires_at > observed_at
    left join nuvio.friendship_tickets prior on prior.ticket = s.interval_ticket
    where s.room = current_ticket.room and s.member <> current_ticket.member
      and s.media = current_ticket.media and s.interval_start is not null and s.sampled_at > start_at
      and s.owner = any(current_ticket.friends) and current_ticket.owner = any(t.friends)
      and t.proof = any(p_peers) and t.proof = any(previous.peer_proofs) and current_ticket.proof = any(s.interval_peer_proofs)
    order by s.owner
  loop
    overlap_start := greatest(start_at, peer.interval_start,
      case when previous_ticket.expires_at >= current_ticket.issued_at and peer.owner = any(previous_ticket.friends)
        then start_at else current_ticket.issued_at end,
      case when current_ticket.owner = any(peer.previous_friends) then peer.interval_start else peer.issued_at end);
    overlap_end := least(observed_at, peer.sampled_at);
    if overlap_end <= overlap_start or abs(
      (p_position - extract(epoch from observed_at - overlap_end) * 1000 * p_rate)
      - (peer.position_ms - extract(epoch from peer.sampled_at - overlap_end) * 1000 * peer.rate)
    ) > 3500 then continue; end if;
    insert into nuvio.friendship_levels as levels values (
      least(current_ticket.owner, peer.owner), greatest(current_ticket.owner, peer.owner),
      floor(extract(epoch from overlap_end - overlap_start) * 1000)::bigint, overlap_end
    ) on conflict (friend_a, friend_b) do update set
      watched_ms = levels.watched_ms + floor(extract(epoch from excluded.credited_until
        - greatest(overlap_start, levels.credited_until)) * 1000)::bigint,
      credited_until = excluded.credited_until
    where excluded.credited_until > greatest(overlap_start, levels.credited_until);
  end loop;
  return true;
end;
$$;

revoke all on function public.social_friendship_ticket(text,uuid,uuid,text[],text,int,uuid), public.social_friendship_read(text,text[]),
  public.social_friendship_sample(uuid,bigint,bigint,bigint,double precision,bigint,uuid[])
  from public, anon, authenticated;
grant execute on function public.social_friendship_ticket(text,uuid,uuid,text[],text,int,uuid), public.social_friendship_read(text,text[])
  to service_role;
grant execute on function public.social_friendship_sample(uuid,bigint,bigint,bigint,double precision,bigint,uuid[])
  to anon, authenticated, service_role;
commit;
