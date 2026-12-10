-- Include matching fields for existing and new item notifications.
begin;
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
commit;
