// Edge Function: gửi email khi có yêu cầu dùng thử mới (gọi bởi trigger trial_requests_notify, xem 004_trial_requests_notify.sql).
// Biến bí mật (Supabase → Edge Functions → Secrets): GMAIL_USER, GMAIL_APP_PASSWORD (mật khẩu ứng dụng 16 ký tự), NOTIFY_TO (nơi nhận báo,
// nhiều địa chỉ cách nhau bằng dấu phẩy; trống = GMAIL_USER), CONTACT_PHONE (tuỳ chọn, hiện trong email cho khách).
// verify_jwt = false: hàm chỉ nhận { id } và tự đọc dòng bằng service role; mỗi dòng chỉ gửi một lần (notified_at).
import nodemailer from "npm:nodemailer@6.9.16";
import { createClient } from "npm:@supabase/supabase-js@2";

const esc = (s: unknown) =>
  String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]!);
const row = (k: string, v: unknown) =>
  `<tr><td style="padding:4px 12px 4px 0;color:#64748b">${esc(k)}</td><td style="padding:4px 0"><b>${esc(v || "—")}</b></td></tr>`;

Deno.serve(async (req) => {
  if (req.method !== "POST") return new Response("method not allowed", { status: 405 });
  const user = Deno.env.get("GMAIL_USER"), pass = Deno.env.get("GMAIL_APP_PASSWORD");
  if (!user || !pass) return new Response("smtp not configured", { status: 500 });

  let id: number;
  try { id = Number((await req.json()).id); } catch { return new Response("bad request", { status: 400 }); }
  if (!Number.isInteger(id) || id <= 0) return new Response("bad request", { status: 400 });

  const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
  // Giành dòng: chỉ một lần gọi thành công cho mỗi yêu cầu.
  const { data: r, error } = await db.from("trial_requests")
    .update({ notified_at: new Date().toISOString() }).eq("id", id).is("notified_at", null).select().maybeSingle();
  if (error) return new Response("db error", { status: 500 });
  if (!r) return new Response("already notified or not found", { status: 200 });

  const transporter = nodemailer.createTransport({ host: "smtp.gmail.com", port: 465, secure: true, auth: { user, pass } });
  const to = (Deno.env.get("NOTIFY_TO") || user).split(",").map((s) => s.trim()).filter(Boolean);
  const phone = Deno.env.get("CONTACT_PHONE") || "";
  const from = `"BossKin" <${user}>`;
  try {
    await transporter.sendMail({
      from, to, replyTo: r.email || undefined,
      subject: `[BossKin] Yêu cầu dùng thử mới: ${r.company_name} — ${r.full_name}`,
      html: `<p>Có yêu cầu dùng thử mới trên trang giới thiệu:</p>
<table style="font-family:sans-serif;font-size:14px">${row("Họ tên", r.full_name)}${row("Công ty", r.company_name)}${row("Điện thoại", r.phone)}${row("Email", r.email)}${row("Quy mô", r.company_size)}${row("Nhu cầu", r.need)}${row("Thời gian", r.created_at)}</table>
<p><a href="https://app.bosskin.io.vn/admin">Mở trang quản trị để xử lý</a></p>`,
    });
    if (r.email) {
      await transporter.sendMail({
        from, to: r.email, replyTo: to[0],
        subject: "BossKin đã nhận được yêu cầu dùng thử của bạn",
        html: `<div style="font-family:sans-serif;font-size:14px;line-height:1.6">
<p>Chào ${esc(r.full_name)},</p>
<p>Cảm ơn bạn đã quan tâm đến BossKin. Chúng tôi đã nhận được yêu cầu dùng thử của <b>${esc(r.company_name)}</b> và sẽ liên hệ với bạn sớm qua số điện thoại <b>${esc(r.phone)}</b>.</p>
${phone ? `<p>Cần hỗ trợ ngay, bạn có thể gọi / nhắn Zalo: <b>${esc(phone)}</b>.</p>` : ""}
<p>Trân trọng,<br>Đội ngũ BossKin<br><a href="https://bosskin.io.vn">bosskin.io.vn</a></p>
<p style="color:#94a3b8;font-size:12px">Bạn nhận email này vì địa chỉ này được nhập vào form dùng thử trên bosskin.io.vn. Nếu không phải bạn, hãy bỏ qua email này.</p></div>`,
      });
    }
  } catch (e) {
    console.error("send mail failed", e);
    await db.from("trial_requests").update({ notified_at: null }).eq("id", id); // cho phép gọi lại
    return new Response("send failed", { status: 502 });
  }
  return new Response("ok");
});
