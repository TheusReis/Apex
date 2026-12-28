begin;

alter table nuvio.progress add column verified_at timestamptz;

create function nuvio.stamp_verified_progress() returns trigger
language plpgsql set search_path = '' as $$
begin
    if new.verified and old.verified is distinct from true then
        new.verified_at := clock_timestamp();
    end if;
    return new;
end
$$;
revoke all on function nuvio.stamp_verified_progress() from public, anon, authenticated;
create trigger stamp_verified_progress
before update of verified on nuvio.progress
for each row execute function nuvio.stamp_verified_progress();

create or replace function public.social_save(who text, prefs jsonb, items jsonb, initial boolean)
returns boolean language plpgsql security invoker set search_path = '' as $$
begin
    if initial then
        insert into nuvio.profiles(owner, preferences) values (who, prefs) on conflict do nothing;
        return found;
    end if;
    update nuvio.profiles set preferences = coalesce(prefs, preferences) where owner = who;
    return found;
end
$$;

create or replace function public.social_read(who text) returns jsonb
language sql security invoker set search_path = '' as $$
    select jsonb_build_object(
        'prefs', preferences,
        'verified', coalesce((select jsonb_agg(film) from nuvio.progress where owner = who and verified), '[]'),
        'verification_dates', coalesce((select jsonb_object_agg(film, to_char(verified_at at time zone 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"'))
            from nuvio.progress where owner = who and verified and verified_at is not null), '{}'),
        'medals', '[]'::jsonb,
        'events', '[]'::jsonb
    )
    from nuvio.profiles where owner = who
$$;

commit;
