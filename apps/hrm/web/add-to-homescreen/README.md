# add-to-homescreen (bản tự lưu)

Thư viện [philfung/add-to-homescreen](https://github.com/philfung/add-to-homescreen) 4.6.0 (MIT, xem `LICENSE`), chép từ `dist/` của repo gốc, chỉ giữ bản tiếng Việt (`_vn`, mã ngôn ngữ của thư viện là `vn`),
tiếng Anh (`_en`) và các ảnh hướng dẫn đang dùng. Đã bỏ dòng `@import` Google Fonts trong CSS (không gọi ra ngoài). Không sửa mã.
Chỉ `apps/hrm/web/index.html` nạp thư viện này, và chỉ khi iPhone / iPad mở app kèm `?cai-dat=1` rồi bấm "Xem hướng dẫn".
Nâng bản: chép lại từ repo gốc, kiểm tra không có lệnh gọi mạng (`fetch`, `XMLHttpRequest`, `http`) trong file `.js` và `.css`.
