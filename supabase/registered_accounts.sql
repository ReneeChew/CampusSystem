-- All app accounts use this database table. Existing demo password hashes are copied
-- from Supabase Auth once; the app never calls Auth after this migration.
begin;

create schema if not exists extensions;
create extension if not exists pgcrypto with schema extensions;

create table if not exists public.registered_accounts (
    id uuid primary key default gen_random_uuid(),
    full_name text not null,
    email text not null unique,
    password_hash text not null,
    is_demo boolean not null default false,
    is_admin boolean not null default false,
    avatar_jpeg bytea,
    created_at timestamptz not null default now(),
    failed_logins integer not null default 0,
    locked_until timestamptz,
    constraint registered_name_not_blank check (length(trim(full_name)) > 0),
    constraint registered_email_lowercase check (email = lower(email))
);

create table if not exists public.registered_sessions (
    token_hash bytea primary key,
    account_id uuid not null references public.registered_accounts(id) on delete cascade,
    expires_at timestamptz not null
);

create index if not exists registered_sessions_account_idx
on public.registered_sessions(account_id);

-- Keep the two demo accounts' existing IDs and bcrypt password hashes.
-- Their old auth.users rows are left intact so this migration is reversible.
insert into public.registered_accounts
    (id, full_name, email, password_hash, is_demo, is_admin, created_at)
select u.id,
       case when lower(u.email) = 'admin@admin.tarc.edu.my'
            then 'Demo Admin' else 'Demo User' end,
       lower(u.email), u.encrypted_password, true,
       lower(u.email) = 'admin@admin.tarc.edu.my', u.created_at
from auth.users u
where lower(u.email) in ('admin@admin.tarc.edu.my', 'user@student.tarc.edu.my')
  and u.encrypted_password like '$2%'
on conflict (email) do nothing;

alter table public.registered_accounts enable row level security;
alter table public.registered_sessions enable row level security;
revoke all on public.registered_accounts from anon, authenticated;
revoke all on public.registered_sessions from anon, authenticated;

create or replace function public.registered_account_id(p_token text)
returns uuid language sql security definer set search_path = ''
as $$
    select account_id from public.registered_sessions
    where token_hash = extensions.digest(p_token, 'sha256')
      and expires_at > now()
    limit 1;
$$;

create or replace function public.register_account(
    p_full_name text, p_email text, p_password text
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare result_id uuid;
declare normalized_email text := lower(trim(p_email));
begin
    if nullif(trim(p_full_name), '') is null then
        raise exception 'Display name is required';
    end if;
    if normalized_email is null or normalized_email !~ '^[a-z0-9._%+-]+@(student|tutor)\.tarc\.edu\.my$' then
        raise exception 'Use a student or tutor college email';
    end if;
    if exists (select 1 from public.registered_accounts where email = normalized_email) then
        raise exception 'This email is already registered';
    end if;
    if normalized_email = 'user@student.tarc.edu.my' then
        raise exception 'This email is reserved for the demo account';
    end if;
    if p_password is null or length(p_password) < 6 then
        raise exception 'Password must be at least 6 characters';
    end if;

    insert into public.registered_accounts(full_name, email, password_hash)
    values (trim(p_full_name), normalized_email,
            extensions.crypt(p_password, extensions.gen_salt('bf', 12)))
    returning id into result_id;
    return public.login_registered_account(normalized_email, p_password);
exception when unique_violation then
    raise exception 'This email is already registered';
end;
$$;

create or replace function public.login_registered_account(
    p_email text, p_password text
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare account public.registered_accounts%rowtype;
declare new_token text;
begin
    select * into account from public.registered_accounts
    where email = lower(trim(p_email)) for update;
    if not found then
        return jsonb_build_object('error', 'Email or password is incorrect');
    end if;
    if account.locked_until > now() then
        return jsonb_build_object('error', 'Too many attempts. Try again later');
    end if;
    if p_password is null or account.password_hash is distinct from
        extensions.crypt(p_password, account.password_hash) then
        update public.registered_accounts
        set failed_logins = failed_logins + 1,
            locked_until = case when failed_logins + 1 >= 5
                then now() + interval '15 minutes' else null end
        where id = account.id;
        return jsonb_build_object('error', 'Email or password is incorrect');
    end if;

    update public.registered_accounts
    set failed_logins = 0, locked_until = null where id = account.id;
    new_token := encode(extensions.gen_random_bytes(32), 'hex');
    insert into public.registered_sessions(token_hash, account_id, expires_at)
    values (extensions.digest(new_token, 'sha256'), account.id,
            now() + interval '30 days');
    return jsonb_build_object('token', new_token, 'id', account.id);
end;
$$;

create or replace function public.get_registered_profile(p_token text)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare account public.registered_accounts%rowtype;
begin
    select * into account from public.registered_accounts
    where id = public.registered_account_id(p_token);
    if not found then raise exception 'Session expired. Please sign in again'; end if;
    return jsonb_build_object(
        'id', account.id, 'full_name', account.full_name,
        'email', account.email, 'created_at', account.created_at,
        'has_avatar', account.avatar_jpeg is not null,
        'is_demo', account.is_demo, 'is_admin', account.is_admin
    );
end;
$$;

-- Lets the two demo buttons follow an edited demo email on any device.
create or replace function public.get_demo_login_email(p_is_admin boolean)
returns text language sql security definer set search_path = ''
as $$
    select email from public.registered_accounts
    where is_demo and is_admin = p_is_admin
    limit 1;
$$;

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

create or replace function public.change_registered_password(
    p_token text, p_current_password text, p_new_password text
) returns void language plpgsql security definer set search_path = ''
as $$
declare account public.registered_accounts%rowtype;
begin
    select * into account from public.registered_accounts
    where id = public.registered_account_id(p_token) for update;
    if not found then raise exception 'Session expired. Please sign in again'; end if;
    if p_current_password is null or account.password_hash is distinct from
        extensions.crypt(p_current_password, account.password_hash) then
        raise exception 'Current password is incorrect';
    end if;
    if p_new_password = p_current_password then
        raise exception 'New password must be different from current password';
    end if;
    if length(p_new_password) < 6 then
        raise exception 'New password must be at least 6 characters';
    end if;
    update public.registered_accounts
    set password_hash = extensions.crypt(p_new_password, extensions.gen_salt('bf', 12))
    where id = account.id;
end;
$$;

create or replace function public.upload_registered_avatar(
    p_token text, p_jpeg_base64 text
) returns void language plpgsql security definer set search_path = ''
as $$
declare account_id uuid := public.registered_account_id(p_token);
declare photo bytea := decode(p_jpeg_base64, 'base64');
begin
    if account_id is null then raise exception 'Session expired. Please sign in again'; end if;
    if octet_length(photo) > 5242880 then raise exception 'Photo must be 5 MB or smaller'; end if;
    update public.registered_accounts set avatar_jpeg = photo where id = account_id;
end;
$$;

create or replace function public.download_registered_avatar(p_token text)
returns text language plpgsql security definer set search_path = ''
as $$
declare photo bytea;
begin
    select avatar_jpeg into photo from public.registered_accounts
    where id = public.registered_account_id(p_token);
    if not found then raise exception 'Session expired. Please sign in again'; end if;
    return encode(photo, 'base64');
end;
$$;

create or replace function public.logout_registered_account(p_token text)
returns void language sql security definer set search_path = ''
as $$
    delete from public.registered_sessions
    where token_hash = extensions.digest(p_token, 'sha256');
$$;

create or replace function public.delete_registered_account(p_token text)
returns void language plpgsql security definer set search_path = ''
as $$
begin
    delete from public.registered_accounts
    where id = public.registered_account_id(p_token) and not is_demo;
end;
$$;

-- Directly authenticates the demo account in one click and returns session token, id, and email
create or replace function public.demo_login_registered_account(
    p_is_admin boolean
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare account public.registered_accounts%rowtype;
declare new_token text;
begin
    select * into account from public.registered_accounts
    where is_demo = true and is_admin = p_is_admin
    limit 1;
    if not found then
        return jsonb_build_object('error', 'Demo account not found');
    end if;

    new_token := encode(extensions.gen_random_bytes(32), 'hex');
    insert into public.registered_sessions(token_hash, account_id, expires_at)
    values (extensions.digest(new_token, 'sha256'), account.id,
            now() + interval '30 days');
    return jsonb_build_object('token', new_token, 'id', account.id, 'email', account.email, 'is_admin', account.is_admin);
end;
$$;

revoke all on function public.registered_account_id(text) from public, anon, authenticated;
revoke all on function public.register_account(text,text,text) from public, anon, authenticated;
revoke all on function public.login_registered_account(text,text) from public, anon, authenticated;
revoke all on function public.get_registered_profile(text) from public, anon, authenticated;
revoke all on function public.get_demo_login_email(boolean) from public, anon, authenticated;
revoke all on function public.demo_login_registered_account(boolean) from public, anon, authenticated;
revoke all on function public.update_registered_profile(text,text,text) from public, anon, authenticated;
revoke all on function public.change_registered_password(text,text,text) from public, anon, authenticated;
revoke all on function public.upload_registered_avatar(text,text) from public, anon, authenticated;
revoke all on function public.download_registered_avatar(text) from public, anon, authenticated;
revoke all on function public.logout_registered_account(text) from public, anon, authenticated;
revoke all on function public.delete_registered_account(text) from public, anon, authenticated;

grant execute on function public.register_account(text,text,text) to anon;
grant execute on function public.login_registered_account(text,text) to anon;
grant execute on function public.get_registered_profile(text) to anon;
grant execute on function public.get_demo_login_email(boolean) to anon;
grant execute on function public.demo_login_registered_account(boolean) to anon;
grant execute on function public.update_registered_profile(text,text,text) to anon;
grant execute on function public.change_registered_password(text,text,text) to anon;
grant execute on function public.upload_registered_avatar(text,text) to anon;
grant execute on function public.download_registered_avatar(text) to anon;
grant execute on function public.logout_registered_account(text) to anon;
grant execute on function public.delete_registered_account(text) to anon;

commit;
