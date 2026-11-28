-- Complete, repeatable setup for this app. Run the whole file in Supabase SQL Editor.
-- Passwords are managed by Supabase Auth; do not store them in public.profiles.

begin;

-- 1. Profile data used by the Android app.
create table if not exists public.profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    full_name text not null default '',
    avatar_path text,
    created_at timestamptz not null default now()
);

alter table public.profiles
    add column if not exists full_name text not null default '',
    add column if not exists avatar_path text,
    add column if not exists created_at timestamptz not null default now();

alter table public.profiles
    alter column created_at set default now();

alter table public.profiles enable row level security;
revoke all on table public.profiles from anon, authenticated;
grant select, update on table public.profiles to authenticated;

drop policy if exists "Users can read their own profile" on public.profiles;
drop policy if exists "Users can update their own profile" on public.profiles;

create policy "Users can read their own profile"
on public.profiles for select to authenticated
using ((select auth.uid()) = id);

create policy "Users can update their own profile"
on public.profiles for update to authenticated
using ((select auth.uid()) = id)
with check ((select auth.uid()) = id);

-- 2. A new profile uses the registered Full name from Auth metadata.
create or replace function public.create_profile_for_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    insert into public.profiles (id, full_name, created_at)
    values (
        new.id,
        case lower(new.email)
            when 'admin@admin.tarc.edu.my' then 'Demo Admin'
            when 'user@student.tarc.edu.my' then 'Demo User'
            else coalesce(
                nullif(trim(new.raw_user_meta_data ->> 'full_name'), ''),
                split_part(coalesce(new.email, ''), '@', 1)
            )
        end,
        new.created_at
    )
    on conflict (id) do nothing;
    return new;
end;
$$;

drop trigger if exists on_auth_user_created_profile on auth.users;
create trigger on_auth_user_created_profile
after insert on auth.users
for each row
execute function public.create_profile_for_new_user();

-- 3. Create any missing profiles for existing Auth users.
insert into public.profiles (id, full_name, created_at)
select
    u.id,
    case lower(u.email)
        when 'admin@admin.tarc.edu.my' then 'Demo Admin'
        when 'user@student.tarc.edu.my' then 'Demo User'
        else coalesce(
            nullif(trim(u.raw_user_meta_data ->> 'full_name'), ''),
            split_part(coalesce(u.email, ''), '@', 1)
        )
    end,
    u.created_at
from auth.users as u
on conflict (id) do nothing;

-- 4. Fix demo names in both Authentication > Users and the app.
update auth.users
set raw_user_meta_data = coalesce(raw_user_meta_data, '{}'::jsonb)
    || jsonb_build_object(
        'full_name',
        case lower(email)
            when 'admin@admin.tarc.edu.my' then 'Demo Admin'
            else 'Demo User'
        end
    ),
    raw_app_meta_data = coalesce(raw_app_meta_data, '{}'::jsonb)
    || case lower(email)
        when 'admin@admin.tarc.edu.my' then '{"role":"admin","demo_account":true}'::jsonb
        else '{"demo_account":true}'::jsonb
    end
where lower(email) in (
    'admin@admin.tarc.edu.my',
    'user@student.tarc.edu.my'
);

update public.profiles as p
set full_name = case lower(u.email)
    when 'admin@admin.tarc.edu.my' then 'Demo Admin'
    else 'Demo User'
end
from auth.users as u
where p.id = u.id
  and lower(u.email) in (
      'admin@admin.tarc.edu.my',
      'user@student.tarc.edu.my'
  );

-- Repair registered profiles made by the old email-prefix trigger.
-- Keep names that users already changed themselves.
update public.profiles as p
set full_name = trim(u.raw_user_meta_data ->> 'full_name')
from auth.users as u
where p.id = u.id
  and lower(u.email) not in (
      'admin@admin.tarc.edu.my',
      'user@student.tarc.edu.my'
  )
  and nullif(trim(u.raw_user_meta_data ->> 'full_name'), '') is not null
  and p.full_name in ('', split_part(coalesce(u.email, ''), '@', 1));

-- 5. Private profile photos. The app stores only the path in profiles.
insert into storage.buckets (
    id, name, public, file_size_limit, allowed_mime_types
)
values (
    'avatars', 'avatars', false, 5242880, array['image/jpeg']
)
on conflict (id) do update
set public = false,
    file_size_limit = 5242880,
    allowed_mime_types = array['image/jpeg'];

drop policy if exists "Users upload their own avatar" on storage.objects;
drop policy if exists "Users read their own avatar" on storage.objects;

create policy "Users upload their own avatar"
on storage.objects for insert to authenticated
with check (
    bucket_id = 'avatars'
    and (storage.foldername(name))[1] = (select auth.uid())::text
);

create policy "Users read their own avatar"
on storage.objects for select to authenticated
using (
    bucket_id = 'avatars'
    and (storage.foldername(name))[1] = (select auth.uid())::text
);

commit;
