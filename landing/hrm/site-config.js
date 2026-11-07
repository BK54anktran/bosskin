/* Cấu hình trang giới thiệu + trang trợ giúp (/help/ đọc ../site-config.js) — sửa ở đây khi triển khai (xem landing/hrm/README.md) */
window.BOSSKIN = {
  // Trang đăng nhập app web. '' = ẩn nút "Đăng nhập" (khi app chưa lên mạng). 8099 = chạy thử trên máy dev.
  appUrl: location.port === '8099' ? 'http://localhost:3000/login' : 'https://app.bosskin.io.vn/login',
  // File cài cho Android (nút "Tải cho Android" ở mục Cài đặt). '' = nút Android cài bằng trình duyệt (nút "Cài đặt" một chạm, giống iPhone).
  // File do máy dev build + ký khoá phát hành rồi đưa lên release "app-latest" (landing/hrm/README.md).
  // TẠM ẨN (23/10/2026): app còn sửa nhiều, không để người dùng tải file liên tục. Cần mở lại → điền:
  //   'https://github.com/BK54anktran/bosskin-releases/releases/download/app-latest/bosskin.apk'
  apkUrl: '',
  // Nơi nhận form dùng thử: backend BossKin (vd 'https://api.ten-mien.vn'); lưu ở MySQL của BossKin, xem ở /admin → Yêu cầu dùng thử.
  // Máy dev (cổng 8099) gửi vào backend chạy local :8080. Từ 03/11/2026 không còn gửi thẳng Supabase.
  apiUrl: location.port === '8099' ? 'http://localhost:8080' : 'https://api.bosskin.io.vn',
  contactEmail: 'bosskinhrm@gmail.com',   // email liên hệ (mục dùng thử + chân trang), vd 'lienhe@ten-mien.vn'
  contactPhone: '0865 854 002',   // số điện thoại / Zalo (mục dùng thử + chân trang)
  // Mạng xã hội ở chân trang — để '' thì ẩn biểu tượng đó
  facebookUrl: 'https://www.facebook.com/1353132977886335',   // trang Facebook BossKin (id trang)
  tiktokUrl: 'https://www.tiktok.com/@bosskin_hrm',
  youtubeUrl: 'https://www.youtube.com/channel/UClzGlcmyIlkL85HvTe-bQVg',
};
