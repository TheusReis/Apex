begin;

alter table nuvio.friendship_trakt_identities add column slug text;

create function public.social_friendship_bind_profile(p_owner text, p_trakt_id bigint, p_slug text)
returns void language sql security definer set search_path = '' as $$
  insert into nuvio.friendship_trakt_identities as identity (trakt_id, owner, slug)
  select p_trakt_id, owner, p_slug from nuvio.profiles where owner = p_owner
  on conflict (trakt_id) do update set slug = coalesce(excluded.slug, identity.slug)
    where identity.owner = excluded.owner and excluded.slug is distinct from identity.slug;
$$;

create index friendship_levels_friend_b_idx on nuvio.friendship_levels (friend_b, watched_ms desc);

create function public.social_friendship_ranking(p_viewer text, p_profile text)
returns jsonb language sql stable security definer set search_path = '' as $$
  select coalesce((
    select jsonb_agg(to_jsonb(top) order by top.watched_ms desc, top.peer)
    from (
      select peer.owner as peer, identity.slug, identity.trakt_id,
        peer.preferences->>'name' as name, peer.preferences->>'avatar' as avatar,
        levels.watched_ms, least(20, levels.watched_ms / 18000000) as level
      from (
        select friend_b as other, watched_ms from nuvio.friendship_levels where friend_a = p_profile
        union all
        select friend_a, watched_ms from nuvio.friendship_levels where friend_b = p_profile
      ) levels
      join nuvio.profiles peer on peer.owner = levels.other
      left join nuvio.friendship_trakt_identities identity on identity.owner = peer.owner
      where levels.watched_ms > 0 and (
        p_viewer in (p_profile, peer.owner) or (
          peer.preferences @> '{"share": true, "progress": true}'::jsonb
        )
      )
      order by levels.watched_ms desc, peer.owner
      limit 3
    ) top
  ), '[]'::jsonb)
  from nuvio.profiles subject
  where subject.owner = p_profile and exists (select from nuvio.profiles where owner = p_viewer)
    and (p_viewer = p_profile or subject.preferences @> '{"share": true, "progress": true}'::jsonb);
$$;

revoke all on function public.social_friendship_bind_profile(text,bigint,text),
  public.social_friendship_ranking(text,text) from public, anon, authenticated;
grant execute on function public.social_friendship_bind_profile(text,bigint,text),
  public.social_friendship_ranking(text,text) to service_role;

commit;
