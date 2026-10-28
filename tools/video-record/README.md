# Quay video thao tác có phụ đề / khoanh đỏ

Chạy app thử (`tools/mobile-audit/run.sh up`, công ty mẫu An Phát, đăng nhập `admin@anphat.local` / `AnPhat2026demo`), rồi:

```
python3 tut.py ch1      # từng chương hướng dẫn: ch1 … ch9, ch5m (quản lý duyệt)
python3 demo.py         # video demo các menu
```

- `rec.py`: bộ quay — Playwright điều khiển trình duyệt, ghi hình bằng CDP screencast (không cần ffmpeg của Playwright), lớp phủ DOM (phụ đề, vòng đỏ, mũi tên, con trỏ vàng), `ffmpeg` ghép ra mp4. Tìm phần tử bằng nhãn trợ năng của Flutter web (`flt-semantics`, `input`).
- `tut.py`: các chương hướng dẫn; `demo.py`: video demo. Sau khi quay nối các chương bằng `ffmpeg -f concat`.
- **Mỗi lần quay thật là tạo dữ liệu thật** trong DB thử (nhân viên, ca, hợp đồng, vai trò, phiếu lương…). Dữ liệu duy nhất theo từng lần (tên nhân viên, email, mã ca `CT2`, số hợp đồng, tên vai trò, nhân viên tính lương) nằm ở đầu `tut.py` — đổi trước khi quay lại, nếu không app báo trùng.
- Không chạy vào DB dev / prod của khách. Cần `/opt/pw-browsers/chromium`, `ffmpeg`.
