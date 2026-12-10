-- Item reports and matching for database-only app accounts.
-- Run once in the same project as registered_accounts.sql.
begin;

create table if not exists public.item_reports (
    id uuid primary key default gen_random_uuid(),
    owner_id uuid not null references public.registered_accounts(id) on delete cascade,
    kind text not null check (kind in ('lost', 'found')),
    item_name text not null check (length(trim(item_name)) > 0),
    category text not null check (length(trim(category)) > 0),
    location text not null check (length(trim(location)) > 0),
    happened_on date not null,
    description text not null default '',
    photo_jpeg bytea,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists item_reports_kind_date_idx
on public.item_reports(kind, happened_on desc);
create index if not exists item_reports_owner_idx
on public.item_reports(owner_id);

create table if not exists public.item_match_notifications (
    id uuid primary key default gen_random_uuid(),
    owner_id uuid not null references public.registered_accounts(id) on delete cascade,
    lost_report_id uuid not null references public.item_reports(id) on delete cascade,
    found_report_id uuid not null references public.item_reports(id) on delete cascade,
    is_read boolean not null default false,
    created_at timestamptz not null default now(),
    unique (lost_report_id, found_report_id)
);

create index if not exists item_match_notifications_owner_idx
on public.item_match_notifications(owner_id, is_read, created_at desc);

alter table public.item_reports enable row level security;
alter table public.item_match_notifications enable row level security;
revoke all on public.item_reports from anon, authenticated;
revoke all on public.item_match_notifications from anon, authenticated;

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
                    when lower(coalesce(r.status, '')) in ('completed', 'collected', 'closed', 'cancelled') then lower(coalesce(r.status, ''))
                    when exists (
                        select 1 from public.appointment appt
                        where appt.report_id = r.id and appt.status in ('Scheduled', 'Rescheduled')
                    ) then 'reserved'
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
                order by appt.created_at desc
                limit 1
            )
            else null
        end
    )
    from public.item_reports r
    join public.registered_accounts a on a.id = r.owner_id
    where r.id = p_id;
$$;

create or replace function public.refresh_item_matches(p_report_id uuid)
returns void language plpgsql security definer set search_path = ''
as $$
begin
    delete from public.item_match_notifications
    where lost_report_id = p_report_id or found_report_id = p_report_id;

    insert into public.item_match_notifications(owner_id, lost_report_id, found_report_id)
    select l.owner_id, l.id, f.id
    from public.item_reports l
    join public.item_reports f on l.kind = 'lost' and f.kind = 'found'
    where (l.id = p_report_id or f.id = p_report_id)
      and l.owner_id <> f.owner_id
      and (
          (regexp_replace(lower(l.item_name), '[^[:alnum:]]+', '', 'g') <> ''
           and regexp_replace(lower(l.item_name), '[^[:alnum:]]+', '', 'g') =
               regexp_replace(lower(f.item_name), '[^[:alnum:]]+', '', 'g'))
          or (regexp_replace(lower(l.category), '[^[:alnum:]]+', '', 'g') <> ''
              and regexp_replace(lower(l.category), '[^[:alnum:]]+', '', 'g') =
                  regexp_replace(lower(f.category), '[^[:alnum:]]+', '', 'g'))
          or (regexp_replace(lower(l.location), '[^[:alnum:]]+', '', 'g') <> ''
              and regexp_replace(lower(l.location), '[^[:alnum:]]+', '', 'g') =
                  regexp_replace(lower(f.location), '[^[:alnum:]]+', '', 'g'))
      )
    on conflict (lost_report_id, found_report_id) do nothing;
end;
$$;

create or replace function public.save_item_report(
    p_token text, p_kind text, p_item_name text, p_category text,
    p_location text, p_happened_on date, p_description text,
    p_photo_base64 text default null, p_id uuid default null
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
declare report_id uuid;
declare photo bytea;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into actor_is_admin from public.registered_accounts where id = actor_id;
    if p_kind not in ('lost', 'found') or p_kind is null then
        raise exception 'Choose Lost or Found';
    end if;
    if nullif(trim(p_item_name), '') is null or nullif(trim(p_category), '') is null
       or nullif(trim(p_location), '') is null then
        raise exception 'Complete all required item fields';
    end if;
    if p_happened_on is null or p_happened_on > current_date then
        raise exception 'Enter a valid date that is not in the future';
    end if;
    if p_photo_base64 is not null then
        photo := decode(p_photo_base64, 'base64');
        if octet_length(photo) > 5242880 then
            raise exception 'Photo must be 5 MB or smaller';
        end if;
    end if;

    if p_id is null then
        if (actor_is_admin and p_kind <> 'found') or
           (not actor_is_admin and p_kind <> 'lost') then
            raise exception 'Users report lost items; admins add found items';
        end if;
        insert into public.item_reports
            (owner_id, kind, item_name, category, location, happened_on,
             description, photo_jpeg)
        values (actor_id, p_kind, trim(p_item_name), trim(p_category),
                trim(p_location), p_happened_on, coalesce(trim(p_description), ''), photo)
        returning id into report_id;
    else
        update public.item_reports
        set kind = p_kind, item_name = trim(p_item_name), category = trim(p_category),
            location = trim(p_location), happened_on = p_happened_on,
            description = coalesce(trim(p_description), ''),
            photo_jpeg = case when p_photo_base64 is null then photo_jpeg else photo end,
            updated_at = now()
        where id = p_id and kind = p_kind
          and (owner_id = actor_id or actor_is_admin)
        returning id into report_id;
        if report_id is null then raise exception 'Report not found or permission denied'; end if;
    end if;

    perform public.refresh_item_matches(report_id);
    return public.item_report_json(report_id, false);
end;
$$;

create or replace function public.list_item_reports(p_token text, p_kind text default null)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select coalesce(jsonb_agg(public.item_report_json(id, false) order by created_at desc), '[]'::jsonb)
    into result from public.item_reports
    where p_kind is null or kind = p_kind;
    return result;
end;
$$;

create or replace function public.get_item_report(p_token text, p_id uuid)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare result jsonb;
begin
    if public.registered_account_id(p_token) is null then
        raise exception 'Session expired. Please sign in again';
    end if;
    result := public.item_report_json(p_id, true);
    if result is null then raise exception 'Report not found'; end if;
    return result;
end;
$$;

create or replace function public.delete_item_report(p_token text, p_id uuid)
returns void language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into actor_is_admin from public.registered_accounts where id = actor_id;
    delete from public.item_reports
    where id = p_id and (owner_id = actor_id or actor_is_admin);
    if not found then raise exception 'Report not found or permission denied'; end if;
end;
$$;

create or replace function public.list_item_notifications(p_token text)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select coalesce(jsonb_agg(jsonb_build_object(
        'id', n.id, 'lost_report_id', n.lost_report_id,
        'found_report_id', n.found_report_id,
        'lost_item_name', l.item_name, 'found_item_name', f.item_name,
        'matched_fields', to_jsonb(array_remove(array[
            case when regexp_replace(lower(l.item_name), '[^[:alnum:]]+', '', 'g') <> ''
                and regexp_replace(lower(l.item_name), '[^[:alnum:]]+', '', 'g') =
                    regexp_replace(lower(f.item_name), '[^[:alnum:]]+', '', 'g')
                then 'Item name' end,
            case when regexp_replace(lower(l.category), '[^[:alnum:]]+', '', 'g') <> ''
                and regexp_replace(lower(l.category), '[^[:alnum:]]+', '', 'g') =
                    regexp_replace(lower(f.category), '[^[:alnum:]]+', '', 'g')
                then 'Category' end,
            case when regexp_replace(lower(l.location), '[^[:alnum:]]+', '', 'g') <> ''
                and regexp_replace(lower(l.location), '[^[:alnum:]]+', '', 'g') =
                    regexp_replace(lower(f.location), '[^[:alnum:]]+', '', 'g')
                then 'Location' end
        ]::text[], null)),
        'is_read', n.is_read, 'created_at', n.created_at
    ) order by n.created_at desc), '[]'::jsonb)
    into result
    from public.item_match_notifications n
    join public.item_reports l on l.id = n.lost_report_id
    join public.item_reports f on f.id = n.found_report_id
    where n.owner_id = actor_id;
    return result;
end;
$$;

create or replace function public.mark_item_notification_read(p_token text, p_id uuid)
returns void language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    update public.item_match_notifications set is_read = true
    where id = p_id and owner_id = actor_id;
end;
$$;

revoke all on function public.item_report_json(uuid,boolean) from public, anon, authenticated;
revoke all on function public.refresh_item_matches(uuid) from public, anon, authenticated;
revoke all on function public.save_item_report(text,text,text,text,text,date,text,text,uuid) from public, anon, authenticated;
revoke all on function public.list_item_reports(text,text) from public, anon, authenticated;
revoke all on function public.get_item_report(text,uuid) from public, anon, authenticated;
revoke all on function public.delete_item_report(text,uuid) from public, anon, authenticated;
revoke all on function public.list_item_notifications(text) from public, anon, authenticated;
revoke all on function public.mark_item_notification_read(text,uuid) from public, anon, authenticated;

grant execute on function public.save_item_report(text,text,text,text,text,date,text,text,uuid) to anon;
grant execute on function public.list_item_reports(text,text) to anon;
grant execute on function public.get_item_report(text,uuid) to anon;
grant execute on function public.delete_item_report(text,uuid) to anon;
grant execute on function public.list_item_notifications(text) to anon;
grant execute on function public.mark_item_notification_read(text,uuid) to anon;

commit;
