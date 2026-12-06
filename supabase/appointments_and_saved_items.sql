-- Minimal SQL migration for automatic appointment expiration.
-- Run this script in your Supabase SQL Editor.
begin;

-- ============================================================================
-- 1. AUTOMATIC APPOINTMENT EXPIRATION FUNCTION (MINIMAL & DEADLOCK-SAFE)
-- ============================================================================
create or replace function public.expire_outdated_appointments()
returns integer language plpgsql security definer set search_path = ''
as $$
declare
    kl_today date := (now() at time zone 'Asia/Kuala_Lumpur')::date;
    kl_now time := (now() at time zone 'Asia/Kuala_Lumpur')::time;
    v_expired_count int := 0;
    r record;
    v_report_id uuid;
    dummy_status text;
begin
    for r in
        select a.id, a.report_id
        from public.appointment a
        where a.status in ('Scheduled', 'Rescheduled')
          and (
              a.scheduled_date < kl_today
              or (
                  a.scheduled_date = kl_today
                  and case a.scheduled_time
                      when '09:00 AM' then kl_now >= time '10:00:00'
                      when '11:00 AM' then kl_now >= time '12:00:00'
                      when '02:00 PM' then kl_now >= time '15:00:00'
                      when '04:00 PM' then kl_now >= time '17:00:00'
                      else false
                  end
              )
          )
    loop
        -- Consistent locking order with reschedule_appointment: lock appointment FOR UPDATE first
        select report_id into v_report_id
        from public.appointment
        where id = r.id and status in ('Scheduled', 'Rescheduled')
        for update;

        if v_report_id is null then
            continue;
        end if;

        update public.appointment
        set status = 'Expired',
            updated_at = now()
        where id = r.id;

        v_expired_count := v_expired_count + 1;

        -- Lock item_reports FOR UPDATE second (matching reschedule_appointment locking order and kind='found')
        select status into dummy_status
        from public.item_reports
        where id = v_report_id and kind = 'found'
        for update;

        update public.item_reports
        set status = 'Available',
            updated_at = now()
        where id = v_report_id
          and kind = 'found'
          and lower(status) not in ('collected', 'completed', 'closed', 'cancelled')
          and not exists (
              select 1 from public.appointment
              where report_id = v_report_id
                and status in ('Scheduled', 'Rescheduled')
          );
    end loop;

    return v_expired_count;
end;
$$;

-- Secure permissions: Revoke direct execution from public, anon, and authenticated
revoke all on function public.expire_outdated_appointments() from public, anon, authenticated;

-- ============================================================================
-- 2. LIST APPOINTMENTS (UPDATED TO TRIGGER EXPIRATION)
-- ============================================================================
create or replace function public.list_appointments(p_token text)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;

    -- Trigger automatic expiration check securely before fetching appointments
    perform public.expire_outdated_appointments();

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

commit;
