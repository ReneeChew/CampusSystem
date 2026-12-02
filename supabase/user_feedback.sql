-- User Feedback and Admin Reply tables and RPCs for Campus System.
-- Run this script in your Supabase SQL Editor.
begin;

-- ============================================================================
-- 1. USER_FEEDBACK TABLE
-- ============================================================================
create table if not exists public.user_feedback (
    id uuid not null default gen_random_uuid(),
    user_id uuid not null,
    rating integer not null check (rating >= 1 and rating <= 5),
    comment text not null check (length(trim(both from comment)) > 0),
    admin_reply text null,
    replied_at timestamp with time zone null,
    created_at timestamp with time zone not null default now(),
    updated_at timestamp with time zone not null default now(),
    constraint user_feedback_pkey primary key (id),
    constraint user_feedback_user_id_fkey foreign key (user_id) references public.registered_accounts(id) on delete cascade
);

create index if not exists user_feedback_user_idx
on public.user_feedback(user_id, created_at desc);

alter table public.user_feedback enable row level security;
revoke all on public.user_feedback from anon, authenticated;

-- ============================================================================
-- 2. FEEDBACK_NOTIFICATIONS TABLE
-- ============================================================================
create table if not exists public.feedback_notifications (
    id uuid not null default gen_random_uuid(),
    user_id uuid not null,
    feedback_id uuid not null,
    title text not null,
    message text not null,
    is_read boolean not null default false,
    created_at timestamp with time zone not null default now(),
    constraint feedback_notifications_pkey primary key (id),
    constraint feedback_notifications_user_id_fkey foreign key (user_id) references public.registered_accounts(id) on delete cascade,
    constraint feedback_notifications_feedback_id_fkey foreign key (feedback_id) references public.user_feedback(id) on delete cascade
);

create index if not exists feedback_notifications_user_idx
on public.feedback_notifications(user_id, is_read, created_at desc);

alter table public.feedback_notifications enable row level security;
revoke all on public.feedback_notifications from anon, authenticated;

-- ============================================================================
-- 3. RPC FUNCTIONS
-- ============================================================================

-- List user feedbacks (Admin sees all feedbacks, regular users see their own)
create or replace function public.list_user_feedbacks(p_token text)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into actor_is_admin from public.registered_accounts where id = actor_id;

    select coalesce(jsonb_agg(jsonb_build_object(
        'id', f.id,
        'user_id', f.user_id,
        'user_name', u.full_name,
        'user_email', u.email,
        'rating', f.rating,
        'comment', f.comment,
        'admin_reply', f.admin_reply,
        'replied_at', case when f.replied_at is not null then to_char(f.replied_at at time zone 'Asia/Kuala_Lumpur', 'YYYY-MM-DD HH24:MI') else null end,
        'created_at', to_char(f.created_at at time zone 'Asia/Kuala_Lumpur', 'YYYY-MM-DD HH24:MI')
    ) order by f.created_at desc), '[]'::jsonb)
    into result
    from public.user_feedback f
    join public.registered_accounts u on u.id = f.user_id
    where (actor_is_admin or f.user_id = actor_id);

    return result;
end;
$$;

-- Submit new user feedback
create or replace function public.submit_user_feedback(
    p_token text, p_rating integer, p_comment text
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare v_comment text := trim(p_comment);
declare feedback_id uuid;
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    if p_rating is null or p_rating < 1 or p_rating > 5 then
        raise exception 'Rating must be between 1 and 5';
    end if;
    if v_comment is null or length(v_comment) = 0 then
        raise exception 'Comment cannot be empty';
    end if;

    insert into public.user_feedback (user_id, rating, comment)
    values (actor_id, p_rating, v_comment)
    returning id into feedback_id;

    select jsonb_build_object(
        'id', f.id,
        'user_id', f.user_id,
        'user_name', u.full_name,
        'user_email', u.email,
        'rating', f.rating,
        'comment', f.comment,
        'admin_reply', f.admin_reply,
        'replied_at', case when f.replied_at is not null then to_char(f.replied_at at time zone 'Asia/Kuala_Lumpur', 'YYYY-MM-DD HH24:MI') else null end,
        'created_at', to_char(f.created_at at time zone 'Asia/Kuala_Lumpur', 'YYYY-MM-DD HH24:MI')
    ) into result
    from public.user_feedback f
    join public.registered_accounts u on u.id = f.user_id
    where f.id = feedback_id;

    return result;
end;
$$;

-- Update existing user feedback
create or replace function public.update_user_feedback(
    p_token text, p_feedback_id uuid, p_rating integer, p_comment text
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare v_comment text := trim(p_comment);
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    if p_rating is null or p_rating < 1 or p_rating > 5 then
        raise exception 'Rating must be between 1 and 5';
    end if;
    if v_comment is null or length(v_comment) = 0 then
        raise exception 'Comment cannot be empty';
    end if;

    update public.user_feedback
    set rating = p_rating,
        comment = v_comment,
        updated_at = now()
    where id = p_feedback_id and user_id = actor_id;

    if not found then
        raise exception 'Feedback entry not found or permission denied';
    end if;

    select jsonb_build_object(
        'id', f.id,
        'user_id', f.user_id,
        'user_name', u.full_name,
        'user_email', u.email,
        'rating', f.rating,
        'comment', f.comment,
        'admin_reply', f.admin_reply,
        'replied_at', case when f.replied_at is not null then to_char(f.replied_at at time zone 'Asia/Kuala_Lumpur', 'YYYY-MM-DD HH24:MI') else null end,
        'created_at', to_char(f.created_at at time zone 'Asia/Kuala_Lumpur', 'YYYY-MM-DD HH24:MI')
    ) into result
    from public.user_feedback f
    join public.registered_accounts u on u.id = f.user_id
    where f.id = p_feedback_id;

    return result;
end;
$$;

-- Delete user feedback
create or replace function public.delete_user_feedback(
    p_token text, p_feedback_id uuid
) returns void language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into actor_is_admin from public.registered_accounts where id = actor_id;

    delete from public.user_feedback
    where id = p_feedback_id and (user_id = actor_id or actor_is_admin);

    if not found then
        raise exception 'Feedback entry not found or permission denied';
    end if;
end;
$$;

-- Reply to user feedback (Admin only)
create or replace function public.reply_to_user_feedback(
    p_token text, p_feedback_id uuid, p_reply text
) returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare actor_is_admin boolean;
declare v_user_id uuid;
declare v_reply text := trim(p_reply);
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;
    select is_admin into actor_is_admin from public.registered_accounts where id = actor_id;

    if not coalesce(actor_is_admin, false) then
        raise exception 'Permission denied. Admin access required.';
    end if;

    if v_reply is null or length(v_reply) = 0 then
        raise exception 'Reply cannot be empty';
    end if;

    update public.user_feedback
    set admin_reply = v_reply,
        replied_at = now(),
        updated_at = now()
    where id = p_feedback_id
    returning user_id into v_user_id;

    if v_user_id is null then
        raise exception 'Feedback entry not found';
    end if;

    -- Add notification for the user
    insert into public.feedback_notifications (user_id, feedback_id, title, message)
    values (v_user_id, p_feedback_id, 'Admin Replied to Your Feedback', 'Admin reply: ' || v_reply);

    select jsonb_build_object(
        'id', f.id,
        'user_id', f.user_id,
        'user_name', u.full_name,
        'user_email', u.email,
        'rating', f.rating,
        'comment', f.comment,
        'admin_reply', f.admin_reply,
        'replied_at', case when f.replied_at is not null then to_char(f.replied_at at time zone 'Asia/Kuala_Lumpur', 'YYYY-MM-DD HH24:MI') else null end,
        'created_at', to_char(f.created_at at time zone 'Asia/Kuala_Lumpur', 'YYYY-MM-DD HH24:MI')
    ) into result
    from public.user_feedback f
    join public.registered_accounts u on u.id = f.user_id
    where f.id = p_feedback_id;

    return result;
end;
$$;

-- List feedback notifications for current user
create or replace function public.list_feedback_notifications(p_token text)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
declare result jsonb;
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;

    select coalesce(jsonb_agg(jsonb_build_object(
        'id', n.id,
        'user_id', n.user_id,
        'feedback_id', n.feedback_id,
        'title', n.title,
        'message', n.message,
        'is_read', n.is_read,
        'created_at', to_char(n.created_at at time zone 'Asia/Kuala_Lumpur', 'YYYY-MM-DD HH24:MI')
    ) order by n.created_at desc), '[]'::jsonb)
    into result
    from public.feedback_notifications n
    where n.user_id = actor_id;

    return result;
end;
$$;

-- Mark feedback notification as read
create or replace function public.mark_feedback_notification_read(
    p_token text, p_id uuid
) returns void language plpgsql security definer set search_path = ''
as $$
declare actor_id uuid := public.registered_account_id(p_token);
begin
    if actor_id is null then raise exception 'Session expired. Please sign in again'; end if;

    update public.feedback_notifications
    set is_read = true
    where id = p_id and user_id = actor_id;
end;
$$;

-- ============================================================================
-- 4. PERMISSIONS AND GRANTS
-- ============================================================================
revoke all on function public.list_user_feedbacks(text) from public, anon, authenticated;
revoke all on function public.submit_user_feedback(text,integer,text) from public, anon, authenticated;
revoke all on function public.update_user_feedback(text,uuid,integer,text) from public, anon, authenticated;
revoke all on function public.delete_user_feedback(text,uuid) from public, anon, authenticated;
revoke all on function public.reply_to_user_feedback(text,uuid,text) from public, anon, authenticated;
revoke all on function public.list_feedback_notifications(text) from public, anon, authenticated;
revoke all on function public.mark_feedback_notification_read(text,uuid) from public, anon, authenticated;

grant execute on function public.list_user_feedbacks(text) to anon;
grant execute on function public.submit_user_feedback(text,integer,text) to anon;
grant execute on function public.update_user_feedback(text,uuid,integer,text) to anon;
grant execute on function public.delete_user_feedback(text,uuid) to anon;
grant execute on function public.reply_to_user_feedback(text,uuid,text) to anon;
grant execute on function public.list_feedback_notifications(text) to anon;
grant execute on function public.mark_feedback_notification_read(text,uuid) to anon;

commit;
