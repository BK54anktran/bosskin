-- Bỏ thông báo ở Supabase (29/10/2026): thư báo cho đội (email + Discord) và thư cảm ơn cho khách nay do backend BossKin gửi
-- (TrialRequestService → NotifyService; TrialSignupService.thank), nên gỡ trigger + hàm gọi Edge Function `notify-trial-request`.
-- Cột notified_at giữ lại (không xoá dữ liệu cũ), không còn dùng. Sau khi chạy file này: xoá Edge Function `notify-trial-request`
-- (Supabase → Edge Functions) và các secret GMAIL_USER, GMAIL_APP_PASSWORD, NOTIFY_TO, CONTACT_PHONE nếu không dùng chỗ khác.
drop trigger if exists trial_requests_notify on public.trial_requests;
drop function if exists public.trial_requests_notify();
