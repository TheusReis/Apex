begin;
-- Only the authenticated Social edge function supplies the owner.
create function public.social_playback_gaps(who text) returns jsonb
language sql stable security invoker set search_path = '' as $$
  select coalesce(jsonb_object_agg(p.film, jsonb_build_object(
    'duration', p.duration,
    'ranges', (select jsonb_agg(jsonb_build_array(lower(r), upper(r)) order by lower(r))
       from unnest(int4multirange(int4range(0,p.duration)) - p.coverage) r)
  )), '{}'::jsonb)
  from nuvio.progress p where p.owner = who and not p.verified and not isempty(p.coverage)
$$;
revoke all on function public.social_playback_gaps(text) from public, anon, authenticated;
grant execute on function public.social_playback_gaps(text) to service_role;
commit;
