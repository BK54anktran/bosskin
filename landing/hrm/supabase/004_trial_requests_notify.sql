-- Gửi email khi có yêu cầu dùng thử mới: trigger sau INSERT gọi Edge Function `notify-trial-request` (pg_net, bất đồng bộ).
-- Function tự "giành" dòng bằng cách đặt notified_at (một dòng chỉ gửi một lần) rồi gửi 2 email qua SMTP Gmail:
-- một cho chủ dự án, một xác nhận cho khách (nếu khách có để email). Lỗi gửi không bao giờ làm hỏng việc gửi form.
create extension if not exists pg_net with schema extensions;

alter table public.trial_requests add column notified_at timestamptz;

create or replace function public.trial_requests_notify()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
  perform net.http_post(
    url := 'https://apcppqwwnoyliwlhqtyx.supabase.co/functions/v1/notify-trial-request',
    body := jsonb_build_object('id', new.id),
    headers := '{"Content-Type":"application/json"}'::jsonb,
    timeout_milliseconds := 5000);
  return new;
exception when others then
  return new; -- không chặn việc ghi yêu cầu
end $$;
revoke all on function public.trial_requests_notify() from public, anon, authenticated;

create trigger trial_requests_notify after insert on public.trial_requests
  for each row execute function public.trial_requests_notify();
