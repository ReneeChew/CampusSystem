-- Keep admin accounts on @admin.tarc.edu.my while allowing the local part to change.
create or replace function public.update_registered_profile(
    p_token text, p_full_name text, p_email text
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare account_id uuid := public.registered_account_id(p_token);
declare normalized_email text := lower(trim(p_email));
declare account_is_admin boolean;
begin
    if account_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into account_is_admin
    from public.registered_accounts where id = account_id;
    if nullif(trim(p_full_name), '') is null then
        raise exception 'Display name is required';
    end if;
    if account_is_admin and
       (normalized_email is null or
        normalized_email !~ '^[a-z0-9._%+-]+@admin\.tarc\.edu\.my$') then
        raise exception 'Admin email must use admin.tarc.edu.my';
    end if;
    if not account_is_admin and
       (normalized_email is null or
        normalized_email !~ '^[a-z0-9._%+-]+@(student|tutor)\.tarc\.edu\.my$') then
        raise exception 'Use a student or tutor college email';
    end if;
    if normalized_email = 'user@student.tarc.edu.my' and
       not (select is_demo and not is_admin from public.registered_accounts
            where id = account_id) then
        raise exception 'This email is reserved for the demo account';
    end if;
    update public.registered_accounts
    set full_name = trim(p_full_name), email = normalized_email
    where id = account_id;
    return public.get_registered_profile(p_token);
exception when unique_violation then
    raise exception 'This email is already registered';
end;
$$;
