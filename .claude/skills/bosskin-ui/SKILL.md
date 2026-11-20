---
name: bosskin-ui
description: >
  Quy tắc giao diện Flutter của Bosskin (khoảng cách form / thẻ, widget dùng chung, màu AppTheme, l10n,
  responsive điện thoại, quy trình ảnh bằng chứng). Dùng KHI tạo hoặc sửa màn hình, form, hộp thoại, thẻ,
  bảng, danh sách trong apps/hrm/lib/presentation hoặc packages/bosskin_core/lib/presentation, hoặc khi chủ dự án
  chê bố cục lệch / dính / tràn trên điện thoại. Không dùng cho việc chỉ sửa backend.
---

# Giao diện Bosskin — checklist trước khi viết và trước khi báo xong

Nguồn quy tắc gốc là `CLAUDE.md` (mục 1b, 1c, 3, 7, 8 và "Quy tắc bắt buộc — Frontend"). Skill này là bản gọn để làm theo.
CI chặn vi phạm: chạy các check ở cuối trước khi push.

## 1. Dùng lại, đừng tự dựng

Tìm widget có sẵn trước khi viết. Nếu cùng một đoạn UI lặp ở ≥ 2 màn hình thì tách vào `presentation/widgets/`.

| Việc | Dùng | Ở đâu |
|---|---|---|
| Ẩn / hiện theo quyền | `PermissionGuard` | `bosskin_core/presentation/widgets` |
| Chọn một giá trị (≥ 5 mục) | `AppDropdown` | cùng thư mục |
| Chọn 2–4 mục | `SegmentedButton` hoặc `AppDropdown` (một hàng) | Flutter / cùng thư mục |
| Ô chọn có tìm kiếm | `SearchableSelectField` | cùng thư mục |
| Ô tìm kiếm | `SearchTextField` | cùng thư mục |
| Phân trang | `PaginationBar` | cùng thư mục |
| Chip trạng thái | `StatusBadge` | cùng thư mục |
| Màn / vùng rỗng | `EmptyState` | cùng thư mục |
| Ô ngày | `DateField` | cùng thư mục |
| Khối gập | `CollapsibleCard` | cùng thư mục |
| Chọn phòng ban | `DepartmentPickerField` | `apps/hrm/.../widgets` |
| Chọn quản lý | `ManagerDropdown` | `apps/hrm/.../widgets` |
| Form / hộp thoại nhập liệu | `FormColumn` + `FormSpacing` | `bosskin_core` |
| Thẻ xếp dọc | `SpacedCard` + `CardSpacing.gap` | `bosskin_core` |

Không viết widget cục bộ trong file screen nếu nó dùng lại được. Xem màn tương tự trong app để giữ cùng phong cách.

## 2. Khoảng cách

- **Form (≥ 12 px, chuẩn 16):** giữa hai ô nhập, hoặc giữa tiêu đề / đường kẻ / chữ mô tả và ô nhập đứng ngay dưới. Giữa hai mục form: `FormSpacing.section` (28).
  Không viết `SizedBox(height: 4|8|10)` ngay trước một ô nhập. Hàm dựng mục phải chừa khoảng sau đường kẻ. Ô đầu vùng cuộn cần `FormSpacing.labelRoom`.
- **Thẻ xếp dọc: đúng 16 dp.** Dùng `SpacedCard(child: …)`; không `Padding(bottom: 16)` quanh `Card`, không rải `SizedBox(height: 16|20|24)` giữa các thẻ.
  Tự dựng thì `Card(margin: EdgeInsets.zero, …)` + `CardSpacing.gap`. Khối có thể tự ẩn: đừng đặt `SizedBox` ngoài khối đó (khoảng cách sẽ gấp đôi).
- Chỗ cố ý khác: thêm `// form-spacing: ok` (ô nhập) hoặc `// card-spacing: ok` (`Card(`) cuối dòng.

```dart
// Sai
Column(children: [TextField(...), const SizedBox(height: 8), TextField(...)])
Padding(padding: const EdgeInsets.only(bottom: 16), child: Card(child: ...))

// Đúng
FormColumn(children: [TextField(...), TextField(...)])
SpacedCard(child: ...)
```

## 3. Màu và giao diện tối

- Không viết cứng `Colors.white`, `Colors.grey[…]`, `Color(0xFF…)`, nền "-50". Dùng `AppTheme.background`, `surface`, `surfaceAlt`, `textPrimary`, `textSecondary`, `textMuted`, `border`, `AppTheme.tint(màu)`.
- Màu thương hiệu / trạng thái (`primary`, `error`, `warning`, `success`, `secondary`) giữ nguyên; chữ trắng trên nền màu vẫn `Colors.white`.
- CI `check_ui_rules.py` chặn màu viết cứng mới (`Colors.grey`, nền `-50/-100`, `Color(0x…)`, `Colors.white` làm nền). Màu của dữ liệu (vd. bảng màu địa điểm) thì thêm `// ui: ok` cuối dòng.
- Các màu theo chế độ là **getter**: không dùng trong `const` (`TextStyle(color: AppTheme.textSecondary)`, không `const TextStyle(...)`); hằng toàn cục chứa chúng phải là getter.

## 4. Chữ và l10n

- Mọi chuỗi hiển thị qua l10n (`final s = AppLocalizations.of(context)!`), thêm vào **cả hai** `.arb` vi + en. Chuỗi nhân sự sửa ở `apps/hrm/l10n_src/hrm_vi.arb` / `hrm_en.arb`, rồi
  `python3 tools/l10n/merge_arb.py` và `flutter gen-l10n` trong `apps/hrm`. Chuỗi dùng chung ở `packages/bosskin_core/lib/l10n`.
- **Nút và cỡ chữ (quy tắc 1d):** nút do theme quyết định — điện thoại `AppTheme.compact()` (nút 38, text button 34, chữ 13 w600), desktop theme gốc (chữ nút 15); số đo thực hiện nay nút chữ cao 30 (điện thoại) / 32 (desktop) — xem quy tắc 1d; không tự viết `minimumSize` / `fixedSize` / chiều cao nút, nút nhỏ dùng `VisualDensity.compact`. Một nút chính mỗi hộp. Cỡ chữ chỉ 11 / 12 / 13 (điện thoại) / 14 (desktop) / 15 (chữ nút desktop) / 16 / 18 / 22+; không thêm 9, 10, 10.5, 12.5; ưu tiên `textTheme`.
- Mã lỗi backend mới → thêm bản dịch vi + en ở `apps/hrm/lib/core/utils/hrm_error_messages.dart`.
- Không viết cứng locale `'vi'`, thứ `T2…CN`, `enum.name`, ký hiệu tiền (`₫`, `đ`); dùng `core/utils` (`locale_utils`, `company_currency_utils`, `text_utils`).
- **Không tự thêm** ghi chú, `helperText`, tooltip, biểu ngữ, nút phụ, chữ giải thích khi chủ dự án không đòi (đặt ở trang trợ giúp / tài liệu). Cần thêm thì hỏi trước.
- Đổi thứ gì thì xoá luôn phần thừa đi kèm (khoá l10n, biến, import không dùng).

## 5. Điện thoại (< 600 dp; kiểm ở 390 px)

- Không đặt ô rộng cố định (`SizedBox(width: …)`) cạnh `Spacer()` trong một `Row`; dùng `LayoutBuilder` / `Expanded` / `Wrap`.
- Nhóm 2–4 lựa chọn xếp **một hàng** (`SegmentedButton` / `AppDropdown`), không nhiều `RadioListTile` trong `Wrap` (mục cuối rớt dòng lẻ). Không đặt chiều rộng cố định cho từng mục.
- Thanh công cụ nhiều nút: hẹp thì xếp cột / hàng cuộn ngang. Form nhiều cột dưới 600 dp xếp một cột. `Row` chứa `Flexible`/`Expanded` phải có bề rộng giới hạn.
- Phần cố định (thanh dưới, phân trang, tiêu đề) gọn: không chiều cao cố định, dùng `minHeight`. Không đặt `minimumSize` lớn hơn cho nút thường.
- Hộp thoại: không xếp nhiều ô rộng cố định cạnh nhau.
- Widget bấm được trên desktop: thêm `MouseRegion(cursor: SystemMouseCursors.click)`. Trong `showDialog` dùng `Navigator.pop(ctx, …)` (không `context` ngoài).

## 6. Trước khi báo xong (bắt buộc theo quy tắc 7)

1. Chạy: `python3 tools/ci/check_form_spacing.py`, `check_card_spacing.py`, `check_ui_rules.py` (màu viết cứng, `RadioListTile` trong `Wrap`), `check_vi_literals.py`, `check_error_keys.py` và `flutter analyze` (xong thì `git checkout apps/hrm/analysis_options.yaml`).
2. Chạy app thật (`tools/mobile-audit/run.sh up|reload`), chụp **cả desktop 1280×800 và điện thoại 390×844** bằng `tools/mobile-audit/flow.js` (không viết script chụp mới; điều hướng bằng `goto:`, đừng tải lại trang).
3. **Mở từng ảnh bằng `Read` và tự xem:** đúng chỗ được yêu cầu? chữ cắt / tràn / xuống dòng lẻ? nút mồ côi? ô dính nhãn / đường kẻ? khoảng cách giữa các khối đều? biểu tượng hiện đủ (không ô vuông)? Có lỗi thì sửa rồi chụp lại, không gửi ảnh còn lỗi.
4. Gửi ảnh cho chủ dự án (`SendUserFile`). **Sửa giao diện: gửi ảnh xem trước và chờ đồng ý trước khi commit / push.** Ảnh đã duyệt lưu bằng `tools/docs/luu_anh.py`.
5. Đổi màn / luồng thì cập nhật trang trợ giúp `help/src` + `help/src-en`.

Ảnh thử, ảnh "trước", ảnh lỗi để ở `/tmp` hoặc scratchpad, không commit.
