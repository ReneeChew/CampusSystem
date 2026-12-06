-- Retire the legacy profile table. The app uses registered_accounts instead.
drop table if exists public.profiles;
