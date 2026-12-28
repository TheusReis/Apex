begin;
alter table nuvio.social_avatars add column file_id text;

create function public.social_imagekit_commit(p_owner text,p_id uuid,p_prefs jsonb,p_file text) returns boolean
language plpgsql security invoker set search_path='' as $$
begin
    if p_file is null or length(p_file) not between 1 and 128 then return false; end if;
    if not public.social_avatar_commit(p_owner,p_id,p_prefs) then return false; end if;
    update nuvio.social_avatars set file_id=p_file where object_id=p_id and owner=p_owner;
    return true;
end $$;

create function public.social_imagekit_due() returns table(object_id uuid,file_id text,expired boolean)
language sql security invoker set search_path='' as $$
    select a.object_id,a.file_id,a.delete_after < now()-interval '1 hour'
    from nuvio.social_avatars a where a.delete_after <= now()
    order by a.delete_after limit 8
$$;
revoke all on function public.social_imagekit_commit(text,uuid,jsonb,text),public.social_imagekit_due() from public,anon,authenticated;
grant execute on function public.social_imagekit_commit(text,uuid,jsonb,text),public.social_imagekit_due() to service_role;
commit;
