begin;
-- A reservation also serves as a cleanup ticket if the client or upload disappears.
create table nuvio.social_avatars (
    object_id uuid primary key default gen_random_uuid(),
    owner text not null,
    created_at timestamptz not null default now(),
    delete_after timestamptz default now() + interval '15 minutes'
);
create index social_avatars_owner on nuvio.social_avatars(owner);
create index social_avatars_due on nuvio.social_avatars(delete_after) where delete_after is not null;
revoke all on nuvio.social_avatars from public, anon, authenticated;
grant select, insert, update, delete on nuvio.social_avatars to service_role;

create function public.social_avatar_prepare(p_owner text) returns uuid
language plpgsql security invoker set search_path = '' as $$
declare k uuid;
begin
    perform 1 from nuvio.profiles where owner=p_owner for update;
    if not found then return null; end if;
    if exists(select 1 from nuvio.social_avatars where owner=p_owner and created_at > now()-interval '5 seconds')
       or (select count(*) from nuvio.social_avatars where owner=p_owner) >= 8 then return null; end if;
    insert into nuvio.social_avatars(owner) values(p_owner) returning object_id into k;
    return k;
end $$;

-- Also cover restoring Trakt, choosing a catalog avatar and removing a profile.
create function nuvio.social_avatar_changed() returns trigger
language plpgsql security definer set search_path = '' as $$
declare prev text; next_ref text;
begin
    if tg_op <> 'INSERT' then prev := old.preferences->>'avatar'; end if;
    if tg_op <> 'DELETE' then next_ref := new.preferences->>'avatar'; end if;
    if next_ref is distinct from prev then
        if next_ref like 'r2:%' and not exists(
            select 1 from nuvio.social_avatars where owner=new.owner and delete_after is null
                and 'r2:' || object_id::text=next_ref
        ) then raise exception 'Invalid avatar reference'; end if;
        if prev like 'r2:%' then
            update nuvio.social_avatars set delete_after=now() where owner=old.owner
                and 'r2:' || object_id::text=prev and delete_after is null;
        end if;
    end if;
    return null;
end $$;
revoke all on function nuvio.social_avatar_changed() from public,anon,authenticated;
create trigger social_avatar_changed after insert or update of preferences or delete on nuvio.profiles
for each row execute function nuvio.social_avatar_changed();

create function public.social_avatar_commit(p_owner text,p_id uuid,p_prefs jsonb) returns boolean
language plpgsql security invoker set search_path = '' as $$
begin
    perform 1 from nuvio.profiles where owner=p_owner for update;
    if not found then return false; end if;
    update nuvio.social_avatars set delete_after=null where owner=p_owner and object_id=p_id and delete_after > now();
    if not found then return false; end if;
    update nuvio.profiles set preferences=p_prefs || jsonb_build_object('avatar','r2:' || p_id::text)
        where owner=p_owner;
    return true;
end $$;

-- Only expired reservations and retired objects can be acknowledged by the cleanup job.
create function public.social_avatar_cleanup(p_done uuid[]) returns setof uuid
language plpgsql security invoker set search_path = '' as $$
begin
    delete from nuvio.social_avatars where object_id=any(p_done) and delete_after <= now();
    return query select object_id from nuvio.social_avatars where delete_after <= now()
        order by delete_after limit 8;
end $$;
revoke all on function public.social_avatar_prepare(text), public.social_avatar_commit(text,uuid,jsonb),
    public.social_avatar_cleanup(uuid[]) from public,anon,authenticated;
grant execute on function public.social_avatar_prepare(text), public.social_avatar_commit(text,uuid,jsonb),
    public.social_avatar_cleanup(uuid[]) to service_role;
commit;
