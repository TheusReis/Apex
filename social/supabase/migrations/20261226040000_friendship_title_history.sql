begin;

alter table nuvio.friendship_samples add column interval_position_ms bigint;
alter table nuvio.friendship_samples add column duration_ms bigint;

create function nuvio.friendship_title_completed(coverage int8multirange, duration_ms bigint)
returns boolean language sql immutable strict set search_path = '' as $$
  select coalesce(sum(upper(segment) - lower(segment)) * 100 >= duration_ms * 95
    and min(lower(segment)) <= least(45000, duration_ms / 20)
    and max(upper(segment)) >= duration_ms - least(45000, duration_ms / 20), false)
  from unnest(coverage) segment;
$$;
revoke all on function nuvio.friendship_title_completed(int8multirange,bigint) from public, anon, authenticated;

create table nuvio.friendship_titles (
  friend_a text not null,
  friend_b text not null,
  media text not null,
  watched_ms bigint not null check (watched_ms > 0),
  duration_ms bigint not null check (duration_ms > 0),
  coverage int8multirange not null default '{}',
  first_watched_at timestamptz not null,
  last_watched_at timestamptz not null,
  completed boolean generated always as (nuvio.friendship_title_completed(coverage, duration_ms)) stored,
  primary key (friend_a, friend_b, media),
  foreign key (friend_a, friend_b) references nuvio.friendship_levels on delete cascade
);

create or replace function public.social_friendship_sample(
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
  credited_before timestamptz;
  pair_a text;
  pair_b text;
  shared_ms bigint;
  title_duration bigint;
  media_start bigint;
  media_end bigint;
  media_coverage int8multirange;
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
  insert into nuvio.friendship_samples (
    owner, room, member, ticket, seq, segment, media, position_ms, rate, sampled_at, interval_start,
    interval_ticket, peer_proofs, interval_peer_proofs, interval_position_ms, duration_ms
  ) values (
    current_ticket.owner, current_ticket.room, current_ticket.member, p_ticket, p_seq, p_segment,
    current_ticket.media, p_position, p_rate, observed_at, start_at,
    case when start_at is not null and previous_ticket.expires_at >= current_ticket.issued_at then previous_ticket.ticket end,
    p_peers, array(select proof from unnest(p_peers) as proof where proof = any(previous.peer_proofs)),
    case when start_at is not null then previous.position_ms end, p_duration
  ) on conflict (owner) do update set
    room = excluded.room, member = excluded.member,
    ticket = excluded.ticket, seq = excluded.seq, segment = excluded.segment, media = excluded.media,
    position_ms = excluded.position_ms, rate = excluded.rate, sampled_at = excluded.sampled_at,
    interval_start = excluded.interval_start, interval_ticket = excluded.interval_ticket, peer_proofs = excluded.peer_proofs,
    interval_peer_proofs = excluded.interval_peer_proofs,
    interval_position_ms = excluded.interval_position_ms, duration_ms = excluded.duration_ms;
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
    pair_a := least(current_ticket.owner, peer.owner);
    pair_b := greatest(current_ticket.owner, peer.owner);
    select credited_until into credited_before from nuvio.friendship_levels
      where friend_a = pair_a and friend_b = pair_b for update;
    overlap_start := greatest(overlap_start, credited_before);
    shared_ms := floor(extract(epoch from overlap_end - overlap_start) * 1000)::bigint;
    if shared_ms <= 0 then continue; end if;

    insert into nuvio.friendship_levels as levels values (pair_a, pair_b, shared_ms, overlap_end)
    on conflict (friend_a, friend_b) do update set
      watched_ms = levels.watched_ms + excluded.watched_ms,
      credited_until = excluded.credited_until
    where levels.credited_until <= overlap_start;
    if not found then continue; end if;

    title_duration := least(current_ticket.duration_seconds * 1000::bigint, p_duration, peer.duration_ms);
    media_coverage := '{}'::int8multirange;
    if peer.interval_position_ms is not null then
      -- Intersect the positions reached by both players during the newly credited wall-clock interval.
      media_start := ceil(greatest(
        previous.position_ms + (p_position - previous.position_ms)
          * (extract(epoch from overlap_start - start_at) / extract(epoch from observed_at - start_at)),
        peer.interval_position_ms + (peer.position_ms - peer.interval_position_ms)
          * (extract(epoch from overlap_start - peer.interval_start) / extract(epoch from peer.sampled_at - peer.interval_start))
      ))::bigint;
      media_end := floor(least(
        title_duration,
        previous.position_ms + (p_position - previous.position_ms)
          * (extract(epoch from overlap_end - start_at) / extract(epoch from observed_at - start_at)),
        peer.interval_position_ms + (peer.position_ms - peer.interval_position_ms)
          * (extract(epoch from overlap_end - peer.interval_start) / extract(epoch from peer.sampled_at - peer.interval_start))
      ))::bigint;
      if media_end > media_start then
        media_coverage := int8multirange(int8range(media_start, media_end));
      end if;
    end if;
    insert into nuvio.friendship_titles as titles (
      friend_a, friend_b, media, watched_ms, duration_ms, coverage, first_watched_at, last_watched_at
    ) values (pair_a, pair_b, current_ticket.media, shared_ms, title_duration, media_coverage, overlap_start, overlap_end)
    on conflict (friend_a, friend_b, media) do update set
      watched_ms = titles.watched_ms + excluded.watched_ms,
      duration_ms = greatest(titles.duration_ms, excluded.duration_ms),
      coverage = titles.coverage + excluded.coverage,
      last_watched_at = excluded.last_watched_at;
  end loop;
  return true;
end;
$$;

commit;
