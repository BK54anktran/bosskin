# Công cụ dựng video ngắn hằng ngày (9:16)

Điền một file kịch bản JSON → một lệnh → `out/<slug>/video.mp4` (Reels / TikTok / Shorts), `cover.jpg`, `captions.md` (caption 3 nền tảng + nguồn cảnh quay).

## Cần có
- `ffmpeg`, Python 3 với `Pillow`, `numpy`; font Inter (`/usr/share/fonts/opentype/inter/`, thiếu thì dùng DejaVu).
- Key Gemini (miễn phí ở https://aistudio.google.com): đặt vào biến môi trường **`GEMINI_API_KEY`**. Không dán key vào chat, không ghi vào file / repo.

## Dùng
```bash
python3 tools/video/clips.py search cafe          # tìm clip Mixkit theo chủ đề: cafe, office, factory, calculator, smartphone, restaurant...
cp tools/video/scripts/_mau.json tools/video/scripts/<tên>.json   # sửa kịch bản
python3 tools/video/make_video.py tools/video/scripts/<tên>.json  # dựng; thêm --fake-voice để thử bố cục khi chưa có key
```
Kịch bản mẫu đã dùng: `scripts/thue-tncn-2026.json`.

## Kịch bản JSON
- `scenes[]`: mỗi cảnh có `title` (+ `sub`), `clip` (tên Mixkit), `say` (các câu đọc), `caption` (phụ đề, cùng số câu), `card` (tuỳ chọn):
  - `rows`: các dòng "cũ → mới";  `stat`: số liệu so sánh + số lớn;  `image`: ảnh trong repo (vd. `landing/hrm/assets/man-bang-luong.webp`);  `cta`: nút kêu gọi.
- Viết số trong `say` bằng chữ ("ba mươi lăm triệu") để giọng đọc đúng; `caption` viết số bình thường.
- Cảnh càng nhiều câu thì phụ đề càng phụ thuộc vào việc cắt đúng khoảng lặng; mỗi câu nên kết thúc bằng dấu chấm.

## Dùng giọng từ công cụ khác (vd. Muse AI)
1. `python3 tools/video/make_video.py scripts/<tên>.json --voice-text` in lời đọc: dán vào công cụ tạo giọng, đọc chậm, ngắt rõ ~1 giây giữa các câu (mỗi câu cách nhau một dòng trống).
2. Tải file giọng (mp3/wav/m4a) về, rồi dựng: `python3 tools/video/make_video.py scripts/<tên>.json --audio duong/dan/giong.mp3` (một file cho cả video), hoặc `--audio-dir thu-muc/` có `s1.mp3 … s6.mp3` (mỗi cảnh một file).
3. Công cụ tự cắt từng câu theo khoảng lặng để khớp phụ đề; nếu thấy CẢNH BÁO thiếu chỗ ngắt thì tạo lại giọng với khoảng ngắt dài hơn.
Giọng ngoài Gemini chỉ dùng khi chủ dự án chọn; quy tắc "bản giao chỉ dùng Gemini" ở dưới áp dụng cho giọng tự tạo bởi công cụ.

## Hạn mức giọng (bậc miễn phí)
- Mỗi cảnh tốn **1 lượt gọi**; giọng được lưu đệm trong `cache/voice` theo nội dung, chạy lại cùng chữ không tốn lượt. Một video ~6 cảnh ≈ 6 lượt.
- Model 2.5 flash TTS giới hạn **10 lượt/ngày**; các model mới có hạn mức riêng. Công cụ tự thử lần lượt `gemini-3.1-flash-tts-preview` → `2.5-flash` → `3.8-flash`; đổi bằng `--models`. Xem hạn mức thật: https://ai.dev/rate-limit.
- Nên giữ một model cho cả video (các model đọc hơi khác nhau). Đọc kỹ điều khoản Gemini API trước khi dùng cho quảng cáo (bậc miễn phí có thể cho Google dùng dữ liệu gửi lên).

## Quy tắc giọng (chủ dự án đặt)
- Từ 19/10/2026: giọng do chủ dự án tạo bằng **Muse AI** (`--voice-text` → Muse → file giọng → `--audio`). Giọng Gemini chỉ dùng khi chủ dự án yêu cầu. `--edge` và `--fake-voice` chỉ để thử bố cục, **không dùng cho bản giao**.

## Lưu ý nội dung
- Cảnh quay Mixkit: miễn phí dùng thương mại, không cần ghi nguồn, không bán lại nguyên clip (`captions.md` liệt kê nguồn). Clip chỉ 720p nên ưu tiên cảnh cận / nền mờ.
- Số liệu luật / thuế phải đối chiếu văn bản gốc trước khi đăng; ghi vào `disclaimer`.
- `cache/` và `out/` không đưa vào git.
