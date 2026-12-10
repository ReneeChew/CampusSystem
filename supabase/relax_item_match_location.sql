-- Match when the item name, category, or location is equal after removing
-- case differences, spaces, hyphens, and other separators.
-- Re-run this script to add notifications for reports that already exist.
begin;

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

insert into public.item_match_notifications(owner_id, lost_report_id, found_report_id)
select l.owner_id, l.id, f.id
from public.item_reports l
join public.item_reports f on l.kind = 'lost' and f.kind = 'found'
where l.owner_id <> f.owner_id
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

commit;
