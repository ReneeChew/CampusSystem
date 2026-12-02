-- Collection Records table and RPCs for Campus System.
-- Run this script in your Supabase SQL Editor.
begin;

-- ============================================================================
-- 1. COLLECTION_RECORD TABLE
-- ============================================================================
create table if not exists public.collection_record (
    id uuid not null default gen_random_uuid(),
    report_id uuid not null,
    admin_id uuid not null,
    item_name text not null check (length(trim(both from item_name)) > 0),
    category text not null default ''::text,
    location text not null default ''::text,
    collector_name text not null check (length(trim(both from collector_name)) > 0),
    collector_email text not null check (length(trim(both from collector_email)) > 0),
    collector_phone text not null default ''::text,
    notes text not null default ''::text,
    collected_at timestamp with time zone not null default now(),
    created_at timestamp with time zone not null default now(),
    constraint collection_record_pkey primary key (id),
    constraint collection_record_report_id_fkey foreign key (report_id) references public.item_reports(id) on delete cascade,
    constraint collection_record_admin_id_fkey foreign key (admin_id) references public.registered_accounts(id) on delete cascade
);

create index if not exists collection_record_admin_idx
on public.collection_record(admin_id, collected_at desc);

create index if not exists collection_record_report_idx
on public.collection_record(report_id);

alter table public.collection_record enable row level security;
revoke all on public.collection_record from anon, authenticated;

-- ============================================================================
-- 2. RPC FUNCTIONS
-- ============================================================================

-- Create a new collection record for a found item (Admin only)
create or replace function public.create_collection_record(
    p_token text,
    p_report_id uuid,
    p_collector_name text,
    p_collector_email text,
    p_collector_phone text default '',
    p_notes text default ''
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
declare v_item_name text;
declare v_category text;
declare v_location text;
declare v_kind text;
declare v_status text;
declare record_id uuid;
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into actor_is_admin from public.registered_accounts where id = actor_id;

    if not coalesce(actor_is_admin, false) then
        raise exception 'Permission denied. Admin access required to record collections.';
    end if;

    select item_name, category, location, kind, status
    into v_item_name, v_category, v_location, v_kind, v_status
    from public.item_reports
    where id = p_report_id;

    if v_item_name is null then
        raise exception 'Selected item report was not found.';
    end if;

    -- Enforce that item must be from Found items list
    if lower(v_kind) != 'found' then
        raise exception 'Only items from the Found Items list can be collected.';
    end if;

    if lower(v_status) in ('collected', 'completed', 'closed') then
        raise exception 'This item has already been collected or completed.';
    end if;

    if nullif(trim(p_collector_name), '') is null or nullif(trim(p_collector_email), '') is null then
        raise exception 'Collector name and collector email are required.';
    end if;

    insert into public.collection_record (
        report_id, admin_id, item_name, category, location,
        collector_name, collector_email, collector_phone, notes
    ) values (
        p_report_id, actor_id, v_item_name, v_category, v_location,
        trim(p_collector_name), trim(p_collector_email), trim(coalesce(p_collector_phone, '')),
        trim(coalesce(p_notes, ''))
    ) returning id into record_id;

    -- Update item report status to Collected
    update public.item_reports
    set status = 'Collected', updated_at = now()
    where id = p_report_id;

    -- Update any active appointments for this item to Completed
    update public.appointment
    set status = 'Completed', updated_at = now()
    where report_id = p_report_id and status in ('Scheduled', 'Rescheduled');

    select jsonb_build_object(
        'id', c.id,
        'report_id', c.report_id,
        'item_name', coalesce(r.item_name, c.item_name),
        'category', coalesce(r.category, c.category),
        'location', coalesce(r.location, c.location),
        'collector_name', c.collector_name,
        'collector_email', c.collector_email,
        'collector_phone', c.collector_phone,
        'notes', c.notes,
        'admin_name', a.full_name,
        'collected_at', to_char(c.collected_at at time zone 'Asia/Kuala_Lumpur', 'YYYY-MM-DD HH24:MI')
    ) into result
    from public.collection_record c
    left join public.item_reports r on r.id = c.report_id
    join public.registered_accounts a on a.id = c.admin_id
    where c.id = record_id;

    return result;
end;
$$;

-- Update collection record details (Admin only)
create or replace function public.update_collection_record(
    p_token text,
    p_record_id uuid,
    p_collector_name text,
    p_collector_email text,
    p_collector_phone text default '',
    p_notes text default ''
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into actor_is_admin from public.registered_accounts where id = actor_id;

    if not coalesce(actor_is_admin, false) then
        raise exception 'Permission denied. Admin access required.';
    end if;

    if nullif(trim(p_collector_name), '') is null or nullif(trim(p_collector_email), '') is null then
        raise exception 'Collector name and collector email are required.';
    end if;

    update public.collection_record
    set collector_name = trim(p_collector_name),
        collector_email = trim(p_collector_email),
        collector_phone = trim(coalesce(p_collector_phone, '')),
        notes = trim(coalesce(p_notes, ''))
    where id = p_record_id;

    if not found then
        raise exception 'Collection record not found or permission denied.';
    end if;

    select jsonb_build_object(
        'id', c.id,
        'report_id', c.report_id,
        'item_name', coalesce(r.item_name, c.item_name),
        'category', coalesce(r.category, c.category),
        'location', coalesce(r.location, c.location),
        'collector_name', c.collector_name,
        'collector_email', c.collector_email,
        'collector_phone', c.collector_phone,
        'notes', c.notes,
        'admin_name', a.full_name,
        'collected_at', to_char(c.collected_at at time zone 'Asia/Kuala_Lumpur', 'YYYY-MM-DD HH24:MI')
    ) into result
    from public.collection_record c
    left join public.item_reports r on r.id = c.report_id
    join public.registered_accounts a on a.id = c.admin_id
    where c.id = p_record_id;

    return result;
end;
$$;

-- Delete collection record and revert item status back to Available (Admin only)
create or replace function public.delete_collection_record(
    p_token text,
    p_record_id uuid
) returns void language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
declare v_report_id uuid;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into actor_is_admin from public.registered_accounts where id = actor_id;

    if not coalesce(actor_is_admin, false) then
        raise exception 'Permission denied. Admin access required.';
    end if;

    delete from public.collection_record
    where id = p_record_id
    returning report_id into v_report_id;

    if v_report_id is not null then
        -- Revert item report status back to Available
        update public.item_reports
        set status = 'Available', updated_at = now()
        where id = v_report_id;
    end if;
end;
$$;

-- List collection history records (Admin only, joins latest item report name)
create or replace function public.list_collection_records(p_token text)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into actor_is_admin from public.registered_accounts where id = actor_id;

    if not coalesce(actor_is_admin, false) then
        raise exception 'Permission denied. Admin access required.';
    end if;

    select coalesce(jsonb_agg(jsonb_build_object(
        'id', c.id,
        'report_id', c.report_id,
        'item_name', coalesce(r.item_name, c.item_name),
        'category', coalesce(r.category, c.category),
        'location', coalesce(r.location, c.location),
        'collector_name', c.collector_name,
        'collector_email', c.collector_email,
        'collector_phone', c.collector_phone,
        'notes', c.notes,
        'admin_name', a.full_name,
        'collected_at', to_char(c.collected_at at time zone 'Asia/Kuala_Lumpur', 'YYYY-MM-DD HH24:MI')
    ) order by c.collected_at desc), '[]'::jsonb)
    into result
    from public.collection_record c
    left join public.item_reports r on r.id = c.report_id
    join public.registered_accounts a on a.id = c.admin_id;

    return result;
end;
$$;

-- ============================================================================
-- 3. PERMISSIONS AND GRANTS
-- ============================================================================
revoke all on function public.create_collection_record(text,uuid,text,text,text,text) from public, anon, authenticated;
revoke all on function public.update_collection_record(text,uuid,text,text,text,text) from public, anon, authenticated;
revoke all on function public.delete_collection_record(text,uuid) from public, anon, authenticated;
revoke all on function public.list_collection_records(text) from public, anon, authenticated;

grant execute on function public.create_collection_record(text,uuid,text,text,text,text) to anon;
grant execute on function public.update_collection_record(text,uuid,text,text,text,text) to anon;
grant execute on function public.delete_collection_record(text,uuid) to anon;
grant execute on function public.list_collection_records(text) to anon;

commit;
