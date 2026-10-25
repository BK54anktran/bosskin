/* Cấu hình trang giới thiệu + trang trợ giúp (/help/ đọc ../site-config.js) — sửa ở đây khi triển khai (xem landing/README.md) */
window.BOSSKIN = {
  // Trang đăng nhập app web. '' = ẩn nút "Đăng nhập" (khi app chưa lên mạng). 8099 = chạy thử trên máy dev.
  appUrl: location.port === '8099' ? 'http://localhost:3000/login' : 'https://app.bosskin.io.vn/login',
  // File cài cho Android (nút "Tải cho Android" ở mục Cài đặt). '' = nút Android cài bằng trình duyệt (nút "Cài đặt" một chạm, giống iPhone).
  // File do máy dev build + ký khoá phát hành rồi đưa lên release "app-latest" (landing/README.md).
  // TẠM ẨN (23/10/2026): app còn sửa nhiều, không để người dùng tải file liên tục. Cần mở lại → điền:
  //   'https://github.com/BK54anktran/bosskin-releases/releases/download/app-latest/bosskin.apk'
  apkUrl: '',
  // Nơi nhận form dùng thử (phải có một trong hai), theo thứ tự ưu tiên:
  //  1. apiUrl — backend BossKin (vd 'https://api.ten-mien.vn'), xem ở /admin → Yêu cầu dùng thử;
  //  2. supabaseUrl + supabaseKey — bảng trial_requests trên Supabase.
  // Từ 25/10/2026 form gửi vào backend (đăng ký dùng thử tự động: email xác nhận → kích hoạt); backend vẫn ghi yêu cầu vào Supabase. Máy dev (cổng 8099) dùng Supabase trực tiếp.
  apiUrl: location.port === '8099' ? '' : 'https://api.bosskin.io.vn',
  supabaseUrl: 'https://apcppqwwnoyliwlhqtyx.supabase.co',
  supabaseKey: 'sb_publishable_lmZvVB_ao3EZrwiKl4174A_1dCrGFWV',   // khoá công khai: chỉ được THÊM dòng (RLS)
  contactEmail: 'bosskinhrm@gmail.com',   // email liên hệ (mục dùng thử + chân trang), vd 'lienhe@ten-mien.vn'
  contactPhone: '0865 854 002',   // số điện thoại / Zalo (mục dùng thử + chân trang)
  // Thông tin đơn vị vận hành (trang Giới thiệu / Liên hệ / Chính sách / Điều khoản): '' = ẩn dòng đó. Điền khi đã có.
  legalName: '',   // tên pháp nhân / tên đơn vị đứng tên vận hành BossKin
  taxCode: '',     // mã số thuế
  address: '',     // địa chỉ liên hệ
  // Mạng xã hội ở chân trang — để '' thì ẩn biểu tượng đó
  facebookUrl: 'https://www.facebook.com/1353132977886335',   // trang Facebook BossKin (id trang)
  tiktokUrl: 'https://www.tiktok.com/@bosskin_hrm',
  youtubeUrl: 'https://www.youtube.com/channel/UClzGlcmyIlkL85HvTe-bQVg',
};
