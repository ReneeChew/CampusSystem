-- Match when the item name, category, or location is equal, ignoring case.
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
          lower(trim(l.item_name)) = lower(trim(f.item_name))
          or lower(trim(l.category)) = lower(trim(f.category))
          or lower(trim(l.location)) = lower(trim(f.location))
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
      lower(trim(l.item_name)) = lower(trim(f.item_name))
      or lower(trim(l.category)) = lower(trim(f.category))
      or lower(trim(l.location)) = lower(trim(f.location))
  )
on conflict (lost_report_id, found_report_id) do nothing;

commit;
