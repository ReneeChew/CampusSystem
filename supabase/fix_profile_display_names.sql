-- Run the entire script in the SQL Editor for the same project used by the app.
-- Passwords stay in Supabase Auth and are never copied into public.profiles.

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
        coalesce(
            nullif(trim(new.raw_user_meta_data ->> 'full_name'), ''),
            split_part(coalesce(new.email, ''), '@', 1)
        ),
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

-- Repair the two existing demo users in Authentication > Users.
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

-- Repair the matching profile names shown inside the app.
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

-- Repair registered profiles created by the old trigger, but leave edited names alone.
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
