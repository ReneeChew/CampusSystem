-- Appointments and Saved Items tables and RPCs for Campus System.
-- Run this script in your Supabase SQL Editor.
begin;

alter table public.item_reports add column if not exists status text not null default 'Available';
alter table public.item_reports alter column status set default 'Available';
alter table public.item_reports drop constraint if exists item_reports_status_check;
alter table public.item_reports add constraint item_reports_status_check check (status in ('active', 'Active', 'Available', 'available', 'reserved', 'Reserved', 'completed', 'Completed', 'cancelled', 'Cancelled', 'collected', 'Collected', 'closed', 'Closed'));

-- ============================================================================
-- 1. SAVED_ITEM TABLE
-- ============================================================================
create table if not exists public.saved_item (
    id uuid not null default gen_random_uuid(),
    user_id uuid not null,
    report_id uuid not null,
    note text not null default ''::text,
    created_at timestamp with time zone not null default now(),
    updated_at timestamp with time zone not null default now(),
    constraint saved_item_pkey primary key (id),
    constraint saved_item_user_id_fkey foreign key (user_id) references public.registered_accounts(id) on delete cascade,
    constraint saved_item_report_id_fkey foreign key (report_id) references public.item_reports(id) on delete cascade,
    constraint saved_item_user_report_unique unique (user_id, report_id)
);

create index if not exists saved_item_user_idx
on public.saved_item(user_id, created_at desc);

create index if not exists saved_item_report_idx
on public.saved_item(report_id);

-- Plural alias view so both 'saved_item' and 'saved_items' are supported
create or replace view public.saved_items as
select * from public.saved_item;

alter table public.saved_item enable row level security;
revoke all on public.saved_item from anon, authenticated;
revoke all on public.saved_items from anon, authenticated;

-- ============================================================================
-- 2. APPOINTMENT TABLE
-- ============================================================================
create table if not exists public.appointment (
    id uuid not null default gen_random_uuid(),
    user_id uuid not null,
    report_id uuid not null,
    item_name text not null check (length(trim(both from item_name)) > 0),
    location text not null check (length(trim(both from location)) > 0),
    scheduled_date date not null,
    scheduled_time text not null check (length(trim(both from scheduled_time)) > 0),
    status text not null default 'Scheduled'::text,
    created_at timestamp with time zone not null default now(),
    updated_at timestamp with time zone not null default now(),
    constraint appointment_pkey primary key (id),
    constraint appointment_user_id_fkey foreign key (user_id) references public.registered_accounts(id) on delete cascade,
    constraint appointment_report_id_fkey foreign key (report_id) references public.item_reports(id) on delete cascade
);

-- Safely check public.appointment table and drop appointment status constraints if present
do $$
begin
    if exists (
        select 1 from pg_constraint c
        join pg_class t on t.oid = c.conrelid
        join pg_namespace n on n.oid = c.connamespace
        where n.nspname = 'public'
          and t.relname = 'appointment'
          and c.conname = 'appointment_status_check'
          and pg_get_constraintdef(c.oid) ilike '%status%'
    ) then
        alter table public.appointment drop constraint appointment_status_check;
    end if;

    if exists (
        select 1 from pg_constraint c
        join pg_class t on t.oid = c.conrelid
        join pg_namespace n on n.oid = c.connamespace
        where n.nspname = 'public'
          and t.relname = 'appointment'
          and c.conname = 'appointment_status_check1'
          and pg_get_constraintdef(c.oid) ilike '%status%'
    ) then
        alter table public.appointment drop constraint appointment_status_check1;
    end if;
end $$;

alter table public.appointment add constraint appointment_status_check check (status in ('Scheduled', 'Rescheduled', 'Completed', 'Cancelled', 'Expired'));

create index if not exists appointment_user_idx
on public.appointment(user_id, scheduled_date desc);

create index if not exists appointment_report_idx
on public.appointment(report_id);

-- Plural alias view so both 'appointment' and 'appointments' are supported
create or replace view public.appointments as
select * from public.appointment;

alter table public.appointment enable row level security;
revoke all on public.appointment from anon, authenticated;
revoke all on public.appointments from anon, authenticated;

-- ============================================================================
-- 3. SAVED_ITEM RPC FUNCTIONS
-- ============================================================================

-- List saved items for current user (existing watchlist entries remain visible with status and booking user ID)
create or replace function public.list_saved_items(p_token text)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select coalesce(jsonb_agg(jsonb_build_object(
        'id', r.id,
        'item_name', r.item_name,
        'category', r.category,
        'location', r.location,
        'kind', r.kind,
        'happened_on', r.happened_on,
        'description', r.description,
        'has_photo', r.photo_jpeg is not null,
        'note', s.note,
        'status', case
            when exists (
                select 1 from public.appointment a
                where a.report_id = r.id and a.status in ('Scheduled', 'Rescheduled')
            ) then 'reserved'
            when lower(r.status) in ('completed', 'collected', 'closed', 'cancelled') then lower(r.status)
            else 'Available'
        end,
        'booking_user_id', (
            select a.user_id
            from public.appointment a
            where a.report_id = r.id
              and a.status in ('Scheduled', 'Rescheduled')
            order by a.created_at desc
            limit 1
        )
    ) order by s.created_at desc), '[]'::jsonb)
    into result
    from public.saved_item s
    join public.item_reports r on r.id = s.report_id
    where s.user_id = actor_id;
    return result;
end;
$$;

-- Add or update saved item note in watchlist
-- Prevents users from adding reserved items to their watchlist, while preserving existing watchlist entries
create or replace function public.save_item_to_watchlist(
    p_token text, p_report_id uuid, p_note text default ''
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare result jsonb;
declare v_already_saved boolean;
declare v_is_reserved boolean;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    if not exists (select 1 from public.item_reports where id = p_report_id) then
        raise exception 'Item report not found';
    end if;

    select exists (
        select 1 from public.saved_item
        where user_id = actor_id and report_id = p_report_id
    ) into v_already_saved;

    select (
        exists (
            select 1 from public.appointment
            where report_id = p_report_id and status in ('Scheduled', 'Rescheduled')
        )
    ) into v_is_reserved
    from public.item_reports
    where id = p_report_id;

    -- Prevent adding reserved items to watchlist if not already in user's watchlist
    if v_is_reserved and not v_already_saved then
        raise exception 'This item is reserved and cannot be added to your watchlist.';
    end if;

    insert into public.saved_item(user_id, report_id, note)
    values (actor_id, p_report_id, coalesce(trim(p_note), ''))
    on conflict (user_id, report_id) do update
    set note = coalesce(trim(p_note), ''), updated_at = now();

    select jsonb_build_object(
        'id', r.id,
        'item_name', r.item_name,
        'category', r.category,
        'location', r.location,
        'kind', r.kind,
        'happened_on', r.happened_on,
        'description', r.description,
        'has_photo', r.photo_jpeg is not null,
        'note', s.note,
        'status', case
            when exists (
                select 1 from public.appointment a
                where a.report_id = r.id and a.status in ('Scheduled', 'Rescheduled')
            ) then 'reserved'
            when lower(r.status) in ('completed', 'collected', 'closed', 'cancelled') then lower(r.status)
            else 'Available'
        end,
        'booking_user_id', (
            select a.user_id
            from public.appointment a
            where a.report_id = r.id
              and a.status in ('Scheduled', 'Rescheduled')
            order by a.created_at desc
            limit 1
        )
    ) into result
    from public.saved_item s
    join public.item_reports r on r.id = s.report_id
    where s.user_id = actor_id and s.report_id = p_report_id;

    return result;
end;
$$;

-- Update note on existing saved item
create or replace function public.update_saved_item_note(
    p_token text, p_report_id uuid, p_note text
) returns void language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    update public.saved_item
    set note = coalesce(trim(p_note), ''), updated_at = now()
    where user_id = actor_id and report_id = p_report_id;
    if not found then
        raise exception 'Saved item not found';
    end if;
end;
$$;

-- Remove an item from user's saved items
create or replace function public.remove_from_saved_items(
    p_token text, p_report_id uuid
) returns void language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    delete from public.saved_item
    where user_id = actor_id and report_id = p_report_id;
end;
$$;

-- ============================================================================
-- 4. APPOINTMENT RPC FUNCTIONS
-- ============================================================================

-- List appointments (admins see all campus appointments, students see their own)
create or replace function public.list_appointments(p_token text)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into actor_is_admin from public.registered_accounts where id = actor_id;

    select coalesce(jsonb_agg(jsonb_build_object(
        'id', a.id,
        'report_id', a.report_id,
        'user_id', a.user_id,
        'item_name', a.item_name,
        'location', a.location,
        'scheduled_date', to_char(a.scheduled_date, 'YYYY-MM-DD'),
        'scheduled_time', a.scheduled_time,
        'status', a.status,
        'user_name', u.full_name,
        'user_email', u.email
    ) order by a.scheduled_date desc, a.created_at desc), '[]'::jsonb)
    into result
    from public.appointment a
    join public.registered_accounts u on u.id = a.user_id
    where (actor_is_admin or a.user_id = actor_id);

    return result;
end;
$$;

-- Get time slot availability for a given date (Fixed slots: 09:00 AM, 11:00 AM, 02:00 PM, 04:00 PM, max capacity = 3, max 30 days)
create or replace function public.get_slot_availability(
    p_token text, p_date date
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare slot text;
declare max_cap int := 3;
declare booked int;
declare kl_today date := (now() at time zone 'Asia/Kuala_Lumpur')::date;
declare kl_tomorrow date := kl_today + 1;
declare kl_max_date date := kl_today + 30;
declare kl_now time := (now() at time zone 'Asia/Kuala_Lumpur')::time;
declare is_invalid_range boolean;
declare is_weekend boolean;
declare is_today boolean;
declare slot_passed boolean;
declare slots_result jsonb := '[]'::jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    if p_date is null then raise exception 'Date is required'; end if;

    is_invalid_range := p_date < kl_tomorrow or p_date > kl_max_date;
    is_weekend := extract(isodow from p_date) in (6, 7);
    is_today := (p_date = kl_today);

    foreach slot in array array['09:00 AM', '11:00 AM', '02:00 PM', '04:00 PM']
    loop
        -- Always calculate the actual booked_count from the database, including past dates and weekends
        select count(*) into booked
        from public.appointment
        where scheduled_date = p_date
          and scheduled_time = slot
          and status in ('Scheduled', 'Rescheduled');

        if is_today then
            slot_passed := case slot
                when '09:00 AM' then kl_now >= time '09:00:00'
                when '11:00 AM' then kl_now >= time '11:00:00'
                when '02:00 PM' then kl_now >= time '14:00:00'
                when '04:00 PM' then kl_now >= time '16:00:00'
                else false
            end;
        else
            slot_passed := false;
        end if;

        slots_result := slots_result || jsonb_build_object(
            'time', slot,
            'max_capacity', max_cap,
            'booked_count', booked,
            'available', (not is_invalid_range and not is_weekend and not slot_passed and booked < max_cap)
        );
    end loop;

    return slots_result;
end;
$$;

-- Schedule a new appointment with slot capacity check and concurrency locking (30-day booking limit)
create or replace function public.schedule_appointment(
    p_token text, p_report_id uuid, p_item_name text,
    p_location text, p_scheduled_date date, p_scheduled_time text
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare slot_time text := trim(p_scheduled_time);
declare max_cap int := 3;
declare booked int;
declare appt_id uuid;
declare curr_status text;
declare kl_today date := (now() at time zone 'Asia/Kuala_Lumpur')::date;
declare kl_tomorrow date := kl_today + 1;
declare kl_max_date date := kl_today + 30;
declare kl_now time := (now() at time zone 'Asia/Kuala_Lumpur')::time;
declare user_active_count int;
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    if nullif(trim(p_item_name), '') is null or nullif(trim(p_location), '') is null
       or slot_time is null or p_scheduled_date is null then
        raise exception 'Complete all required appointment fields';
    end if;

    if slot_time not in ('09:00 AM', '11:00 AM', '02:00 PM', '04:00 PM') then
        raise exception 'Invalid time slot. Choose 09:00 AM, 11:00 AM, 02:00 PM, or 04:00 PM';
    end if;

    -- Date validations: Asia/Kuala_Lumpur timezone, tomorrow to 30 days, reject weekends
    if p_scheduled_date < kl_tomorrow or p_scheduled_date > kl_max_date then
        raise exception 'Collection date must be between tomorrow and 30 days from today.';
    end if;
    if extract(isodow from p_scheduled_date) in (6, 7) then
        raise exception 'Weekends (Saturday and Sunday) are not available for booking.';
    end if;

    -- Past time slot validation if booking for today in KL timezone
    if p_scheduled_date = kl_today then
        if slot_time = '09:00 AM' and kl_now >= time '09:00:00' then
            raise exception 'This time slot has already started or passed today.';
        elsif slot_time = '11:00 AM' and kl_now >= time '11:00:00' then
            raise exception 'This time slot has already started or passed today.';
        elsif slot_time = '02:00 PM' and kl_now >= time '14:00:00' then
            raise exception 'This time slot has already started or passed today.';
        elsif slot_time = '04:00 PM' and kl_now >= time '16:00:00' then
            raise exception 'This time slot has already started or passed today.';
        end if;
    end if;

    -- User advisory transaction lock to make maximum 3 active appointments per user safe under simultaneous requests
    perform pg_advisory_xact_lock(hashtext('user_appt_' || actor_id::text)::bigint);

    -- Enforce maximum of 3 active appointments per user
    select count(*) into user_active_count
    from public.appointment
    where user_id = actor_id
      and status in ('Scheduled', 'Rescheduled');

    if user_active_count >= max_cap then
        raise exception 'You have reached the maximum limit of 3 active appointments.';
    end if;

    -- Prevent user from having multiple active appointments for the same item
    if exists (
        select 1 from public.appointment
        where user_id = actor_id
          and report_id = p_report_id
          and status in ('Scheduled', 'Rescheduled')
    ) then
        raise exception 'You already have an active appointment for this item.';
    end if;

    -- Concurrency control: Lock the target item row FOR UPDATE to prevent race conditions
    select status into curr_status
    from public.item_reports
    where id = p_report_id
    for update;

    if not found then
        raise exception 'Item report not found';
    end if;

    -- Prevent scheduling if item status is Collected, Completed, Closed or Cancelled
    if lower(curr_status) in ('collected', 'completed', 'closed', 'cancelled') then
        raise exception 'This item is collected, completed, closed, or cancelled and cannot be scheduled.';
    end if;

    -- Check existing active appointments for this item (across all users)
    if exists (
        select 1 from public.appointment
        where report_id = p_report_id and status in ('Scheduled', 'Rescheduled')
    ) then
        raise exception 'This item is already reserved with a scheduled appointment.';
    end if;

    -- Concurrency control: Advisory lock for date and slot_time to prevent race conditions on capacity
    perform pg_advisory_xact_lock(hashtext(p_scheduled_date::text || '|' || slot_time)::bigint);

    -- Check time slot capacity (only Scheduled and Rescheduled count towards capacity)
    select count(*) into booked
    from public.appointment
    where scheduled_date = p_scheduled_date
      and scheduled_time = slot_time
      and status in ('Scheduled', 'Rescheduled');

    if booked >= max_cap then
        raise exception 'Selected time slot is fully booked. Please choose another slot or date.';
    end if;

    insert into public.appointment (
        user_id, report_id, item_name, location, scheduled_date, scheduled_time, status
    ) values (
        actor_id, p_report_id, trim(p_item_name), trim(p_location),
        p_scheduled_date, slot_time, 'Scheduled'
    ) returning id into appt_id;

    -- Update item report status to reserved only if not already terminal (collected, completed, closed, cancelled)
    update public.item_reports
    set status = 'reserved', updated_at = now()
    where id = p_report_id
      and lower(status) not in ('collected', 'completed', 'closed', 'cancelled');

    select jsonb_build_object(
        'id', a.id,
        'report_id', a.report_id,
        'user_id', a.user_id,
        'item_name', a.item_name,
        'location', a.location,
        'scheduled_date', to_char(a.scheduled_date, 'YYYY-MM-DD'),
        'scheduled_time', a.scheduled_time,
        'status', a.status
    ) into result
    from public.appointment a
    where a.id = appt_id;

    return result;
end;
$$;

-- Reschedule an appointment with slot capacity check and concurrency locking (30-day booking limit)
create or replace function public.reschedule_appointment(
    p_token text, p_appointment_id uuid, p_new_date date, p_new_time text
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
declare slot_time text := trim(p_new_time);
declare max_cap int := 3;
declare booked int;
declare v_report_id uuid;
declare v_appt_status text;
declare v_user_id uuid;
declare curr_status text;
declare kl_today date := (now() at time zone 'Asia/Kuala_Lumpur')::date;
declare kl_tomorrow date := kl_today + 1;
declare kl_max_date date := kl_today + 30;
declare kl_now time := (now() at time zone 'Asia/Kuala_Lumpur')::time;
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into actor_is_admin from public.registered_accounts where id = actor_id;

    if p_new_date is null or slot_time is null then
        raise exception 'Enter valid date and time';
    end if;

    if slot_time not in ('09:00 AM', '11:00 AM', '02:00 PM', '04:00 PM') then
        raise exception 'Invalid time slot. Choose 09:00 AM, 11:00 AM, 02:00 PM, or 04:00 PM';
    end if;

    -- Date validations: Asia/Kuala_Lumpur timezone, tomorrow to 30 days, reject weekends
    if p_new_date < kl_tomorrow or p_new_date > kl_max_date then
        raise exception 'Collection date must be between tomorrow and 30 days from today.';
    end if;
    if extract(isodow from p_new_date) in (6, 7) then
        raise exception 'Weekends (Saturday and Sunday) are not available for booking.';
    end if;

    -- Past time slot validation if rescheduling for today in KL timezone
    if p_new_date = kl_today then
        if slot_time = '09:00 AM' and kl_now >= time '09:00:00' then
            raise exception 'This time slot has already started or passed today.';
        elsif slot_time = '11:00 AM' and kl_now >= time '11:00:00' then
            raise exception 'This time slot has already started or passed today.';
        elsif slot_time = '02:00 PM' and kl_now >= time '14:00:00' then
            raise exception 'This time slot has already started or passed today.';
        elsif slot_time = '04:00 PM' and kl_now >= time '16:00:00' then
            raise exception 'This time slot has already started or passed today.';
        end if;
    end if;

    -- Lock the target appointment row using SELECT ... FOR UPDATE and revalidate status and get v_user_id
    select report_id, status, user_id into v_report_id, v_appt_status, v_user_id
    from public.appointment
    where id = p_appointment_id and (user_id = actor_id or actor_is_admin)
    for update;

    if v_report_id is null then
        raise exception 'Appointment not found or permission denied';
    end if;

    -- Reschedule Validation: only allow appointments with Scheduled or Rescheduled status
    if v_appt_status not in ('Scheduled', 'Rescheduled') then
        raise exception 'Only scheduled or rescheduled appointments can be rescheduled.';
    end if;

    -- User advisory lock using the appointment owner's v_user_id instead of actor_id
    perform pg_advisory_xact_lock(hashtext('user_appt_' || v_user_id::text)::bigint);

    -- Concurrency control: Lock the target item report row FOR UPDATE to prevent race conditions
    select status into curr_status
    from public.item_reports
    where id = v_report_id
    for update;

    if not found then
        raise exception 'Item report not found';
    end if;

    -- Prevent rescheduling if item status is Collected, Completed, Closed or Cancelled
    if lower(curr_status) in ('collected', 'completed', 'closed', 'cancelled') then
        raise exception 'This item is collected, completed, closed, or cancelled and cannot be rescheduled.';
    end if;

    -- Prevent user from having multiple active appointments for the same item (excluding current appointment)
    if exists (
        select 1 from public.appointment
        where user_id = v_user_id
          and report_id = v_report_id
          and status in ('Scheduled', 'Rescheduled')
          and id != p_appointment_id
    ) then
        raise exception 'You already have an active appointment for this item.';
    end if;

    -- Concurrency control: Advisory lock for date and slot_time to prevent race conditions on capacity
    perform pg_advisory_xact_lock(hashtext(p_new_date::text || '|' || slot_time)::bigint);

    select count(*) into booked
    from public.appointment
    where scheduled_date = p_new_date
      and scheduled_time = slot_time
      and id != p_appointment_id
      and status in ('Scheduled', 'Rescheduled');

    if booked >= max_cap then
        raise exception 'Selected time slot is fully booked. Please choose another slot or date.';
    end if;

    update public.appointment
    set scheduled_date = p_new_date,
        scheduled_time = slot_time,
        status = 'Rescheduled',
        updated_at = now()
    where id = p_appointment_id;

    -- Ensure item report status is reserved only if not already terminal
    update public.item_reports
    set status = 'reserved', updated_at = now()
    where id = v_report_id
      and lower(status) not in ('collected', 'completed', 'closed', 'cancelled');

    select jsonb_build_object(
        'id', a.id,
        'report_id', a.report_id,
        'user_id', a.user_id,
        'item_name', a.item_name,
        'location', a.location,
        'scheduled_date', to_char(a.scheduled_date, 'YYYY-MM-DD'),
        'scheduled_time', a.scheduled_time,
        'status', a.status
    ) into result
    from public.appointment a
    where a.id = p_appointment_id;

    return result;
end;
$$;

-- Cancel an appointment (releases slot capacity and automatically changes item status back to "Available")
create or replace function public.cancel_appointment(
    p_token text, p_appointment_id uuid
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
declare v_report_id uuid;
declare v_appt_status text;
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into actor_is_admin from public.registered_accounts where id = actor_id;

    -- Lock the target appointment row using SELECT ... FOR UPDATE and revalidate status
    select report_id, status into v_report_id, v_appt_status
    from public.appointment
    where id = p_appointment_id and (user_id = actor_id or actor_is_admin)
    for update;

    if v_report_id is null then
        raise exception 'Appointment not found or permission denied';
    end if;

    -- Cancel Validation: only allow appointments with Scheduled or Rescheduled status to be cancelled
    if v_appt_status not in ('Scheduled', 'Rescheduled') then
        raise exception 'Only scheduled or rescheduled appointments can be cancelled.';
    end if;

    update public.appointment
    set status = 'Cancelled',
        updated_at = now()
    where id = p_appointment_id;

    -- Automatically change item status back to "Available" if no active appointments remain and item is not collected/completed/closed/cancelled
    update public.item_reports
    set status = 'Available', updated_at = now()
    where id = v_report_id
      and lower(status) not in ('collected', 'completed', 'closed', 'cancelled')
      and not exists (
          select 1 from public.appointment
          where report_id = v_report_id
            and id != p_appointment_id
            and status in ('Scheduled', 'Rescheduled')
      );

    select jsonb_build_object(
        'id', a.id,
        'report_id', a.report_id,
        'user_id', a.user_id,
        'item_name', a.item_name,
        'location', a.location,
        'scheduled_date', to_char(a.scheduled_date, 'YYYY-MM-DD'),
        'scheduled_time', a.scheduled_time,
        'status', a.status
    ) into result
    from public.appointment a
    where a.id = p_appointment_id;

    return result;
end;
$$;

-- Confirm an appointment (Admin only - moves appointment from Pending to Confirmed)
create or replace function public.confirm_appointment(
    p_token text, p_appointment_id uuid
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
declare curr_status text;
declare v_report_id uuid;
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into actor_is_admin from public.registered_accounts where id = actor_id;
    if not coalesce(actor_is_admin, false) then
        raise exception 'Permission denied. Admin access required.';
    end if;

    -- Lock the target appointment row using SELECT ... FOR UPDATE and revalidate status
    select status, report_id into curr_status, v_report_id
    from public.appointment
    where id = p_appointment_id
    for update;

    if curr_status is null then
        raise exception 'Appointment not found';
    end if;

    if curr_status not in ('Scheduled', 'Rescheduled') then
        raise exception 'Only scheduled or rescheduled appointments can be completed.';
    end if;

    update public.appointment
    set status = 'Completed',
        updated_at = now()
    where id = p_appointment_id;

    -- Automatically change item status back to "Available" if no active appointments remain and item is not collected/completed/closed/cancelled
    update public.item_reports
    set status = 'Available', updated_at = now()
    where id = v_report_id
      and lower(status) not in ('collected', 'completed', 'closed', 'cancelled')
      and not exists (
          select 1 from public.appointment
          where report_id = v_report_id
            and status in ('Scheduled', 'Rescheduled')
      );

    select jsonb_build_object(
        'id', a.id,
        'report_id', a.report_id,
        'user_id', a.user_id,
        'item_name', a.item_name,
        'location', a.location,
        'scheduled_date', to_char(a.scheduled_date, 'YYYY-MM-DD'),
        'scheduled_time', a.scheduled_time,
        'status', a.status,
        'user_name', u.full_name,
        'user_email', u.email
    ) into result
    from public.appointment a
    join public.registered_accounts u on u.id = a.user_id
    where a.id = p_appointment_id;

    return result;
end;
$$;

-- JSON helper for item report including live database status and booking user ID
create or replace function public.item_report_json(p_id uuid, p_with_photo boolean)
returns jsonb language sql security definer set search_path = ''
as $$
    select jsonb_build_object(
        'id', r.id, 'owner_id', r.owner_id,
        'owner_name', a.full_name, 'owner_email', a.email, 'kind', r.kind,
        'item_name', r.item_name, 'category', r.category,
        'location', r.location, 'happened_on', r.happened_on,
        'description', r.description,
        'has_photo', r.photo_jpeg is not null,
        'photo_base64', case when p_with_photo then encode(r.photo_jpeg, 'base64') else null end,
        'created_at', r.created_at, 'updated_at', r.updated_at,
        'status', case
            when r.kind = 'found' then
                case
                    when exists (
                        select 1 from public.appointment appt
                        where appt.report_id = r.id and appt.status in ('Scheduled', 'Rescheduled')
                    ) then 'reserved'
                    when lower(r.status) in ('completed', 'collected', 'closed', 'cancelled') then lower(r.status)
                    else 'Available'
                end
            else 'active'
        end,
        'booking_user_id', case
            when r.kind = 'found' then (
                select appt.user_id
                from public.appointment appt
                where appt.report_id = r.id
                  and appt.status in ('Scheduled', 'Rescheduled')
                order by (case when appt.status = 'Rescheduled' then 2 else 1 end) desc, appt.created_at desc
                limit 1
            )
            else null
        end
    )
    from public.item_reports r
    join public.registered_accounts a on a.id = r.owner_id
    where r.id = p_id;
$$;

-- List item reports (displays all items including reserved items)
create or replace function public.list_item_reports(p_token text, p_kind text default null)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select coalesce(jsonb_agg(public.item_report_json(r.id, false) order by r.created_at desc), '[]'::jsonb)
    into result
    from public.item_reports r
    where (p_kind is null or r.kind = p_kind);
    return result;
end;
$$;

-- ============================================================================
-- 5. PERMISSIONS AND GRANTS
-- ============================================================================
revoke all on function public.list_saved_items(text) from public, anon, authenticated;
revoke all on function public.save_item_to_watchlist(text,uuid,text) from public, anon, authenticated;
revoke all on function public.update_saved_item_note(text,uuid,text) from public, anon, authenticated;
revoke all on function public.remove_from_saved_items(text,uuid) from public, anon, authenticated;

revoke all on function public.list_appointments(text) from public, anon, authenticated;
revoke all on function public.get_slot_availability(text,date) from public, anon, authenticated;
revoke all on function public.schedule_appointment(text,uuid,text,text,date,text) from public, anon, authenticated;
revoke all on function public.reschedule_appointment(text,uuid,date,text) from public, anon, authenticated;
revoke all on function public.cancel_appointment(text,uuid) from public, anon, authenticated;
revoke all on function public.confirm_appointment(text,uuid) from public, anon, authenticated;
revoke all on function public.item_report_json(uuid,boolean) from public, anon, authenticated;
revoke all on function public.list_item_reports(text,text) from public, anon, authenticated;

grant execute on function public.list_saved_items(text) to anon;
grant execute on function public.save_item_to_watchlist(text,uuid,text) to anon;
grant execute on function public.update_saved_item_note(text,uuid,text) to anon;
grant execute on function public.remove_from_saved_items(text,uuid) to anon;
grant execute on function public.list_appointments(text) to anon;
grant execute on function public.get_slot_availability(text,date) to anon;
grant execute on function public.schedule_appointment(text,uuid,text,text,date,text) to anon;
grant execute on function public.reschedule_appointment(text,uuid,date,text) to anon;
grant execute on function public.cancel_appointment(text,uuid) to anon;
grant execute on function public.confirm_appointment(text,uuid) to anon;
grant execute on function public.item_report_json(uuid,boolean) to anon;
grant execute on function public.list_item_reports(text,text) to anon;

commit;
