create function public.social_tmdb_key() returns text
language sql security definer set search_path = ''
as $fn$
  select decrypted_secret from vault.decrypted_secrets where name='nuvio_social_tmdb_v3'
$fn$;
revoke all on function public.social_tmdb_key() from public,anon,authenticated;
grant execute on function public.social_tmdb_key() to service_role;
