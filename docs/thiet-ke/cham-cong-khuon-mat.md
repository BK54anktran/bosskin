# Chấm công bằng khuôn mặt (web) — thiết kế mức 2, cách A

Trạng thái: **backend + giao diện web đã làm (19/11/2026), ảnh minh hoạ đã duyệt; còn chờ duyệt ảnh app thật, chính sách bảo vệ dữ liệu, thử camera thật**. Nhánh làm việc `feature/cham-cong-khuon-mat` (tách từ `dev`, chủ dự án đặt 19/11/2026; không đẩy thẳng `dev`). Chỉ làm bản web (quy tắc 9).

## Quyết định (chủ dự án chốt)
- Mức 2 = so khớp khuôn mặt. **Cách A:** trình duyệt tính vector đặc trưng (embedding), máy chủ chỉ lưu và so khớp. Máy chủ không chạy mô hình nhận diện.
- Không làm liveness (mức 3) ở đợt này. Ghi rõ giới hạn: ảnh / video phát lại chưa chặn được.

## Vì sao nhẹ cho máy chủ
So hai vector 128 số = vài phép nhân. Mỗi người ~1 KB mẫu (128 số thực). Không thêm dịch vụ, không thêm RAM.

## Giới hạn của cách A (phải nêu cho khách)
Trình duyệt tự báo embedding nên người có kỹ thuật gửi được embedding giả. Giảm rủi ro:
1. Gắn thiết bị (tính năng sẵn có) — mẫu khuôn mặt chỉ có giá trị khi chấm trên thiết bị đã đăng ký, nếu công ty bật.
2. Kiểm tra vị trí GPS sẵn có.
3. Gửi kèm ảnh chụp (mức 1) để quản lý đối chiếu bằng mắt khi cần. Máy chủ KHÔNG tự nhận diện lại ảnh.
4. Lượt không khớp bị gắn cờ, không âm thầm bỏ qua.

## Dữ liệu
Migration `V89__face_punch.sql` (số kế tiếp sau V88; kiểm lại trước khi commit):
- `companies.face_punch_enabled` tinyint(1) NOT NULL DEFAULT 0 (mặc định TẮT).
- `companies.face_match_threshold` decimal(4,3) NOT NULL DEFAULT 0.500 (khoảng cách Euclid tối đa coi là khớp, 0.3–0.8).
- `companies.face_required` tinyint(1) NOT NULL DEFAULT 0 (V90): bắt buộc có mẫu mới tự chấm công được; chưa đăng ký → 403 `error.face.required`, app dẫn sang đăng ký. Mặc định không bắt buộc (bật ngày đầu khi chưa ai đăng ký thì không ai chấm được — nên cho đăng ký trước).
- `companies.face_on_mismatch` varchar(10) NOT NULL DEFAULT 'FLAG' (`FLAG` = cho chấm, gắn cờ chờ duyệt; `BLOCK` = chặn).
- Bảng `employee_face_templates`: `id`, `company_id`, `employee_id` (unique theo công ty), `template` (embedding mã hoá `SecretBox`), `model_version`, `consent_at`, `consent_version`, `created_by`, `created_at`. Xoá cứng khi nhân viên / quản lý xoá mẫu, khi nghỉ việc, khi công ty bị xoá (`company_id` nên `CompanyPurgeService` tự xoá).
- `attendances.face_result` varchar(10) NULL (`MATCH` | `MISMATCH` | `NO_TEMPLATE` | NULL = không áp dụng), `face_distance` decimal(5,3) NULL — cho cả lượt vào và ra: dùng hai cột `check_in_face_result` / `check_out_face_result` + hai cột khoảng cách.

## Mã hoá & khoá
- Cột `template` mã hoá bằng `SecretBox` (AES-256-GCM), nhãn mục đích `face`. `SecretBox` mặc định lấy khoá từ `JWT_SECRET` nên đổi `JWT_SECRET` là mất mẫu: **mẫu khuôn mặt dùng khoá riêng `FACE_SECRET`** (biến môi trường, ≥ 32 ký tự, không trùng `JWT_SECRET`). Thiếu `FACE_SECRET` thì tính năng không bật được (`error.face.not_configured`).
- Xoay khoá: cột `key_id` ở bảng mẫu; khoá mới có `key_id` mới, giữ khoá cũ (`FACE_SECRET_OLD`) để đọc rồi mã hoá lại dần lúc người dùng chấm công thành công. Không bắt đăng ký lại.
- Sao lưu `FACE_SECRET` tách khỏi sao lưu DB. Mất khoá = mọi người đăng ký lại.
- So khớp cần giải mã tạm trong bộ nhớ; vector không bao giờ trả ra API, không ghi log / nhật ký, không vào Excel / gói AI.
- Ghi mục dữ liệu sinh trắc vào `docs/he-thong/bao-mat.md` và `docs/runbook.md` (biến `FACE_SECRET`, cách xoay khoá).

## Quyền
- `FACE_SELF` (tự đăng ký + xoá mẫu của mình; vai trò mặc định "Nhân viên"; miễn "phải có Xem").
- `FACE_MANAGE` (xoá mẫu của người khác, đặt lại; xem kết quả khớp trong bảng công theo phạm vi `ATTENDANCE_VIEW`). Công tắc công ty + ngưỡng cần `COMPANY_SETTING_MANAGE`.
- Tính năng công ty `FACE_PUNCH` (nhóm Chấm công, cần `ATT_SELF`); thêm vào `routes()` của `HrmFeatureModule`; tắt → 403 `error.company.feature_disabled`.

## API
- `GET /api/v1/face/me` — trạng thái mẫu của mình (đã đăng ký chưa, ngày, phiên bản mô hình). Không trả vector.
- `PUT /api/v1/face/me` {embedding[128], modelVersion, consent:true} — đăng ký / thay mẫu. Bắt buộc `consent` (thiếu → 400 `error.face.consent_required`). Kiểm độ dài 128, giá trị hữu hạn, chuẩn hoá.
- `DELETE /api/v1/face/me`, `DELETE /api/v1/face/{employeeId}` (FACE_MANAGE).
- Chấm công: `/attendances/self/check-in|out` nhận thêm `faceEmbedding[128]` + `faceModelVersion`. Máy chủ so khoảng cách với mẫu:
  - Công tắc tắt → bỏ qua trường này.
  - Chưa có mẫu → `NO_TEMPLATE`, vẫn cho chấm và hiện nhắc đăng ký; công ty bật `face_required` thì 403 `error.face.required`.
  - `MATCH` → ghi `MATCH` + khoảng cách. `MISMATCH` → `FLAG`: ghi kết quả, cho chấm; `BLOCK`: 403 `error.face.mismatch`.
  - Khác `modelVersion` với mẫu → 409 `error.face.model_changed` (đăng ký lại).
- Dòng bảng công / theo ngày của quản lý trả `checkInFaceResult` / `checkOutFaceResult`; popup chi tiết lượt chấm hiện thêm dòng "Khuôn mặt: khớp / không khớp / chưa đăng ký".
- Nhật ký: `FACE_ENROLL`, `FACE_DELETE`, `FACE_MISMATCH` (không lưu vector). Giới hạn tần suất đăng ký / thử qua `RateLimiter`.

## Frontend (web)
- Mô hình: face-api.js (bản vladmandic, 128 chiều) — **tự host** các tệp mô hình (`tiny_face_detector`, `face_landmark_68_tiny`, `face_recognition`, ~6 MB) trong `apps/hrm/web/`; không gọi CDN (CSP + riêng tư). Nạp lười khi mở màn cần dùng.
- Cầu nối JS ↔ Dart: `getUserMedia` + face-api trong `web/face_bridge.js`, Dart gọi qua `dart:js_interop`, gói trong `packages/bosskin_core` bản `_web` / `_stub` để bản di động vẫn biên dịch (quy tắc 9).
- Màn:
  1. Hồ sơ → thẻ "Khuôn mặt chấm công" (đăng ký / đăng ký lại / xoá, hộp đồng ý trước khi mở camera).
  2. Màn Check-in: khi công ty bật, nút chấm công mở khung camera, tự nhận mặt, gửi kèm embedding. Chưa đăng ký → nhắc đăng ký.
  3. Bảng công: biểu tượng kết quả khớp ở ô giờ vào / ra, popup chi tiết.
  4. Cài đặt công ty: thẻ "Khuôn mặt" (công tắc, ngưỡng, hành động khi không khớp).
- Chỉ mở camera sau khi người dùng bấm; không lưu ảnh ở mức 2 (ảnh bằng chứng là mức 1, làm riêng).

## Pháp lý & chính sách
- Dữ liệu sinh trắc học = dữ liệu cá nhân nhạy cảm (Nghị định 13/2023): cần đồng ý rõ ràng, ghi `consent_at` + `consent_version`.
- Cập nhật Chính sách bảo vệ dữ liệu (`landing/hrm`, tăng `POLICY_VERSION` và `TRIAL_POLICY_VERSION` cùng lúc) — **chờ chủ dự án duyệt nội dung**, không đẩy lên `main`.
- Mẫu bị xoá khi nghỉ việc (`resign`) và khi công ty bị xoá.

## Việc phải làm cùng đợt (quy tắc 2)
Migration + entity + service + controller + `FeatureRoutes` + nhãn tính năng vi/en; `error.face.*` vi/en ở `error_utils`; l10n vi/en (`hrm_*.arb` rồi `merge_arb.py`, `flutter gen-l10n`); nhãn nhật ký ở `audit_log_screen.dart`; sinh lại `docs/he-thong/{api,csdl,quyen}.md`; trang trợ giúp `help/src` + `src-en`; `docs/review-2026-10/ke-hoach.html`; seed `dev/seed-th.ps1` nếu ảnh hưởng; test `FaceMatchTest` (so khớp thuần, không cần Docker) + `FacePunchTest` (tích hợp, CI).

## Thứ tự làm
1. Backend: migration, entity, service so khớp (hàm thuần + test), API, tích hợp vào chấm công, quyền, tính năng.
2. Dựng ảnh minh hoạ giao diện → gửi chủ dự án duyệt (chưa viết Dart).
3. Sau khi duyệt: cầu nối JS, các màn, ảnh thật desktop + điện thoại.
4. Tài liệu, trợ giúp, chính sách, đẩy `dev`, CI xanh.

## Rủi ro đã biết
- Độ chính xác phụ thuộc camera và ánh sáng; cần thử trên nhiều máy thật (em không có camera thật trong phiên cloud, chỉ kiểm được luồng bằng video / ảnh giả lập).
- Anh em sinh đôi, người giống nhau: ngưỡng cao hơn thì từ chối nhầm nhiều hơn. Mặc định `FLAG` để không chặn người thật.
- Mô hình đổi phiên bản → mọi mẫu cũ phải đăng ký lại.
