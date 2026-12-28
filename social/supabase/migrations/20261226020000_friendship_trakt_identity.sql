begin;

create table nuvio.friendship_trakt_identities (
  trakt_id bigint primary key check (trakt_id > 0),
  owner text not null unique references nuvio.profiles on delete cascade
);

create function public.social_friendship_bind_trakt(p_owner text, p_trakt_id bigint)
returns void language sql security definer set search_path = '' as $$
  insert into nuvio.friendship_trakt_identities (trakt_id, owner)
  select p_trakt_id, owner from nuvio.profiles where owner = p_owner
  on conflict do nothing;
$$;

create function public.social_friendship_resolve_trakt(p_trakt_ids bigint[])
returns jsonb language sql stable security definer set search_path = '' as $$
  select coalesce(jsonb_object_agg(trakt_id, owner), '{}'::jsonb)
  from nuvio.friendship_trakt_identities where trakt_id = any(p_trakt_ids);
$$;

revoke all on function public.social_friendship_bind_trakt(text,bigint),
  public.social_friendship_resolve_trakt(bigint[]) from public, anon, authenticated;
grant execute on function public.social_friendship_bind_trakt(text,bigint),
  public.social_friendship_resolve_trakt(bigint[]) to service_role;

commit;
