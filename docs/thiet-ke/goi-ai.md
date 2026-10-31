# Gói cho AI (xuất ngữ cảnh → AI trả JSON → nhập lại)

Trạng thái: **thiết kế, chờ duyệt ảnh giao diện** (30/10/2026). Giai đoạn 0 (sửa nền Excel) đã xong và nằm ở `dev`.

## 1. Mục tiêu và quyết định của chủ dự án

Người dùng bấm một nút để tải **một gói ngữ cảnh tự đủ** (prompt). Họ đưa gói cho một AI bất kỳ (ChatGPT, Claude, Gemini…), mô tả nhu cầu, rồi **nhập lại** kết quả AI trả về theo đúng định dạng. Dùng được cho:

- **Công ty đã có dữ liệu**: nhờ AI viết công thức lương, biến, bậc lương, ca, loại phép… đúng với cấu hình hiện có.
- **Công ty mới / Thiết lập nhanh**: nhờ AI dựng bộ dữ liệu ban đầu từ mô tả ngành nghề, hoặc **chuyển file Excel nhân viên cũ** (người dùng đính kèm file đó cùng gói khi hỏi AI) sang định dạng BossKin.

Quyết định đã chốt:

| # | Quyết định |
|---|---|
| 1 | Là **tính năng riêng `AI_PACK`**, system admin bật / tắt theo công ty (giống `TIME_BAND`, `KPI`). |
| 2 | Gói **kèm số tiền thật** (mức lương bậc, tỷ lệ bảo hiểm…) để người dùng xác nhận thực tế; có cảnh báo và ô đồng ý trước khi tải. Không bao giờ kèm dữ liệu cá nhân đầy đủ (họ tên, CCCD, tài khoản ngân hàng, lương từng người). |
| 3 | **Ngày hiệu lực công thức do người dùng chọn** ở bước xem trước (mặc định: kỳ lương kế tiếp). |
| 4 | Sửa "MERGE ô trống = xoá" ở bảng nhập tại chỗ: đã làm ở giai đoạn 0 (`workbookFromRows`). |
| + | Phải có **cảnh báo rủi ro AI** rõ ràng cho người dùng; prompt phải **đủ để mọi AI hiểu và trả đúng định dạng**; người dùng có thể **đính kèm Excel cũ** để AI chuyển đổi. |

## 2. Kiến trúc (advisor đã soát)

Gói backend `com.bosskin.aipack`:

- `AiPackSection` (SPI, mẫu `DriverRegistry`): `key()`, `order()`, `available(User)` (tính năng + công tắc công ty + quyền), `context(ctx, level)` → Markdown + danh mục mã được phép tham chiếu, `schema()` → mảnh JSON Schema, `target()` → nơi nhập.
- `DescriptorSection`: **một lớp chung** tự sinh section cho mọi descriptor Excel (cột, chú thích, ví dụ từ `excel.note.*` / `excel.example.*`) → 13 loại có ngay. Thêm loại Excel mới là gói tự có.
- Section riêng: `FormulaCatalogSection` (`SYSTEM_VARS`, biến Global, khung giờ, tên biến KPI / PIECE thật của công ty, hàm được phép), `CompanySettingsSection` (giai đoạn 2), `KpiSection` / `PieceSection` (giai đoạn 3, chỉ có mặt khi công ty bật; tắt thì ghi "tính năng tắt, đừng đề xuất").
- `AiPackRegistry`, `AiPackService.build`, `AiPackImportService.preview/apply`.
- Endpoint (`FeatureRoutes` + tính năng `AI_PACK`):
  - `GET  /api/v1/ai-pack/sections`
  - `POST /api/v1/ai-pack/build` `{mode: SETUP|ADJUST, scope[], level, need?, industry?}` → `.md`
  - `POST /api/v1/ai-pack/preview` (JSON dán vào) → `UniversalImportDiff` theo loại
  - `POST /api/v1/ai-pack/apply` (một giao dịch, chỉ MERGE)
- Flutter: `widgets/ai_pack_dialog.dart` (tạo gói), `widgets/ai_json_import_dialog.dart` (nhập kết quả), `data/repositories/ai_pack_repository.dart`; Thiết lập nhanh thêm `_Mode.ai`.

Tái dùng, không nhân đôi: JSON → dòng Excel → `descriptor.importRows` (cùng kiểm tra, cùng quyền `ExcelModulePermissions`, cùng nhật ký). Loại không có Excel (cài đặt, KPI, sản phẩm) dùng `AiImporter` riêng, cùng kết quả `UniversalImportDiff`.

## 3. Mức dữ liệu trong gói

| Mức | Nội dung | Mặc định |
|---|---|---|
| **Cấu hình** | Phòng ban, chức vụ, bậc lương **(kèm mức lương)**, ca, loại phép, khung giờ, biến, công thức, cài đặt chấm công / lương (ngày–đêm, làm tròn, dung sai, công chuẩn…), tỷ lệ bảo hiểm | Có |
| **+ Mẫu ẩn danh** | Vài dòng nhân viên / chấm công làm ví dụ: mã giả `NV001`, bỏ tên, email, CCCD, tài khoản, MST | Tích chọn |
| Dữ liệu cá nhân đầy đủ | Họ tên, CCCD, lương từng người | **Không có** |

Server sinh gói (lọc quyền và tính năng một chỗ), `PackRedactor` gắn nhãn lớp dữ liệu cho từng trường (`CONFIG`, `SAMPLE`, `MONEY`, `PERSONAL`). Nhật ký `AI_PACK_EXPORT` ghi người tải, phạm vi, mức, kích thước — **không lưu nội dung gói**. Gói có trần kích thước; vượt thì bắt thu hẹp phạm vi.

## 4. Khung prompt (sinh từ code)

```
# BossKin — gói cấu hình cho trợ lý AI   (định dạng v1, ngày giờ, mã nhận dạng gói)
## 0. Việc của bạn
Bạn là trợ lý cấu hình cho BossKin (chấm công + tính lương Việt Nam). Người dùng sẽ mô tả nhu cầu ở mục 8.
Bạn chỉ được trả về MỘT khối JSON đúng định dạng ở mục 5. Không giải thích bên ngoài khối JSON.
## 1. Quy trình bắt buộc
1) Đọc nhu cầu. 2) Nếu thiếu thông tin → HỎI LẠI một lượt (tối đa 7 câu, mỗi câu kèm lựa chọn gợi ý), CHƯA trả JSON.
3) Đủ thông tin → trả JSON. 4) Tự kiểm tra theo mục 7 trước khi trả.
## 2. Bản đồ khái niệm   (phòng ban → chức vụ → nhân viên; bậc lương; ca; biến → công thức; …)
## 3. Cấu hình hiện có của công ty   (dữ liệu thật theo phạm vi đã chọn)
## 4. Biến và hàm được phép   (danh mục biến + mô tả; tên biến riêng của công ty; chỉ dùng tên có trong danh sách)
## 5. Định dạng trả về   (JSON Schema + 2 ví dụ đúng)
## 6. Quy tắc nghiệp vụ và điều cấm   (mã không đổi; chỉ tạo/sửa không xoá; loại lương hợp lệ; thứ tự biến trước công thức;
   luật thuế/BHXH VN đang áp dụng; PIECE_PAY không tự cộng vào lương; …)
## 7. Danh sách tự kiểm tra trước khi trả
## 8. Chuyển đổi dữ liệu cũ   (khi người dùng đính kèm file Excel/CSV cũ: ánh xạ cột, giữ số 0 đầu của điện thoại,
   ngày dd/MM/yyyy, giới tính, tự sinh mã theo mẫu công ty, tạo phòng ban/chức vụ còn thiếu TRƯỚC khi tạo nhân viên,
   báo dòng không chuyển được ở mục "assumptions"; không bịa dữ liệu thiếu)
## 9. Nhu cầu của người dùng   (điền sẵn từ ô "Nhu cầu của bạn" nếu có)
```

Ngân hàng câu hỏi theo loại việc do từng section đóng góp (ví dụ công thức lương: áp dụng cho bậc nào, tính theo công hay giờ, có chịu thuế / đóng BH không, làm tròn, hiệu lực từ ngày nào, xử lý nghỉ không lương).

## 5. Định dạng JSON trả về (v1)

```json
{"bosskinPack":"1","packFingerprint":"…","mode":"ADJUST",
 "data":{"department":[{"department.code":"KT","department.name":"Kế toán"}],
         "formula_variable":[…],"salary_formula":[…],"salary_grade":[…],"employee":[…]},
 "settingsProposals":[{"path":"attendance.lateToleranceMinutes","value":10,"reason":"…"}],
 "assumptions":["…"]}
```

- Khoá dòng = `columnKey` của descriptor; chỉ **tạo / sửa (MERGE)**, không có xoá.
- Lỗi báo theo đường dẫn `data.salary_formula[2]`, dùng lại `UniversalImportDiff`.
- `packFingerprint` lệch lúc nhập → cảnh báo "cấu hình đã đổi từ lúc xuất gói".
- Bộ đọc chịu lỗi nhẹ: bỏ rào ```` ``` ````, tìm khối JSON đầu tiên, báo rõ nếu thiếu / thừa trường.
- `settingsProposals` (giai đoạn 2) hiện thành bảng **trước / sau**, duyệt từng dòng; server đọc cấu hình hiện tại, áp các dòng được chọn rồi lưu một lần.

## 6. Nhập lại và an toàn

1. **Xem trước** luôn có; không có đường nhập thẳng.
2. `apply` đi qua đúng `importAll` của nhập Excel (từng sheet tự commit, có sheet dùng giao dịch riêng nên không bọc giao dịch ngoài); an toàn nhờ **kiểm trước**: còn lỗi ở xem trước thì từ chối, không ghi gì.
3. **Công thức do AI tạo**: người dùng **chọn ngày hiệu lực (không được trước hôm nay)** ngay ở bảng xem trước (mặc định kỳ lương kế tiếp), kèm cảnh báo; biểu thức kiểm qua `FormulaValidationService` (đã gắn ở giai đoạn 0). Giai đoạn 3: tính thử trên nhân viên mẫu (rollback).
4. Biến / mã tham chiếu AI bịa → báo lỗi đúng dòng, các dòng đúng vẫn xem trước được.
5. Nhật ký `AI_PACK_IMPORT`; quyền nhập = quyền của từng loại dữ liệu (`ExcelModulePermissions`), thêm tính năng `AI_PACK` bật.

## 7. Cảnh báo rủi ro AI (hiện cho người dùng)

Hiện ở hộp tải gói (kèm ô đồng ý) và ở hộp nhập kết quả:

- AI có thể **bịa** biến, mã, số liệu hoặc hiểu sai nghiệp vụ; công thức đúng cú pháp vẫn có thể **tính sai lương**.
- BossKin không kiểm được **ý nghĩa** của công thức. **Luôn xem trước, kiểm tra bằng số thật** và chọn ngày hiệu lực đúng; nên nhờ kế toán / nhân sự xem lại.
- File gói chứa **cấu hình và số tiền của công ty**. Khi dán vào dịch vụ AI bên ngoài, dữ liệu đó rời khỏi BossKin; chỉ dùng dịch vụ bạn tin tưởng và không đính kèm dữ liệu cá nhân ngoài mức cần thiết (nếu đính kèm Excel nhân viên cũ, hãy cân nhắc quy định bảo vệ dữ liệu cá nhân).
- Kết quả của AI **không tự áp dụng**: chỉ có hiệu lực sau khi bạn bấm Xác nhận.

## 8. Tích hợp Thiết lập nhanh

- Chế độ thứ tư **"AI"** cạnh Nhập bảng / Từng dòng / File Excel. Ở mỗi bước, gói chỉ chứa section của bước đó, JSON nhận vào chỉ chấp nhận các loại của bước.
- Bước 1: nút **"Dựng cả bộ bằng AI"** (`mode=SETUP`, mọi loại trong `QUICK_TYPES` + công thức); công ty trống có thêm mẫu theo ngành (`resources/aipack/industry/*.md`, gợi ý đưa vào prompt, không phải dữ liệu seed).
- Kết quả đưa vào `UniversalImportPreviewDialog` hiện có (thêm khối ngày hiệu lực công thức và, về sau, đề xuất cài đặt).

## 9. Giai đoạn và kiểm chứng

| GĐ | Nội dung | Cỡ |
|---|---|---|
| 0 | Nền Excel: kiểm biểu thức, không xoá cột chưa gõ, cột quản lý trực tiếp — **xong (dev)** | M |
| 1 | `aipack` SPI + `DescriptorSection` + `FormulaCatalogSection`, build / preview / apply, tính năng `AI_PACK`, hộp tạo gói + hộp nhập kết quả, `_Mode.ai`, cảnh báo, nhập một giao dịch, ngày hiệu lực | L |
| 2 | Cài đặt công ty (bảng đề xuất trước/sau), mẫu theo ngành, mẫu ẩn danh | M |
| 3 | KPI, sản phẩm (`AiImporter`), tính thử công thức | L |
| 4 | Tài liệu tự sinh + CI kiểm lệch | S |

Test: gói sinh ra chứa đủ mã / biến hiện có và không chứa dữ liệu cá nhân; JSON → xem trước → nhập một giao dịch (đủ / thiếu trường / mã lạ / biến lạ / vòng); nhập lại cùng JSON = "không đổi"; tính năng tắt → 403; tính năng KPI / sản phẩm tắt → section vắng mặt; `ExcelRoundTripTest` giữ nguyên xanh.
Thử thật: mình đóng vai AI đọc gói và trả JSON cho vài nhu cầu mẫu (không gọi được AI khác từ môi trường này).

## 10. Rủi ro còn lại

- Chất lượng trả lời phụ thuộc AI người dùng chọn; bù bằng gói chặt + kiểm tra + xem trước.
- Công thức sai nghĩa: kiểm tự động không bắt hết; chốt chặn là xem trước, ngày hiệu lực do người dùng chọn và (GĐ 3) tính thử.
- Độ dài prompt với công ty lớn: chọn phạm vi + trần kích thước.
- Nhập nhiều sheet của luồng Excel cũ chưa nằm trong một giao dịch (không ảnh hưởng `apply` của gói AI vì nó có giao dịch riêng).

## 11. Máy chấm công CUSTOM (31/10/2026)
`timeclock_device` mang thêm cấu hình JSON (`tcDevice.mapping` / `pull` / `driverConfig`) cho máy tuỳ chỉnh đẩy lên (`GENERIC`) hoặc gọi vào máy (`HTTP_PULL`); phần `timeclock_schema` (JSON Schema + quy tắc + ví dụ) tự đi kèm khi chọn Máy chấm công và chỉ có với người có `TIMECLOCK_MANAGE`. Ô JSON trong gói là đối tượng lồng nhau (`AiPackRegistry.JSON_COLUMNS`), nhập nhận cả đối tượng lẫn chuỗi. Bí mật không ra / không vào; sửa gộp từng phần. Chi tiết: `docs/thiet-ke/may-cham-cong.md` mục "Cấu hình máy CUSTOM qua gói AI / Excel".

Nhập JSON báo lỗi cụ thể: `json_invalid`, `json_no_data`, `version_missing`, `fingerprint_missing`, `data_empty`, `row_empty` (thay cho "File trống" khi khoá của AI không khớp gói).
