begin;

-- A version is opaque. Never put a title, timestamp or count into a presence response.
alter table nuvio.profiles add column feed_revision uuid not null default gen_random_uuid();

create function nuvio.bump_feed_preferences() returns trigger language plpgsql set search_path = '' as $$
begin
  if new.preferences is distinct from old.preferences then
    new.feed_revision := gen_random_uuid();
  end if;
  return new;
end $$;
create trigger feed_preferences before update of preferences on nuvio.profiles
  for each row execute function nuvio.bump_feed_preferences();

create function nuvio.bump_feed_progress() returns trigger language plpgsql security definer set search_path = '' as $$
begin
  if tg_op = 'DELETE' then
    if old.verified then update nuvio.profiles set feed_revision = gen_random_uuid() where owner = old.owner; end if;
  elsif tg_op = 'INSERT' then
    if new.verified then update nuvio.profiles set feed_revision = gen_random_uuid() where owner = new.owner; end if;
  elsif new.verified is distinct from old.verified or
        (new.verified and new.verified_at is distinct from old.verified_at) then
    update nuvio.profiles set feed_revision = gen_random_uuid() where owner = new.owner;
  end if;
  return null;
end $$;
create trigger feed_progress after insert or update of verified, verified_at or delete on nuvio.progress
  for each row execute function nuvio.bump_feed_progress();
revoke all on function nuvio.bump_feed_preferences(), nuvio.bump_feed_progress() from public, anon, authenticated;

create function public.social_feed_active(p_owner text) returns boolean
language sql stable security invoker set search_path = '' as $$
  select exists(select 1 from nuvio.profiles where owner = p_owner);
$$;

-- The edge function resolves and authorizes the targets. No preferences or raw
-- progress leave the server. Unchanged rows avoid rebuilding verified history.
create function public.social_feed_batch(p_targets jsonb) returns jsonb
language sql stable security invoker set search_path = '' as $$
  with targets as (
    select key as slug, value->>'owner' as owner, value->>'revision' as revision
    from jsonb_each(p_targets) limit 10
  )
  -- Private progress must not be inferable from a change marker. Shared
  -- achievements are still available through the regular authorized read.
  select coalesce(jsonb_object_agg(t.slug,
    jsonb_build_object('revision', v.visible, 'same', coalesce(t.revision = v.visible, false)) ||
    case when t.revision = v.visible then '{}'::jsonb
         else public.social_read(p.owner) - 'prefs' - 'medals' - 'events' end
  ), '{}'::jsonb)
  from targets t join nuvio.profiles p on p.owner = t.owner
  cross join lateral (select case when p.preferences @> '{"progress":true}'
    then p.feed_revision::text end as visible) v
  where p.preferences @> '{"share":true,"feed":true}';
$$;
revoke all on function public.social_feed_active(text), public.social_feed_batch(jsonb) from public, anon, authenticated;
grant execute on function public.social_feed_active(text), public.social_feed_batch(jsonb) to service_role;

-- Optional companion to the existing poll. Never accept an owner from the caller.
-- A valid room ticket limits hints to its own mutual friends. The client must
-- re-authorize every refresh with the Social edge function.
create function public.social_room_poll(p_ticket uuid, p_data jsonb) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
  result jsonb;
  changes jsonb;
begin
  result := public.social_room(p_ticket, 'poll', p_data);
  if result ? 'error' or jsonb_typeof(p_data->'feed') is distinct from 'object' then return result; end if;
  with wanted as (select key, value from jsonb_each_text(p_data->'feed') limit 10)
  select coalesce(jsonb_agg(w.key), '[]'::jsonb) into changes
    from wanted w
    join nuvio.room_sessions s on s.ticket = p_ticket and s.expires > now() and s.friends ? w.key
    left join nuvio.friendship_trakt_identities i on i.trakt_id::text = s.friends->>w.key
    left join nuvio.profiles p on p.owner = coalesce(i.owner, s.friends->>w.key)
   where w.value is distinct from case when p.preferences @> '{"share":true,"feed":true,"progress":true}'
     then p.feed_revision::text else '-' end;
  return result || jsonb_build_object('feedChanged', changes);
end $$;
revoke all on function public.social_room_poll(uuid,jsonb) from public;
grant execute on function public.social_room_poll(uuid,jsonb) to anon, authenticated, service_role;
commit;
