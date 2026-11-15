---
title: Ca làm và phân ca
group: Quản lý
who: Quản lý ca, nhân sự
summary: Tạo ca (cố định, linh hoạt, qua đêm), phân ca cho nhân viên, điền nhanh, mẫu xoay ca, duyệt đổi ca.
---

## Danh sách ca

![Video: tạo ca làm mới](video:v-ca-lam-tao-ca)

Mở **Ca làm** → tab **Danh sách ca**. Mỗi ca có mã, giờ bắt đầu – kết thúc, giờ nghỉ giữa ca và số giờ làm.

![Danh sách ca](img:shift-list)

### Tạo ca mới

1. Bấm **Tạo ca mới**.
2. Nhập **Tên ca**, **Mã ca** (ngắn, hiện trên lưới phân ca), nhóm ca nếu muốn.
3. Chọn kiểu: **Giờ cố định** (vào – ra cố định) hoặc **Linh hoạt** (đủ số giờ trong một khung giờ; thiếu giờ tính là đi muộn).
4. Nhập giờ bắt đầu / kết thúc, giờ nghỉ (nếu có). Ca kết thúc sau 0 giờ được hiểu là **ca qua đêm**.
5. Chọn màu và phòng ban áp dụng → **Tạo ca mới**.

![Hộp tạo ca](img:shift-new)

## Phân công ca

![Video: điền nhanh ca trên lưới phân công](video:v-ca-lam-phan-cong)

Tab **Phân công ca** là lưới: dòng là nhân viên, cột là ngày trong kỳ (theo ngày chốt lương của công ty).

1. Chọn kỳ bằng mũi tên cạnh tháng; lọc phòng ban / tìm nhân viên nếu cần.
2. Bấm vào ô (nhân viên × ngày) để chọn ca; một ngày tối đa 4 ca, các ca không được chồng giờ.
3. **Điền nhanh ca**: mở bảng ca bên phải, chọn một ca rồi bấm vào nhiều ô liên tiếp để điền.

![Lưới phân công ca](img:shift-assign)

![Điền nhanh ca](img:shift-quickfill)

Ngày đã có dữ liệu chấm công (đã check-in/out, đã duyệt công, hoặc có đơn sửa giờ đã duyệt đang áp dụng) không xoá ca được. Còn đơn sửa giờ **chờ duyệt** thì duyệt hoặc từ chối đơn trước; đơn đã bị từ chối, đã huỷ hoặc đã tắt áp dụng (giờ bị gạch ngang trên bảng công) không cản việc xoá ca. **Xuất / Nhập Excel** dùng bảng ngang (nhân viên × ngày, ô là mã ca), có xem trước
trước khi nhập.

## Mẫu xoay ca

Cho tổ làm ca xoay vòng (vd. 6 ngày ca 1 – 6 ngày ca 2 – 2 ngày nghỉ).

1. Tab **Xoay ca** → **Thêm mẫu xoay**: đặt tên, độ dài chu kỳ, chọn ca cho từng ngày (để trống = nghỉ).
2. Bấm **Áp dụng cho nhân viên** trên mẫu: chọn nhân viên (lọc theo phòng ban hoặc tìm theo tên / mã), ngày bắt đầu, độ lệch ngày của từng người và khoảng thời gian cần sinh.
3. Tuỳ chọn **Bỏ qua ngày lễ**. Ngày đã có chấm công được giữ nguyên.
4. Tuỳ chọn **Bỏ qua ngày nghỉ theo lịch làm việc (không tính vào chuỗi ca)**: ngày nghỉ theo lịch làm việc của phòng ban (ví dụ T7, CN) và ngày lễ nghỉ được để trống, chuỗi ca dừng lại rồi tiếp tục ở ngày làm kế tiếp. Nhờ vậy mẫu chỉ cần nhập các ca liên tiếp (ví dụ 2 sáng, 2 chiều, 2 đêm) mà không phải tự thêm ngày nghỉ vào mẫu. Mặc định tắt; chỉ tích khi áp dụng cho nhóm có lịch làm việc cố định.

![Mẫu xoay ca](img:shift-rotation)

## Đăng ký lịch làm việc

Khi công ty bật **Đăng ký lịch làm việc** (Cài đặt công ty → Chung), Ca làm có thêm tab **Đăng ký lịch** cho người có quyền quản lý đăng ký lịch.

1. Bấm **Tạo đợt đăng ký**: đặt tên, chọn nhanh *Tuần sau* / *2 tuần tới* / *Tháng sau* hoặc tự chọn từ ngày – đến ngày (tối đa 62 ngày),
   chọn phòng ban, hạn chót (tới giờ đợt tự đóng) và giới hạn nếu cần (khung giờ cho phép, số giờ mỗi khung, số ngày tối thiểu, số người cần mỗi ngày).
2. **Lưu và mở đăng ký** — nhân viên thuộc các phòng ban đó nhận thông báo. Có thể **Đóng** / **Mở lại** đợt bất kỳ lúc nào ngay trên danh sách.
3. Bấm vào đợt để xem lưới người × ngày. Mỗi cột ngày có số người / số cần và nút **Duyệt (n)**: duyệt mọi đăng ký chờ của ngày đó → tạo phân ca luôn.
   Người đăng ký *rảnh cả ngày* cần chọn ca khi duyệt. Đăng ký trùng phân ca có sẵn được bỏ qua và báo lại.
4. Bấm một ô đang chờ để duyệt riêng, đổi sang ca khác / giờ khác, hoặc từ chối. Bấm tiêu đề ngày để xem số người theo từng giờ.
   Ô đã duyệt (màu xanh) hiện ca và giờ đã xếp; di chuột vào ô để xem nhân viên đã đăng ký gì.

Đăng ký chỉ là nguyện vọng — quản lý vẫn xếp ca bình thường ở **Phân công ca**.

## Địa điểm làm việc

Khi công ty bật **Quản lý địa điểm** (Cài đặt công ty → thẻ **Quản lý địa điểm**), menu **Địa điểm làm việc** (ngay dưới **Ca làm**, nhóm Ca & chấm công) hiện cho người có quyền xem địa điểm — dùng khi nhân viên làm ở nhiều nơi (nhà, kho, cửa hàng, địa điểm A / B / C…).

1. Menu **Địa điểm làm việc** → **Thêm địa điểm**: nhập mã (duy nhất, vd. `KHO1`), tên, loại (văn phòng / cửa hàng, kho, công trình, làm tại nhà, khác), địa chỉ, màu; vị trí trên bản đồ + bán kính là tuỳ chọn — **có vị trí thì nhân viên chỉ chấm công vào / ra được trong bán kính đó** khi làm ca ở địa điểm này (thay vị trí công ty / phòng ban cho ca đó); để trống = không giới hạn.
2. Xếp nhân viên vào địa điểm theo ba cách:
   - **Xếp nhanh**: mở bảng *Xếp nhanh*, chọn **Địa điểm** + một ca, rồi bấm vào các ô của nhân viên A, B, C. Ô đã có đúng ca đó nhưng khác địa điểm chỉ được đổi địa điểm.
   - **Từng ô**: bấm ô trong lưới, chọn **Địa điểm làm việc** rồi chọn ca (hoặc **Chỉ đổi địa điểm** để giữ nguyên ca).
   - **Hàng loạt**: nút **Gán địa điểm hàng loạt** (biểu tượng ghim) — chọn địa điểm, khoảng ngày, nhân viên; chỉ các ca đã xếp được gán, ngày chưa có ca bỏ qua.
   - Ở cả ba cách, danh sách chọn địa điểm có mục **＋ Thêm địa điểm** ở cuối (người có quyền tạo địa điểm): điền mã, tên… rồi lưu — địa điểm mới được chọn ngay, không cần quay lại menu **Địa điểm làm việc**.
3. Trên lưới, thanh ca hiện thêm mã địa điểm (di chuột để xem tên đầy đủ); bảng công và chấm công theo ngày hiện biểu tượng ghim ở ô ca.
4. Muốn chọn địa điểm khi xếp ca, bật **Gắn địa điểm làm việc vào ca** (thẻ **Ca & lịch làm việc**) — công tắc này độc lập với **Quản lý địa điểm**: nếu chỉ bật công tắc này, ô địa điểm trong hộp xếp ca có mục **Thêm địa điểm** để nhập thẳng tên, vị trí và bán kính ngay tại ca (không vào danh mục; các ca nhập giống nhau dùng chung một địa điểm). Địa điểm đã dùng trong phân ca **không xoá được** — tắt *Đang dùng* để ngừng dùng (ca cũ vẫn giữ tên địa điểm). Ngừng dùng chỉ không cho gán địa điểm đó vào ca mới; **các ca đã gán vẫn chấm công theo vị trí của địa điểm đó** (muốn gỡ giới hạn cho ca nào thì đổi địa điểm hoặc bỏ địa điểm của ca đó).
5. Báo cáo **Phân ca theo địa điểm** (màn Báo cáo, nhóm Chấm công): số nhân viên, số ca, giờ kế hoạch và giờ thực tế theo từng địa điểm kèm chi tiết từng ca.

Quyền: **Xem địa điểm**, **Tạo / sửa / xoá địa điểm**, **Gán địa điểm khi xếp ca** (cần thêm quyền Quản lý ca làm). Xoay ca và duyệt đăng ký lịch tạo ca chưa có địa điểm — gán sau bằng cách trên. Excel: sheet *Địa điểm làm việc* và hai cột *Mã / Tên địa điểm* ở phân công ca (để trống = giữ nguyên, nhập `-` = bỏ địa điểm).

## Duyệt đổi ca

Mở **Đổi ca** → lọc **Chờ duyệt**. Mỗi yêu cầu hiện ai đổi với ai, ca và ngày. Bấm **Duyệt** hoặc **Từ chối**.

![Duyệt yêu cầu đổi ca](img:swap-approve)
