# Bosskin — Claude Context

## Quy tắc làm việc (chủ dự án đặt — luôn áp dụng)

1. **Môi trường dev — toàn quyền.** Được tự commit, gộp và **push lên `main`** mà không cần hỏi.
   Database local (dev) được toàn quyền tạo / sửa / xoá dữ liệu và schema.
   Commit đứng tên `bk54anktran <ankankbk54@gmail.com>`, **không** thêm chữ ký Claude
   (`Co-Authored-By`, `Claude-Session`...). Production (khi có) vẫn phải hỏi trước.
   Push từ thư mục repo trên máy chủ dự án (D:\bosskin): git ở đó đã có token qua
   `credential.helper store --file=.git/.git-credentials` (file trong `.git`, không commit).
1b. **Nhánh làm việc `dev` (chủ dự án đặt 24/10/2026; sửa 13/11/2026).** `dev` song song với `main`, chủ dự án chạy `dev` ở máy local để thử.
   Mọi thay đổi **luôn vào `dev` trước**; muốn lên `main` thì **luôn qua `release` trước** theo quy tắc 1c (không đẩy thẳng lên `main`, không gộp nguyên `dev` vào `release` / `main`; sửa lỗi khẩn do chủ dự án yêu cầu rõ cũng vào `dev` trước, rồi cherry-pick qua `release` → `main` đúng các commit đó).
   "Triển khai trên dev" = đẩy lên nhánh `dev` (CI chạy theo `dev`), **không** redeploy Vibe Host (API / Web / Home chỉ lấy từ `main`, theo quy tắc 2b, 2c).
   Chung migration: số `V{n}` của `dev`, `release` và `main` phải nối tiếp nhau — chọn commit xong phải kiểm tra không trùng số.
1c. **Nhánh `release` (chủ dự án đặt 27/10/2026): `dev` → `release` → `main`, chọn từng chức năng.** `release` là chặng giữa `dev` và `main`. Khi chủ dự án nói "lên chức năng X", **chỉ lấy đúng chức năng X** từ `dev` sang `release`
   (chọn đúng các commit của chức năng đó — `git cherry-pick`, không merge cả `dev`), cho chủ dự án thử trên `release`, rồi mới đưa đúng các commit đó từ `release` sang `main`. Không gộp toàn bộ `dev` vào `release` / `main`.
   Chức năng lẫn commit khác (migration, l10n, tài liệu sinh tự động…): kiểm tra phụ thuộc trước khi chọn, nêu rõ cho chủ dự án những gì kéo theo; số migration `V{n}` phải nối tiếp nhau giữa các nhánh; tài liệu sinh lại (`docs/he-thong/*`) sinh lại trên nhánh đích sau khi chọn. Triển khai (quy tắc 2b, 2c) vẫn chỉ từ `main`.
2. **Tài liệu – design – code – database luôn đi cùng nhau.** Sửa một trong bốn mà ảnh hưởng
   đến cái khác thì **bắt buộc** sửa theo trong cùng đợt:
   - code đổi API/nghiệp vụ → cập nhật `docs/` (kế hoạch, đánh giá, tài liệu hệ thống `docs/he-thong/`);
   - đổi controller / quyền / schema → sinh lại `docs/he-thong/{api,csdl,quyen}.md` bằng `tools/docs/gen_he_thong.py`
     (CI chạy `--check`);
   - đổi schema → migration Flyway mới + entity/DTO + tài liệu;
   - đổi giao diện/luồng → cập nhật design, chuỗi l10n và trang trợ giúp `help/src/*.md` (chụp lại ảnh nếu màn đổi);
   - tiến độ kế hoạch → cập nhật `docs/review-2026-10/ke-hoach.html` (và bản artifact).
2b. **Triển khai (Vibe Host API / Web) chỉ làm SAU KHI CI của chính commit đó đã xanh** (Frontend build, API jar, Site checks — xem `mcp__github__actions_list`
   hoặc `api.github.com/repos/BK54anktran/bosskin/actions/runs/<id>`). Web lấy gói dựng từ CI nên redeploy khi CI còn chạy = ra bản cũ. Push → đợi CI xanh → redeploy → `wait_for_job`;
   CI đỏ thì sửa, không triển khai. Triển khai chỉ làm khi chủ dự án yêu cầu.
   Với Web chỉ cần các job `check` + `web` của Frontend build xanh — job `apk` (build Android) chỉ chạy tay, **không chặn** triển khai.
2c. **Đã có người dùng thử (từ 21/10/2026) → không triển khai bừa bãi, chỉ triển khai vào buổi tối** (từ 18:00 giờ Việt Nam trở đi, ngoài giờ mọi người đang dùng).
   Ban ngày vẫn được commit / push `main` / chờ CI xanh, nhưng **không** redeploy API / Web (kể cả khi chủ dự án nói "triển khai" lúc ban ngày: báo lại là sẽ triển khai tối nay và hẹn lịch `send_later`,
   trừ khi chủ dự án nói rõ "triển khai ngay, chấp nhận gián đoạn" cho lần đó — sự cố nghiêm trọng đang chặn người dùng cũng do chủ dự án quyết). Gộp nhiều thay đổi vào một lần triển khai tối, đừng triển khai lắt nhắt từng commit.
   Trước khi triển khai: kiểm tra CI xanh (quy tắc 2b), sao lưu DB nếu có migration phá cột (xem runbook), sau khi xong xem log khởi động + thử đăng nhập.
3. **KHÔNG BAO GIỜ tự xoá / reset dữ liệu** (kể cả DB dev): không chạy `dev\reset-db.cmd`, không DROP/TRUNCATE,
   không Flyway clean nếu chủ dự án chưa đồng ý rõ ràng trong lần đó. Migration mới chỉ cần khởi động lại backend
   (Flyway tự chạy phần thêm). Cần dữ liệu mẫu mới → thêm bằng API/script bổ sung, không xoá cái cũ.
4. **Ưu tiên dòng lệnh, không dùng điều khiển màn hình** khi có cách chạy bằng lệnh: server dev chạy qua
   `dev\runner.cmd` (xem mục "Chạy & quản lý server dev"). Chỉ dùng điều khiển máy tính khi runner chưa bật.
5. **Giới hạn sử dụng.** Mỗi đợt làm việc, kiểm tra thời điểm reset hạn mức tiếp theo.
   Khi mức dùng chạm ~99%: dừng, commit/push phần đã xong, tổng hợp tiến độ, và hẹn lịch
   tiếp tục đúng giờ reset (được tạo phiên mới nếu cần).
6. **Hỏi advisor (Opus) ở 3 thời điểm:** trước khi chốt kế hoạch, khi gặp cùng một lỗi lần thứ hai,
   và trước khi báo một việc là xong.

7. **Phiên cloud (Claude Code trên web): luôn chạy app + dữ liệu mẫu và đưa ảnh chụp màn hình làm bằng chứng.**
   - Đầu phiên: dựng môi trường chạy thử rồi **khởi động backend + frontend + dữ liệu mẫu** trước khi sửa bất kỳ vấn đề nào:
     `bash tools/mobile-audit/setup.sh` (một lần / đã nằm trong Setup script), rồi `tools/mobile-audit/run.sh up`
     (MySQL + backend :8080 + công ty mẫu "Nội thất An Phát" + Flutter web :3000; tài khoản `admin@anphat.local` / `AnPhat2026demo`).
     Sau khi sửa Dart: `tools/mobile-audit/run.sh reload`; sau khi sửa backend: dựng lại / khởi động lại backend.
   - Sửa lỗi hoặc làm tính năng liên quan tới giao diện / luồng: **tái hiện trước (chụp ảnh "trước"), sửa, rồi chụp ảnh "sau"** trên app thật
     (`tools/mobile-audit/shot_flow.py` hoặc `shot.js`; cỡ điện thoại 390×844 và/hoặc desktop) và **gửi ảnh cho chủ dự án** (`SendUserFile`)
     trước khi báo xong. Lỗi chỉ ở backend / API: chụp màn hình nơi lỗi hiện ra, kèm đầu ra lệnh gọi API trước / sau nếu cần.
   - Không có ảnh bằng chứng thì không được báo "đã sửa xong". Không chạy được app (thiếu Docker, lỗi dựng…) thì nói rõ lý do, không giả lập kết quả,
     và nêu việc còn chưa kiểm chứng.
   - Ảnh chụp thử / ảnh "trước" / ảnh lỗi để trong `/tmp` hoặc thư mục scratchpad, **không commit**.
   - **Lưu ảnh làm tư liệu (chủ dự án đặt 23/10/2026):** ảnh "sau khi sửa" đã được chủ dự án duyệt (desktop + điện thoại) của mỗi tính năng / thay đổi giao diện phải **giữ lại** để dựng tài liệu, trợ giúp, video:
     `python3 tools/docs/luu_anh.py <chu-de> "<màn hình>" "<mô tả>" <ảnh.png>...` → nén webp vào `docs/hinh-anh/<yyyy-mm-dd>-<chu-de>/` và thêm dòng vào mục lục `docs/hinh-anh/README.md`;
     commit cùng đợt với thay đổi. Chỉ lưu ảnh app thật đã xem lại, không lưu ảnh lỗi bố cục, ảnh trùng, ảnh có dữ liệu thật của khách (dùng công ty mẫu). Đây là tư liệu nguồn, không phải ảnh trợ giúp:
     ảnh trong `help/img` vẫn do `help/tools/capture.py` chụp theo quy tắc 2.
   - **Luôn chụp cả hai cỡ: desktop 1280×800 và điện thoại 390×844**, gửi cả hai cho chủ dự án. Công cụ: `tools/mobile-audit/flow.js`
     (`NODE_PATH=$(npm root -g) SIZE=390x844 OUT=/tmp/shots node tools/mobile-audit/flow.js goto:/payroll "Bậc lương" "Thêm bậc lương" shot:m1`;
     đổi `SIZE=1280x800` cho desktop; bước `goto:` điều hướng trong app — đừng tải lại trang, hay mất phiên và về màn đăng nhập).
   - **Đăng nhập Flutter web chập chờn (đã gặp 22/10/2026) — nguyên nhân + cách tránh:** `page.fill()` ngay sau khi tải làm ô mật khẩu trống (màn đăng nhập hiện lại,
     email có chữ nhưng mật khẩu không) vì Flutter chỉ nhận chữ khi ô được focus và nhận phím thật. Luôn đăng nhập bằng *bấm ô → gõ từng phím* (`keyboard.type`),
     chờ ô `input[type=password]` xuất hiện, kiểm tra đã rời màn đăng nhập, không thì thử lại — `tools/mobile-audit/flow.js` đã làm sẵn, **dùng nó, đừng viết script chụp mới**.
     `page.goto(url)` / tải lại trang giữa chừng cũng hay về màn đăng nhập: điều hướng bằng bước `goto:` (pushState) trong cùng một phiên trình duyệt.
     Backend khởi động chậm: đợi `/actuator/health` = 200 và web `:3000` = 200 rồi mới chụp (`run.sh up` đã chờ).
   - **Phiên cloud có biến `DB_HOST` / `DB_USERNAME` / `DB_PASSWORD` (MySQL ngoài) — đã gặp 22/10/2026:** `application.yml` đọc `DB_USERNAME` / `DB_PASSWORD` từ môi trường nên chúng ghi đè tài khoản local `bosskin`;
     backend báo `Access denied for user 'user_…'` khi Flyway kết nối, không lên được, seed lỗi `Connection refused`. `run.sh up` đã đặt `DB_USERNAME=bosskin DB_PASSWORD=bosskin123` riêng cho tiến trình backend
     (chỉ trỏ MySQL local `/tmp/my8.sock`, không đụng MySQL ngoài). Chạy backend tay thì phải tự đặt hai biến đó; thấy `Access denied` → kiểm tra `env | grep ^DB_` trước. MySQL ngoài từ cloud có thể không tới được
     (hết thời gian chờ TCP — do Network access / firewall), không tự thử cách khác. Việc này không liên quan `docker`/Testcontainers (test tự dựng MySQL riêng).
   - **Quy trình khi sửa (chủ dự án đặt 22/10/2026):** sửa **giao diện** → dựng ảnh thay đổi (ảnh minh hoạ hoặc app thật) gửi chủ dự án xem TRƯỚC, **chỉ làm khi chủ dự án đồng ý**, không commit / push trước khi họ duyệt ảnh;
     sửa **backend** → làm luôn rồi đưa kết quả. Cuối cùng luôn có **ảnh app thật sau khi sửa** (desktop + điện thoại) và, nếu là backend, **bằng chứng cụ thể** (test đạt, số liệu / đầu ra lệnh gọi API, dòng DB trước / sau).
   - **Tự xem lại từng ảnh trước khi gửi** (dùng `Read` mở ảnh), đối chiếu với yêu cầu: có đúng chỗ được yêu cầu không, có chữ cắt / tràn / xuống dòng lẻ,
     nút mồ côi, thừa khoảng trắng không. Thấy lỗi bố cục thì sửa rồi chụp lại, **không gửi ảnh còn lỗi rồi mới chờ chủ dự án chê**.
8. **Giao diện: làm đúng và gọn, không tự thêm.**
   - Chỉ làm đúng thứ được yêu cầu. **Không tự thêm** ghi chú, gợi ý (`helperText`), chú thích, tooltip, biểu ngữ, nút phụ hay chữ giải thích
     vào màn hình khi chủ dự án không đòi; giải thích nghiệp vụ để ở trang trợ giúp / tài liệu. Cần thêm thì hỏi trước.
   - Cụm lựa chọn ít mục (2–4: loại tính lương, trạng thái…) xếp **một hàng** bằng `SegmentedButton` / `AppDropdown`, không dùng nhiều `RadioListTile`
     trong `Wrap` (mục cuối rớt dòng lẻ). Bố cục phải gọn ở cả 390 px lẫn desktop; không đặt chiều rộng cố định cho từng mục.
   - Dùng lại widget có sẵn (mục "Component & Widget"), không tự dựng kiểu mới khi đã có; xem màn tương tự trong app để giữ cùng phong cách.
   - Đổi thứ gì thì xoá luôn phần thừa đi kèm (khoá l10n, biến, import không còn dùng) — rồi sinh lại l10n bằng `flutter gen-l10n` nếu sửa `.arb`.
9. **Web trước, APK/app di động để sau (chủ dự án đặt 07/11/2026).** Hiện chỉ làm và kiểm tra bản **web**. Không build / sửa / kiểm tra APK Android, không làm đóng gói app di động
   (workflow job `apk`, ký khoá, `android/`, `file_picker`/`share_plus` bản di động…) trừ khi chủ dự án **nói rõ đến "app"** (APK / Android / iOS / app di động) trong lần đó.
   Áp cho cả các app mới của hệ sinh thái (Bán hàng, Kho, Kế toán…): chỉ web. Thay đổi chạm code dùng chung vẫn phải giữ cho bản di động còn biên dịch được (không xoá nhánh `_io`/`_stub`), nhưng không cần dựng APK để kiểm.

10. **Trả lời ngắn gọn, tiết kiệm token (chủ dự án đặt 17/11/2026).** Mỗi phiên luôn áp dụng skill `caveman` (`.claude/skills/caveman`) mà không cần gõ `/caveman`: câu trả lời trong chat vào thẳng việc, bỏ lời chào / nhắc lại / lời kết, vẫn dùng tiếng Việt. Vẫn viết đầy đủ khi: cảnh báo bảo mật, việc không hoàn tác được (xin xác nhận bằng câu đủ ý), báo kết quả cuối việc (ảnh bằng chứng + số liệu theo quy tắc 7), câu hỏi / lựa chọn cho chủ dự án, và mọi thứ ghi ra ngoài chat (commit, code, tài liệu). Chủ dự án nói "stop caveman" hoặc "normal mode" thì tắt.

11. **Dùng Graphify để tìm hiểu cấu trúc code ở phiên mới (chủ dự án đặt 20/11/2026).** Repo `BK54anktran/bosskin` đã được lập chỉ mục (MCP `Graphify`, công cụ `graphify_*` / `query_graph`; gói Free, đồ thị < 25.000 nút). Đầu phiên gọi `list_repositories` xem `queryable: true`, rồi **ưu tiên Graphify hơn `grep` / đọc nhiều file** cho: định nghĩa (`graphify_find`), nơi gọi (`graphify_callers`), phạm vi ảnh hưởng trước khi sửa hàm dùng chung như công thức lương, phân quyền, `CompanyFeatures` (`graphify_impact`), quan hệ giữa file / vi phạm "lõi không import `hrm`" (`graphify_file_neighbors`), câu hỏi "chỗ nào xử lý X" (`query_graph`).
   Giới hạn — vẫn dùng tìm kiếm văn bản / đọc file khi: (1) so `commitSha` trong kết quả với `git rev-parse origin/main`, lệch thì coi là cũ (chỉ mục chỉ có code đã push lên `main`; việc đang làm ở `dev` hay máy này phải đọc file); (2) tìm chuỗi, cấu hình, migration SQL, tài liệu, l10n (không được lập chỉ mục); (3) test và màn hình Flutter — **đã bỏ khỏi chỉ mục** trong `.graphifyignore` (`backend/*/src/test`, `apps/hrm/test`, `apps/hrm/lib/presentation/screens`, tệp dịch sinh tự động, `docs/`, `help/`, `landing/`, `tools/`), nên `graphify_tests_for` không dùng được; (4) việc quan trọng thì đọc code thật xác nhận, vì một số cạnh "ai gọi ai" là suy đoán (độ tin cậy ~0,85). Chưa `queryable` hoặc lỗi thì làm như thường, không chờ.
   Sửa `.graphifyignore` thì vẫn phải qua `dev` → `release` → `main`; đồ thị phải giữ < 25.000 nút (số nút xem ở `graph_stats` hoặc trang Graphify), thêm code lớn mà vượt thì bỏ thêm thư mục. **Không dùng `remember` để lưu mật khẩu, token hay dữ liệu khách**; không ghi bí mật vào `CLAUDE.md` (repo GitHub là private nhưng file này được nạp vào mọi phiên / công cụ).

12. **Skill giao diện Flutter (chủ dự án đặt 20/11/2026).** Khi tạo / sửa màn hình, form, hộp thoại, thẻ, bảng ở `apps/hrm/lib/presentation` hoặc `packages/bosskin_core/lib/presentation`, nạp skill `bosskin-ui` (`.claude/skills/bosskin-ui`): bản gọn các quy tắc 1b, 1c, 3, 7, 8 + checklist trước khi báo xong. Quy tắc gốc vẫn ở đây; skill chỉ là lời nhắc, CI mới là chốt chặn.

## Chạy & quản lý server dev (khi chủ dự án yêu cầu)
- Script ở `dev/` (Windows PowerShell): `dev\start.cmd [backend|frontend]`, `dev\status.cmd`, `dev\stop.cmd [-Force]`,
  `dev\reset-db.cmd` (xoá sạch DB dev, migrate lại, tạo system admin từ `BOOTSTRAP_SYSADMIN_*` trong `backend/.env`),
  `dev\seed-th.cmd` (công ty mẫu "TH company": 4 phòng ban, 8 NV có tài khoản, 4 vai trò, 7 ca gồm ca đêm, ca gãy và
  ca linh hoạt, phân ca 9–10/2026, mẫu xoay ca + phân ca xoay tháng 11 cho 2 công nhân (bỏ qua ngày lễ), lịch "Xưởng: T7 làm sáng" (`FFFFFHO`)
  cho Xưởng sản xuất, quản lý trực tiếp (GĐ → NS/KTT/QĐ, KTT → KTV, QĐ → 3 công nhân) + mốc tương lai 01/12/2026
  (Nam lên quản đốc), 8 hợp đồng (Mai hết hạn 31/10 → cần gia hạn, HĐ mới nháp; phụ lục tăng lương Tài 16/09, Nam 01/12),
  MST + sổ BHXH cho 8 NV, 4 người phụ thuộc (2 con GĐ, mẹ QĐ hết giảm trừ từ 09/2026, con Tài chờ MST), vai trò Nhân sự xem đủ dữ liệu nhạy cảm,
  4 loại phép, công đã duyệt
  01/09–07/10, đơn chờ duyệt (sửa giờ, nghỉ phép, đổi ca), bảng lương nháp tháng 9; log `dev/logs/seed-th.log`).
  Sửa nghiệp vụ/API mà seed hỏng → sửa `dev/seed-th.ps1` cùng lúc (quy tắc 2).
- Cách chạy: chủ dự án bật `dev\runner.cmd` một lần (để cửa sổ mở). Claude ghi tên lệnh vào
  `dev/run/requests/<id>.req` (start, start-backend, start-frontend, stop, stop-backend, stop-frontend,
  restart-backend, restart-frontend, status, seed-th, start-landing, stop-landing — hai lệnh landing cần bật lại runner
  mới có; `start` đã gồm trang giới thiệu), đọc kết quả ở `dev/run/results/<id>.txt` và log ở `dev/logs/`.
  Runner còn sống nếu `dev/run/runner.alive` được cập nhật trong vài giây. Runner KHÔNG có lệnh reset-db.
- Runner chưa bật: nhờ chủ dự án bật; chỉ khi họ đồng ý mới dùng điều khiển máy tính (double-click `.cmd` trong File Explorer).
  Kiểm tra trang bằng built-in browser (`http://localhost:3000`).
  Backend cổng 8080 (đọc `backend/.env`, cần MySQL localhost:3306), frontend web cổng 3000 (từ 13/11/2026 `dev\start` chạy bản `--release`: mở nhanh, không hot reload, sửa Dart thì dừng + bật lại frontend, dựng lần đầu 3–6 phút).
- Claude khởi động bằng cách chạy `dev\start.cmd` trên máy Windows của chủ dự án (điều khiển máy tính),
  theo dõi qua `dev/logs/*.log` (đọc được từ thư mục repo), báo URL khi sẵn sàng, tự xử lý lỗi khởi động
  (đọc log → sửa code/config → khởi động lại), và dừng bằng `dev\stop.cmd` khi xong hoặc khi được yêu cầu.
- **Jar lắp ráp cũ (phát hiện 16/11/2026):** `mvn package` KHÔNG dựng lại `backend/app/target/bosskin-1.0.0.jar` khi chỉ core / hrm đổi (module app không có mã nguồn, jar cũ coi như còn mới → md5 giữ nguyên, backend chạy bản cũ, endpoint mới trả 404 rỗng). `dev/start.ps1` nay xoá jar này trước khi đóng gói; chạy tay thì dùng `mvn -DskipTests clean package -pl app -am` hoặc xoá jar trước.
- Trước khi khởi động lại sau khi sửa code backend: `dev\stop.cmd backend` rồi `dev\start.cmd backend`.
  Frontend chạy nền nên không có hot reload: sửa Dart xong thì `dev\stop.cmd frontend` rồi `dev\start.cmd frontend`.

## Stack
- **Frontend**: Flutter (Dart) — Riverpod + GoRouter + Dio
- **Backend**: Spring Boot 4.1 (Spring Framework 7, Hibernate 7, Jackson 3, Flyway 12) + Java 17 — JPA + JWT (jjwt + Gson) + Flyway + MySQL 8.0
  Bản thư viện ghim để vá lỗ hổng (Trivy 21/11/2026): Boot 4.1.3 (`backend/pom.xml`), `opentelemetry.version` 1.67.0, Guava 33.7.2 (`dependencyManagement`), `firebase-admin` 9.12.0, `poi-ooxml` 5.4.1. Nâng Boot / thư viện thì chạy lại quét Trivy. Dockerfile: `nginx:1.30-alpine` + `apk upgrade --no-cache` sau FROM (web), `apk upgrade` sau FROM (API).
  **Lưu ý Boot 4 / Jackson 3 / Hibernate 7 (21/11/2026):** (1) JSON dùng `tools.jackson.*` (trừ annotation vẫn `com.fasterxml.jackson.annotation`); mã ngoài tầng HTTP dùng `com.bosskin.util.AppJson.MAPPER`, tầng HTTP dùng mapper của Spring — cả hai tắt `DETECT_PARAMETER_NAMES` (`spring.jackson.mapper.detect-parameter-names=false`) vì DTO Lombok có cả constructor rỗng lẫn đủ tham số và dùng setter để biết trường nào được gửi (VD `EmployeeDTO.UpdateRequest.managerId`); đừng tạo `new ObjectMapper()` riêng. (2) JPQL: điều kiện `(x.y IS NULL OR x.y.id = :id)` và `LEFT JOIN` + `e.dept.id` làm Hibernate 7 join ngầm loại dòng NULL — dùng `LEFT JOIN x.y a` rồi `a IS NULL OR a.id = :id`; UPDATE/DELETE hàng loạt trên thực thể tự tham chiếu (cha–con) dùng native query. (3) `@Where` → `@SQLRestriction`; `HttpStatus.PAYLOAD_TOO_LARGE` → `CONTENT_TOO_LARGE`. (4) Test: `@MockBean` → `@MockitoBean`, `AutoConfigureMockMvc` ở `org.springframework.boot.webmvc.test.autoconfigure`, Testcontainers 2 (`testcontainers-mysql`).
- **Infra**: `docker-compose.yml` ở root (api + web cho Vibe Host / VPS, CSDL ngoài); AWS dạng file ở `infra/aws/`.
  Bản web đọc địa chỉ API lúc chạy: biến `API_HOST` của container Nginx → `env.js` → `window.BOSSKIN_API_HOST` (`core/config/runtime_host*.dart`).

## Cấu trúc thư mục
Phần FE dùng chung đã tách ra gói `packages/bosskin_core/` (07/11/2026, giai đoạn 1 của `docs/thiet-ke/he-sinh-thai.md`): `core/{config,constants,localization,map,navigation,theme}`,
`core/utils` (error, dialog, text, locale, time_input, company_*, file_*, maps_link, permission_labels…), `data/services` (api, auth, company_feature, device, notification, profile, department, position),
`data/models` (app_user, role, department*), `data/repositories` (upload, geo, notification, company_setting), một số widget chung và **toàn bộ `l10n/`** (arb + `AppLocalizations`; `flutter gen-l10n` chạy trong gói; từ 07/11/2026 lõi chỉ giữ chuỗi dùng chung và sinh `CoreLocalizations`, chuỗi nhân sự ở `apps/hrm/l10n_src/hrm_*.arb` → `python3 tools/l10n/merge_arb.py` gộp thành `apps/hrm/lib/l10n/app_*.arb` (sinh ra, đừng sửa tay) → `flutter gen-l10n` trong `apps/hrm` sinh `AppLocalizations`; mã lỗi nhân sự ở `apps/hrm/lib/core/utils/hrm_error_messages.dart`, đăng ký bằng `registerErrorMessages`).
Import trong app: `package:bosskin_core/<đường dẫn cũ trong lib>`. **Chuỗi giao diện của app mới (Kho, Bán hàng…):** chuỗi dùng chung (đăng nhập, lỗi chung, khung màn hình) ở `packages/bosskin_core/lib/l10n`; chuỗi riêng của app đặt trong `.arb` của CHÍNH app đó (`apps/<app>/l10n.yaml` + `lib/l10n/app_vi|en.arb`, `flutter gen-l10n` chạy trong app, thêm delegate của app vào `localizationsDelegates`) — không thêm chuỗi của app mới vào `.arb` của gói chung (gói kéo theo mọi app, build / CI chậm đi). Mã lỗi riêng của app: đăng ký bảng dịch vi / en vào `error_utils` của gói chung, như `check_error_keys.py` đòi. File mới dùng chung nhiều app → vào gói; đặc thù nhân sự → ở `apps/hrm/lib`. Gói **không được** import ngược `apps/hrm/` (CI analyze từng gói).
Chuỗi l10n, `error_utils.dart`, `company_feature_utils.dart` nay nằm ở `packages/bosskin_core/lib/…` (các script `tools/ci/check_*.py` đã trỏ theo).
Backend là Maven nhiều module (`backend/pom.xml` là gốc): **`backend/core`** (thư viện dùng chung), **`backend/hrm`** (nhân sự; main class `BosskinApplication` + cấu hình + migration nằm ở đây), **`backend/warehouse-contract`** (jar nhỏ: `WarehouseFeatureModule` + chuỗi chữ / Excel của Kho, cả `app` và `warehouse` cùng phụ thuộc) và **`backend/warehouse`** (module Kho đầy đủ, tự chạy được như hrm: `WarehouseApplication` cổng 8081, migration `V107__warehouse.sql`, Flyway bảng lịch sử riêng `flyway_schema_history_warehouse`; app Flutter `apps/warehouse`; thiết kế `docs/thiet-ke/warehouse.md` mục 11; chạy nhanh `tools/warehouse/run.sh up` hoặc `dev\warehouse.cmd`, nhánh `warehouse-dev`) và **`backend/app`** (chỉ lắp ráp: không có mã nguồn, phụ thuộc `hrm` + `warehouse-contract` (không gồm `backend/warehouse`, chạy riêng), đóng gói MỘT jar chạy được `app/target/bosskin-1.0.0.jar` — CI / Docker / Vibe Host dùng jar này; thêm module mới = thêm dependency ở `app/pom.xml`).
Cả hai dùng chung gói `com.bosskin.*` (Spring quét thấy bean / entity / repository của lõi). `core` **không được** import `hrm` (Maven không cho biên dịch). Lõi hiện gồm (07/11/2026, bước 2 của `docs/thiet-ke/he-sinh-thai.md`, 98 file):
entity + repository của danh tính (`User`, `Company`, `Department`, `Position`, `Role`, `Permission`, phạm vi phòng ban, `SystemAdmin`, phiên, FCM, hộp thư), (`Employee` + `SalaryGrade` + `EmployeeRepository` đã sang `backend/hrm` ngày 07/11/2026; lõi chỉ giữ `users.employee_id` / `departments.manager_id` dạng số và hỏi nhân sự qua `AccountDirectory` / `DepartmentMembers` — hrm tra nhân viên của tài khoản bằng `UserEmployees.of(user)`),
`security/*`, `config/*`, `audit/*`, `i18n/*`, `util/*` (Excel chung…), `service/{mail,notify}`, `PushService` / `FcmService` / `NotificationInboxService` / `TwoFactorService` / `DeptScopeService` / `PermissionConsistencyService` / `S3Service`, `core/*` (`CompanyFeatures`, `FeatureRoutes`… — **đang chứa danh mục tính năng của nhân sự**, sẽ chuyển thành đăng ký theo từng module).
Bước 2b (07/11/2026) đã chuyển thêm vào lõi: `AuthService`, `CompanyService`, `RoleService`, `DepartmentService`, `SystemAdminService`, `PositionExcelService`, `GrantGuard`, `AccountGuard` và controller đăng nhập / công ty / vai trò / người dùng / phòng ban / chức vụ / thông báo / 2FA / system admin (+ DTO, `CompanyIdentity`, `PasswordPolicy`, `CompanyCurrency`). Lõi gọi sang nhân sự **chỉ qua điểm mở rộng** (interface trong `core/`, module nhân sự cài là bean): `CompanyCreatedHook` (dữ liệu mặc định khi lập công ty — `DocumentService` cấp 6 loại tài liệu), `PositionUsage` (chức vụ đang được dùng thì không xoá — `JobHistoryPositionUsage`). Cần thêm điều kiện từ module khác → thêm interface ở lõi, đừng import ngược. **Cài đặt nhân sự trên bảng dùng chung (07/11/2026, P4):** cột nhân sự của `companies` / `departments` / `users` không còn ở thực thể lõi mà ở `HrmCompanySettings` / `HrmDepartmentSettings` / `HrmUserPrefs` (hrm, cùng bảng, chỉ map cột của hrm; lõi tạo dòng nên MỌI cột đó phải có DEFAULT trong CSDL khớp Java — kiểm `tools/ops/check_db_defaults.py` khi thêm cột). Đọc cài đặt công ty: `HrmCompany.of(company).getXxx()`, cờ hiệu lực `HrmCompany.kpiActive(company)`, ghi `HrmCompany.update(company, s -> s.setXxx(...))`. Lõi hỏi nhân sự qua điểm mở rộng `AccountDirectory`, `DepartmentMembers`, `DepartmentExtension`, `CompanySwitches`, `CompanyResponseExtras`.
**Tính năng / đường dẫn / quy tắc quyền theo module (07/11/2026, bước 2c):** lõi chỉ gộp — mỗi module cài `core/FeatureModule` (ServiceLoader, đăng ký ở `META-INF/services/com.bosskin.core.FeatureModule`; nhân sự: `hrm/HrmFeatureModule`) khai báo tính năng, bảng đường dẫn → tính năng, quy tắc mã quyền → tính năng, luật bật / tắt riêng và tương thích gói cũ; `CompanyFeatures` / `FeatureRoutes` chỉ gộp các module tìm thấy (nạp lười, tránh vòng khởi tạo). Module mới (bán hàng, kho…) = một lớp `FeatureModule` + một dòng đăng ký, không sửa lõi. **Chặn module tắt theo kiểu mặc định từ chối (07/11/2026, theo đánh giá advisor):** mỗi module phải khai báo `apiPrefixes()` (mẫu Ant, vd. `/api/v1/warehouse/**`) và `permissionPrefixes()` (vd. `WAREHOUSE_`); công ty chưa bật module → `FeatureRouteInterceptor` trả 403 `error.company.module_disabled` cho mọi đường dẫn khớp và `User.getPermissions()` bỏ mọi quyền có tiền tố đó (cả đăng nhập thay `SysAdminImpersonateUser`), KHÔNG phụ thuộc việc đã khai báo tính năng / `routes()` hay chưa. Tiền tố không được giao nhau giữa các module (`CompanyFeatures.checkModulePrefixes()`, test `WarehouseFeatureModuleTest`). Module mới không khai báo tiền tố = không được chặn gì ở backend. **Chuỗi chữ riêng của module:** module khai báo `messageBundles()` (vd. `messages-warehouse` → `messages-warehouse_vi/en.properties` trong jar module, khoá có tiền tố riêng `warehouse.*`) và `excelBundles()`; `AppText` / `ExcelI18nConfig` nạp thêm sau bộ chung `messages` / `excel` — đừng thêm khoá của module mới vào file chung ở `hrm`, và không đặt trùng tên bộ chuỗi giữa hai jar (chỉ một bên được đọc). `CompanyModules` (gói cũ V24) nay ở `hrm`. Hằng mã tính năng nhân sự còn ở `CompanyFeatures` vì `Company` / `User` (entity lõi) còn công tắc cũ của nhân sự.
Việc tách HRM khỏi lõi gần xong (08/11/2026): `Employee` / `SalaryGrade` đã ở `hrm`, `RetentionService` + `CompanyPurgeService` + `DocumentStorageService` đã xuống lõi (hrm đăng ký phần dọn của mình qua `CompanyPurgeHook`). Còn lại trong lõi chỉ là khái niệm chung "người của tài khoản" (`users.employee_id`, `employeeCount`) và hằng mã tính năng nhân sự ở `CompanyFeatures` — số đo hiện tại do `tools/ci/check_core_purity.py` báo (39 file / 184 dòng, không cần đưa về 0). **Hai thực thể một bảng:** cột nhân sự của `companies` / `departments` / `users` nằm ở `Hrm*Settings` / `HrmUserPrefs` (cùng bảng, không giao cột). Lõi chưa có test riêng (`backend/core/src/test` trống): test thuần của lõi đang ở `hrm/src/test`, chuyển dần. Lõi + Kho không tự khởi động được nếu thiếu hrm vì `AccountDirectory`, `DepartmentMembers`, `DepartmentExtension` là bean bắt buộc do hrm cài.
**Hạ tầng dùng chung đã ở lõi (07/11/2026, đánh giá advisor mục 5):** khung Excel chung (`UniversalExcelService`, `UniversalExcelController` `/api/v1/excel/**`, `ExcelHistory*`, `ExcelModulePermissions`, `ExcelEntityDescriptor` + các tiện ích `util/Excel*`), tải tệp (`UploadController`), `SensitiveData`, tự đổi mật khẩu (`AccountService` + `AccountController` `PATCH /api/v1/profile/password` — giữ đúng đường dẫn vì `JwtAuthFilter` chỉ cho tài khoản bị ép đổi mật khẩu gọi đường dẫn này; FE `ForceChangePasswordScreen` + `isStrongPassword` nằm ở `packages/bosskin_core`, mỗi app tự đăng ký route `/change-password` + chuyển hướng khi `AuthService.mustChangePassword`), khu vực & tiền tệ (`RegionalSettingService` + `GET|PUT /api/v1/company/regional`, cần `COMPANY_SETTING_MANAGE` để ghi; màn Cài đặt công ty của nhân sự vẫn ghi qua `/company-settings` nhưng đi qua cùng service).
Module khai báo loại dữ liệu Excel của mình bằng `FeatureModule.excelTypes()` (`ExcelType`: mã loại, quyền xuất, quyền nhập, tính năng, công tắc riêng của công ty; bảng của nhân sự ở `HrmFeatureModule.excelTypes()`) — `ExcelModulePermissions` chỉ gộp; loại chưa khai báo = không ai xuất / nhập được. Descriptor của module là bean `ExcelEntityDescriptor` (lõi tự nhận qua `List<ExcelEntityDescriptor<?>>`). Định dạng nhập khác .xlsx (JSON gói AI) đi qua điểm mở rộng `ExcelAltImport` (bean do module cài; `AiPackImportService`).
**Danh sách từng được gắn cứng ở lõi, nay do module khai báo (07/11/2026):** quyền cấp sẵn cho vai trò mặc định "Nhân viên" (`defaultEmployeePermissions()`, kèm `defaultSelfOnlyViewPermissions()` = quyền `*_VIEW` chỉ có phạm vi "chỉ mình tôi"), quyền miễn "phải có Xem" (`noViewRequiredPermissions()`), loại thông báo có công tắc (`notificationCategories()`). Module mới cần quyền mặc định / loại thông báo → khai báo ở `FeatureModule` của mình, không sửa `CompanyService` / `PermissionConsistencyService` / `User`.
**Tách HRM khỏi lõi (mục tiêu 07/11/2026; kế hoạch `docs/thiet-ke/tach-hrm.md`):** `tools/ci/check_core_purity.py` đếm dòng chứa khái niệm nhân sự trong `backend/core` + `packages/bosskin_core` và so với `tools/ci/core_purity_baseline.json` — file mới dính nhân sự hoặc file cũ dính thêm là LỖI (CI api-jar + frontend-build); giảm thì chạy `--update`. Đích: 0 dòng. Phần mới dùng chung nhiều module vào lõi KHÔNG được nhắc tới nhân viên / lương / chấm công / ca / hợp đồng…; cần thì thêm điểm mở rộng ở lõi, module nhân sự cài.
**Cổng Excel chung theo module (07/11/2026):** `/api/v1/excel/**` không còn là dòng trong bảng đường dẫn của nhân sự; `FeatureRouteInterceptor` cho qua khi `CompanyFeatures.excelAccessible` — công ty có ÍT NHẤT MỘT module đang bật khai báo `excelTypes()` mà cổng riêng `FeatureModule.excelGateFeature()` (nhân sự: `DATA_EXCEL`) còn bật hoặc không có; nếu không → 403 `error.company.feature_disabled` (hành vi cũ giữ nguyên với công ty chỉ dùng nhân sự; công ty chỉ dùng Kho không mất Excel khi tắt `DATA_EXCEL`). Test `ExcelGateTest`. `CompanySettingService` + `CompanySettingDTO` (cài đặt riêng của nhân sự) vẫn ở `hrm`.
File mới dùng chung nhiều module → `backend/core`; đặc thù nhân sự → `backend/hrm`. Tài nguyên (`application.yml`, `messages_*.properties`, migration Flyway) vẫn nằm ở `hrm` (một bộ migration chung). Test của nhân sự vẫn ở `hrm`; `hrm` phát hành **test-jar** (`support/IntegrationTest`, `Fixture`, `Api`…) nên module khác (kho, bán hàng…) viết integration test trên cùng nền — thêm `bosskin-hrm` (jar + test-jar) và các phụ thuộc Testcontainers ở phạm vi test vào `pom.xml` của module (mẫu: `backend/warehouse/pom.xml`, test `WarehouseModuleGateTest`). Chưa chạy được khi thiếu Docker → chạy ở CI.
```
apps/hrm/lib/
  data/models/              # Dart model classes (fromJson)
  data/repositories/        # Dio HTTP calls
  core/utils/               # Hàm dùng chung (format, error, dialog, ...)
  presentation/
    widgets/                # Shared widgets dùng lại nhiều màn hình
    screens/                # UI screens theo module
backend/hrm/src/main/java/com/bosskin/
  entity/<nhóm>/            # JPA entities (kế thừa BaseEntity); <nhóm> trùng tên package con của service/
  dto/<nhóm>/               # Request/Response DTOs (PageResponse dùng chung ở gốc dto/)
  service/                  # Business logic; chỉ còn CompanySettingService ở gốc, còn lại nằm ở package con:
    attendance/ timeclock/ shift/ leave/ employee/ payroll/ contract/ kpi/ dashboard/ report/ workflow/
    calendar/ location/ ops/ document/ approval/   (lịch làm việc + ngày lễ; địa điểm / bản đồ / IP; giám sát + nhật ký; tài liệu + kho tệp; duyệt của quản lý)
    descriptor/ connector/  # (có từ trước) descriptor Excel chung, connector máy chấm công
  controller/<nhóm>/        # REST controllers (@RequestMapping /api/v1/...)
  repository/<nhóm>/        # Spring Data JPA repos
  security/                 # JWT + UserDetails
backend/hrm/src/main/resources/db/migration/
  V{n}__description.sql     # Flyway migrations — luôn tăng số version
apps/hrm/lib/l10n/
  app_vi.arb                # Chuỗi tiếng Việt
  app_en.arb                # Chuỗi tiếng Anh
```

## Auth & Roles
- JWT Bearer token
- Không còn vai trò cố định: vai trò theo công ty = tập mã quyền + phạm vi phòng ban (tạo công ty sinh sẵn "Admin" và "Nhân viên").
  Quyền trực tiếp của user ghi đè quyền vai trò theo module. Chi tiết: `docs/he-thong/phan-quyen.md`, danh mục `docs/he-thong/quyen.md`.
- Controller dùng `@AuthenticationPrincipal User user` để lấy user hiện tại
- **Nhóm quyền (`permissions.module`)**: `PermissionConsistencyService` lấy mã `*_VIEW` của nhóm làm "quyền xem" và tự thêm nó khi vai trò có bất kỳ quyền khác trong nhóm. Quyền `*_VIEW` độc lập (vd. `AUDIT_VIEW`) phải ở **nhóm riêng**, đừng gộp vào nhóm của quyền khác; nhóm mới → thêm nhãn ở `permissionModuleLabel` (`permission_labels.dart`).
- 2FA (TOTP, V11): `core/Totp`, `service/TwoFactorService`. Login trả `twoFactor` = `REQUIRED` | `SETUP_REQUIRED` + `challengeToken`
  (JWT type `2FA`, 5 phút) thay cho access token → `/api/v1/auth/2fa/{verify,setup,enable}` (system admin: `/admin/auth/2fa/...`).
  System admin luôn bắt buộc (`REQUIRE_SYSADMIN_2FA`, test tắt); admin công ty tuỳ chọn, system admin bật buộc theo công ty
  (`companies.require_admin_2fa`, áp cho user có `ROLE_MANAGE`). FE: `TwoFactorChallenge` → `TwoFactorScreen`; Hồ sơ có `TwoFactorCard`;
  gỡ 2FA cho NV ở tab Người dùng (`DELETE /users/{id}/2fa`, không hiện nút cho chính mình — tự tắt ở Hồ sơ).
  Tài khoản không gắn nhân viên (admin công ty): Hồ sơ chỉ hiện phần Tài khoản (2FA + đổi mật khẩu), không gọi `/profile`.
- Quản lý system admin: `/admin/system-admins` (danh sách, tạo — mật khẩu 16 ký tự sinh tự động trả một lần, khoá/mở,
  đặt lại mật khẩu, gỡ 2FA; không thao tác lên chính mình, luôn còn ≥ 1 admin hoạt động; nhật ký `SYSADMIN_*`).
  FE tab "Quản trị viên" (`screens/admin/system_admins_tab.dart`).

---

## Quy tắc bắt buộc — Frontend

### 1. Component & Widget
- **Bắt buộc dùng lại** shared widget có sẵn trong `presentation/widgets/` trước khi tự viết:
  - `PermissionGuard` — ẩn/hiện theo quyền
  - `AppDropdown` — dropdown chuẩn
  - `SearchTextField` — ô tìm kiếm
  - `PaginationBar` — phân trang
  - `StatusBadge` — chip trạng thái
  - `EmptyState` — màn hình rỗng
  - `DepartmentPickerField` — chọn phòng ban
  - `FormColumn` / `FormSpacing` — cột ô nhập tự chèn khoảng cách chuẩn (xem mục 1b)
- Nếu logic UI lặp lại ≥ 2 màn hình → tách thành widget mới trong `presentation/widgets/`
- Không viết widget local bên trong file screen nếu widget đó có thể tái sử dụng

### 1b. Khoảng cách trong form — BẮT BUỘC (chủ dự án đặt 18/11/2026, sau khi ô nhập dính sát đường kẻ ở form nhân viên và hộp "Sửa công ty")
- Ô nhập viền có nhãn nổi: nhãn nhô lên trên khung ~8 px, chữ phụ (`helperText`) nằm dưới khung. Vì vậy **khoảng cách giữa hai ô nhập liên tiếp, hoặc giữa tiêu đề / đường kẻ / chữ mô tả và ô nhập đứng ngay dưới, phải ≥ 12 px** (chuẩn `FormSpacing.field` = 16). Giữa hai mục của form: `FormSpacing.section` (28).
- Dựng form / hộp thoại nhập liệu bằng `FormColumn` (`packages/bosskin_core/lib/presentation/widgets/form_column.dart`) hoặc dùng `FormSpacing.field` cho `SizedBox`; **không** viết `SizedBox(height: 4|8|10)` ngay trước một ô nhập. Hàm dựng mục (`_section`) phải chừa khoảng sau đường kẻ.
- Ô đầu tiên trong vùng cuộn (`SingleChildScrollView` của hộp thoại) cần đệm trên `FormSpacing.labelRoom` (8) để nhãn không bị cắt — `FormColumn` đã tự chừa.
- CI `tools/ci/check_form_spacing.py` (job frontend-build) chặn `SizedBox(height < 12)` hoặc `Divider` đứng ngay trước ô nhập; baseline `tools/ci/form_spacing_baseline.json` hiện 0. Chỗ cố ý khác thì thêm `// form-spacing: ok` cuối dòng ô nhập.
- Làm / sửa màn có form: chụp ảnh desktop + điện thoại (quy tắc 7) và tự xem có ô nào dính sát nhãn / đường kẻ / chữ phụ không trước khi gửi.

### 1c. Khoảng cách giữa các khối (thẻ) xếp dọc — BẮT BUỘC (chủ dự án đặt 19/11/2026, sau khi Hồ sơ và Tổng quan có khoảng cách giữa các thẻ lệch nhau: chỗ 16, chỗ 24, chỗ 34)
- `Card` mặc định có lề 4 dp mỗi phía, lại mỗi chỗ tự thêm `SizedBox` / `Padding(bottom)` kiểu riêng → khoảng cách giữa các khối lệch nhau. **Chuẩn: mọi khối xếp dọc cách nhau đúng `CardSpacing.gap` = 16 dp**
  (`packages/bosskin_core/lib/presentation/widgets/spaced_card.dart`).
- Thẻ xếp dọc dùng `SpacedCard(child: …)` (lề 0, có sẵn 16 dp phía dưới; thẻ rỗng trả `SizedBox.shrink()` thì không chiếm chỗ) — **không** viết `Padding(bottom: 16)` quanh `Card`, không rải `SizedBox(height: 16|20|24)` giữa các thẻ. Phải tự dựng (lưới, cột khác) thì dùng `Card(margin: EdgeInsets.zero, …)` và `CardSpacing.gap` làm khoảng cách.
- Khối có thể tự ẩn (biểu đồ chưa có dữ liệu, thẻ chờ tải…): đừng đặt `SizedBox` ngoài khối đó — khoảng cách còn lại sẽ gấp đôi. Đưa khoảng cách vào chính khối (`SpacedCard`) hoặc chỉ thêm khoảng cách khi khối hiển thị.
- CI `tools/ci/check_card_spacing.py` (job frontend-build) chặn `Card(` không có `margin:`; baseline `tools/ci/card_spacing_baseline.json` (code cũ, giảm thì chạy `--update`). Chỗ cố ý: `// card-spacing: ok` cuối dòng `Card(`.
- Làm / sửa màn có nhiều khối: chụp điện thoại + desktop (quy tắc 7) và tự xem khoảng cách giữa các khối có đều không trước khi gửi.
- Đã chuẩn hoá: Hồ sơ cá nhân (`screens/profile`), Tổng quan (`screens/dashboard`, tab Tổng quan). Còn lại theo baseline.

### 1d. Kích thước nút và cỡ chữ — BẮT BUỘC (chủ dự án đặt 20/11/2026, để điện thoại và desktop đồng độ)
- **Nút và ô nhập do theme quyết định, màn hình không tự đặt** (`AppTheme.controlHeight` = 40 desktop, `controlHeightCompact` = 34 điện thoại; điện thoại (< 600 dp) dùng `AppTheme.compact()` bọc ở `main.dart`). Nút `FilledButton` / `ElevatedButton` / `OutlinedButton` cao 40 (điện thoại 34), `TextButton` 36 (điện thoại 30), `IconButton` 36 (điện thoại 34), chữ nút 14 (điện thoại 13) đậm vừa (w600), biểu tượng 18 (điện thoại 16), bo 8. Ô nhập / ô chọn (`TextField`, `DropdownButtonFormField`, `AppDropdown`, `DepartmentPickerField`) cao cùng cỡ với nút trên cùng một hàng (40 / 34): theme đặt `isDense: true` + `contentPadding` cho MỌI ô (ô không khai `isDense` từng cao 48), và điện thoại nâng `bodyLarge` lên dòng cao 1,7 để ô nhập bằng ô chọn — **đừng đặt `isDense: false` hay `contentPadding` dọc riêng cho ô trong thanh lọc / form** (đã gỡ ở `DepartmentPickerField`, từng làm ô cao 44); ô tự dựng bằng `InputDecorator` + `Text` phải đặt `style: Theme.of(context).textTheme.bodyLarge` để cao bằng ô nhập. Nút luôn đặt `VisualDensity.standard` trong `ButtonStyle` nên không bị `VisualDensity.compact` (desktop web tự dùng, điện thoại đặt ở `compact()`) trừ 8 dp như trước (nút từng chỉ cao 30–32). Không viết `minimumSize`, `fixedSize`, `SizedBox(height: …)` bọc quanh nút, hay `TextStyle` riêng cho nút trong màn hình (ngoại lệ có chủ ý: nút to ở màn Check-in và Hồ sơ cao 48); cần nút nhỏ hơn (trong dòng bảng, thẻ) thì `visualDensity: VisualDensity.compact` hoặc `IconButton` — không tự đặt chiều cao 28 / 30 / 36. Mũi tên phân trang ≥ 34. Đo lại bằng `flow.js` bước `sizes`.
- **Một nút chính (`FilledButton`) mỗi hộp thoại / khối;** nút phụ `OutlinedButton`, nút huỷ `TextButton`; các nút cùng hàng cùng loại cỡ. Nút chỉ có biểu tượng phải có `tooltip`.
- **Thang cỡ chữ (dp) — chỉ dùng các mức này:** 11 chú thích / `helperText` / nhãn nhỏ; 12 chữ phụ, ô bảng dày; 13 nội dung và ô nhập trên điện thoại; 14 nội dung và ô nhập trên desktop; 15 chữ nút trên desktop; 16 tiêu đề thẻ / mục; 18 tiêu đề màn hình / hộp thoại; 22 trở lên chỉ cho số liệu lớn (thẻ Tổng quan). **Không thêm 9, 10, 10.5, 12.5 hay số lẻ khác** (code cũ còn nằm trong baseline). Chữ thường lấy từ `Theme.of(context).textTheme`; chỉ ghi `fontSize` khi cần đúng một mức ở trên.
- Cỡ chữ hệ thống do người dùng chọn đã bị chặn ở `main.dart` (1.3 điện thoại / 1.4 rộng) — đừng tự nhân thêm hệ số. Vùng bấm tối thiểu 34 × 34 dp trên điện thoại.
- CI `tools/ci/check_ui_rules.py` (job frontend-build) chặn `fontSize` ngoài thang (11 / 12 / 13 / 14 / 15 / 16 / 18 / 22 / 24 / 28 / 36) và `minimumSize` / `fixedSize` / `maximumSize` tự đặt (hiện 0 vi phạm cũ về cỡ chữ; nút to có chủ ý thì thêm `// ui: ok`). Quét tràn + đo nút theo từng màn, cả hai cỡ: `tools/mobile-audit/scan.js` (`VW=390 VH=844` / `VW=1280 VH=800`).

### 2. Hàm dùng chung
- Format tiền, ngày, giờ, số → đặt trong `core/utils/`
- Các utils hiện có: `error_utils.dart`, `dialog_utils.dart`, `text_utils.dart`, `attendance_message_utils.dart`, `locale_utils.dart`, `time_input_utils.dart` (`normalizeTimeInput`: ô nhập giờ gõ nhanh `7`, `17`, `705`, `750` → `07:00`…, cùng quy tắc `TimeText` backend — ô giờ mới dùng hàm này khi rời ô và trước khi gửi)
  (`localeCode`, `weekdayShort`, `monthShort`, `fullDayLabel`, nhãn trạng thái công / lương — **không** viết cứng locale `'vi'`, thứ `T2…CN` hay hiện `enum.name` ra giao diện)
- Không copy-paste cùng một hàm vào nhiều file — tạo util mới nếu chưa có

### 3. Đa ngôn ngữ — BẮT BUỘC
- **Mọi chuỗi hiển thị cho user đều phải qua l10n**, không được hardcode text trong widget
- Khi thêm text mới: thêm vào **cả hai file** `app_vi.arb` và `app_en.arb`
- Dùng `AppLocalizations.of(context)!` (biến `s`) để lấy chuỗi
- Key đặt theo `camelCase`, mô tả rõ ngữ cảnh, ví dụ: `payrollBaseSalaryPerDay`, `leaveRequestApprove`
- Không dùng `Text('Lương cơ bản')` trực tiếp — phải là `Text(s.baseSalary)`

### 4. Phân quyền màn hình mới
Mỗi màn hình/tính năng mới **bắt buộc** có hệ thống quyền đầy đủ:

**Nguyên tắc phụ thuộc quyền:**
- `VIEW` là điều kiện tiên quyết của mọi quyền khác (EDIT, APPROVE, DELETE đều cần VIEW trước)
- Khi check quyền EDIT/APPROVE: luôn check `VIEW` trước, sau đó check quyền hành động

**Các loại quyền theo tính năng** (ví dụ module `payroll`):
```
payroll.view        — xem danh sách / chi tiết
payroll.edit        — tạo mới / chỉnh sửa
payroll.approve     — duyệt
payroll.delete      — xóa
```

**Scope dữ liệu** — scope luôn đi kèm với quyền `view`, các quyền khác kế thừa scope của view:
- `ALL` — toàn bộ công ty
- `MY_DEPARTMENT` — chỉ phòng ban của mình
- `MY_DEPARTMENT_AND_BELOW` — phòng ban mình và phòng ban cấp dưới
- `ONLY_ME` — chỉ bản thân
- `PICK` — chọn cụ thể từng phòng ban (dùng `roleViewDepartment` trong Role entity)

**Triển khai trên Frontend:**
- Bọc UI bằng `PermissionGuard(permission: 'payroll.edit', child: ...)` để ẩn button/action
- Không chỉ ẩn UI — repository cũng không được gọi API nếu không có quyền
- Scope lấy từ `user.role.roleViewAllCompany` và `user.role.roleViewDepartmentId`

---

## Quy tắc bắt buộc — Backend

### 1. DB Migration
- `V1__baseline.sql` là schema gộp từ V1–V117 cũ (10/2026, trước go-live). DB tạo trước baseline phải xoá và tạo lại.
- Không seed tài khoản trong migration. System admin đầu tiên tạo qua `BOOTSTRAP_SYSADMIN_EMAIL` / `BOOTSTRAP_SYSADMIN_PASSWORD`.
  Thêm system admin khi chưa vào được /admin: `BOOTSTRAP_ADD_SYSADMIN_EMAIL` / `_PASSWORD` (tạo lúc khởi động nếu email chưa có).
- Unique trên bảng có xoá mềm dùng cột sinh `*_key` (NULL khi đã xoá), xem cuối `V1__baseline.sql`.
- **Không bao giờ sửa file migration đã có, kể cả chú thích hay khi thay đường dẫn hàng loạt** (Flyway so checksum cả nội dung: lệch 1 chữ là backend không khởi động, `FlywayValidateException`). Khi sed / perl đổi tên thư mục toàn repo phải loại `db/migration/`; kiểm bằng `git diff --stat -- '*db/migration*'` (07/11/2026: đổi `landing/` → `landing/hrm/` đã lỡ sửa V12, phát hiện khi chạy backend thật).
- Mỗi thay đổi schema **bắt buộc** có file Flyway mới (`V{n+1}__...sql`)
- **Nhiều module, một chuỗi Flyway (07/11/2026):** Flyway quét mọi jar nên migration của module nằm ở `backend/<module>/src/main/resources/db/migration/` (file cũ của nhân sự KHÔNG di chuyển — checksum); số `V{n}` vẫn duy nhất trên toàn hệ thống (`tools/ci/check_migrations.py`). `spring.flyway.out-of-order=true`:
  chọn từng commit dev → release → main có thể đưa V(n+1) lên trước V(n) mà API vẫn khởi động. Điều kiện: migration chỉ THÊM và không phụ thuộc migration chưa lên cùng nhánh. Bảng của module mới đặt tiền tố (`wh_`…) và chỉ có khoá ngoại tới bảng lõi
  (`companies`, `users`…), không khoá ngoại sang bảng của module khác — để sau này còn tách được cơ sở dữ liệu. Tài liệu sinh tự động (`tools/docs/gen_he_thong.py`) quét mọi `backend/*`.
- Kiểm tra version hiện tại: `ls db/migration/ | sort -t'V' -k2 -n | tail -3`
- Entity dùng Lombok (`@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor`)
- DTO tách rõ `Response` (read) và `Upsert`/`Request` (write)
- Validation dùng `@NotNull`, `@Valid` trên DTO

**Quy tắc clean schema — BẮT BUỘC:**
- Đổi tên cột → migration phải `DROP COLUMN` cột cũ, `ADD COLUMN` cột mới (hoặc `CHANGE`/`RENAME COLUMN`), **không** giữ cột cũ
- Thay thế cột bằng cột khác → `DROP COLUMN` cột cũ trong cùng migration
- Bảng cũ không còn dùng → `DROP TABLE` trong migration tiếp theo
- Không để lại "cột rác" hay "bảng rác" không có entity/code nào dùng
- Nếu rename để backward-compat tạm thời → phải có comment `-- TODO: drop after deploy` và tạo migration drop ngay sau

### 2. Phân quyền API — BẮT BUỘC
- **Mọi API endpoint đều phải kiểm tra quyền** — không có endpoint nào bỏ qua
- Dùng `user.can("module.action")` hoặc `@PreAuthorize` để guard
- Service phải lọc dữ liệu theo scope của user:
  - `roleViewAllCompany = true` → trả về toàn bộ công ty
  - `roleViewAllCompany = false` + `roleViewDepartment != null` → lọc theo phòng ban đó
  - Các scope khác xử lý tương tự
- Quy tắc phụ thuộc quyền giống Frontend: EDIT/APPROVE/DELETE đều cần VIEW trước

### 3. Đa ngôn ngữ — BẮT BUỘC
- **Backend không được trả về message text trực tiếp** — chỉ trả về **key**
- Ví dụ đúng: `throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied")`
- Ví dụ sai: `throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện")`
- Key lỗi đặt theo format `error.module.reason`, ví dụ:
  - `error.permission.denied`
  - `error.payroll.already_generated`
  - `error.employee.not_found`
- Frontend dịch mã lỗi trong `apps/hrm/lib/core/utils/error_utils.dart` (`_viMessages` / `_enMessages`);
  thêm mã lỗi mới ở backend → thêm bản dịch vi + en ở đó (quy tắc 2). Backend không dịch (đã bỏ MessageTranslator).
- Mã lỗi có tham số: `"error.import.email_in_use|" + email` → bản dịch dùng `{0}`, `{1}`…
  Không nối tham số bằng `:`. Lỗi từng dòng import: `RowResult.error/warn` tự bỏ tiền tố `400 BAD_REQUEST "…"` của
  `e.getMessage()`; hộp xem trước import dịch qua `serverKeyMsg`.
- Không viết chuỗi tiếng Việt cứng trong `.dart` (ngoài l10n/error_utils): CI `tools/ci/check_vi_literals.py`
  chặn chuỗi mới; baseline `tools/ci/vi_literals_baseline.json` (giảm thì chạy `--update`).

### 4. Cấu trúc Service
- Service throw `ResponseStatusException` với **error key**, không phải message text
- Business logic lọc theo scope nằm trong Service, không nằm trong Controller
- Controller chỉ nhận request, delegate vào Service, trả về DTO

---

---

## Quy tắc đặt tên — Frontend (Dart/Flutter)

### Files
| Loại | Convention | Ví dụ |
|------|-----------|-------|
| Screen | `snake_case_screen.dart` | `payroll_screen.dart` |
| Widget dùng chung | `snake_case_widget.dart` hoặc tên mô tả | `status_badge.dart`, `pagination_bar.dart` |
| Model | `snake_case.dart` | `payroll.dart`, `work_shift.dart` |
| Repository | `snake_case_repository.dart` | `employee_repository.dart` |
| Service | `snake_case_service.dart` | `auth_service.dart` |
| Utils | `snake_case_utils.dart` | `error_utils.dart`, `text_utils.dart` |

### Classes & Widgets
| Loại | Convention | Ví dụ |
|------|-----------|-------|
| Widget/Screen public | `PascalCase` | `PayrollScreen`, `StatusBadge` |
| Widget private (local) | `_PascalCase` | `_PayslipDialog`, `_InfoTile` |
| State class | `_PascalCaseState` | `_PayrollScreenState` |
| Model | `PascalCase` | `Payroll`, `WorkShift` |
| Enum | `PascalCase`, values `camelCase` | `PayrollStatus { draft, approved, paid }` |
| Repository/Service | `PascalCase + suffix` | `EmployeeRepository`, `AuthService` |

### Variables & Methods
| Loại | Convention | Ví dụ |
|------|-----------|-------|
| Variable, field | `camelCase` | `baseSalary`, `presentDays` |
| Private state field | `_camelCase` | `_loading`, `_employees`, `_searchCtrl` |
| Constant | `camelCase` (Dart) | `const defaultWorkDays = 22` |
| TextEditingController | `_xCtrl` | `_searchCtrl`, `_hoursPerDayCtrl` |
| Load data method | `_load()` hoặc `_loadX()` | `_load()`, `_loadDepts()` |
| Submit/save method | `_save()`, `_submit()` | `_save()`, `_submitRequest()` |
| Handler method | `_onX` hoặc `_handleX` | `_onApprove()`, `_handleDelete()` |
| Boolean field | tiền tố `is`/`has`/`can` | `isLoading`, `hasError`, `canEdit` |
| l10n biến local | `s` | `final s = AppLocalizations.of(context)!` |

### API / Repository methods
```dart
// GET list   → getAll() hoặc getAll({filters})
// GET single → getById(id)
// POST       → create(body)
// PUT/PATCH  → update(id, body)
// DELETE     → delete(id)
// Tên khác theo action: approve(id), generate(params)
```

---

## Quy tắc đặt tên — Backend (Java/Spring)

### Files & Packages
| Loại | Convention | Ví dụ |
|------|-----------|-------|
| Entity | `PascalCase.java` | `Payroll.java`, `WorkShift.java` |
| DTO | `PascalCaseDTO.java` | `PayrollDTO.java` |
| Service | `PascalCaseService.java` | `PayrollService.java` |
| Controller | `PascalCaseController.java` | `PayrollController.java` |
| Repository | `PascalCaseRepository.java` | `PayrollRepository.java` |
| Migration | `V{n}__lower_snake_desc.sql` | `V89__payroll_pay_type.sql` |

### Classes & Fields
| Loại | Convention | Ví dụ |
|------|-----------|-------|
| Class | `PascalCase` | `PayrollService` |
| Field, method | `camelCase` | `baseSalary`, `generatePayroll()` |
| Constant (`static final`) | `UPPER_SNAKE_CASE` | `DEFAULT_SOCIAL_INS_RATE`, `STANDARD_WORK_DAYS` |
| Enum type | `PascalCase`, values `UPPER_CASE` | `Status { DRAFT, APPROVED, PAID }` |
| DB column | `lower_snake_case` (trong `@Column(name=...)`) | `base_salary`, `pay_type` |
| Boolean field | tiền tố `is` hoặc rõ nghĩa | `isDefault`, `active`, `deleted` |

### Repository methods
```java
// Spring Data JPA naming:
findByX(...)                      // tìm 1 hoặc nhiều theo field X
findByXAndY(...)                  // kết hợp nhiều điều kiện
findByCompanyIdAndActiveTrue(...) // boolean true/false đặt cuối
existsByX(...)                    // check tồn tại
countByX(...)                     // đếm
// Custom query đặt tên mô tả rõ:
findByMonthWithFilters(...)
findByMonthWithDeptScope(...)
```

### Service methods
```java
// CRUD cơ bản:
generate...() / create...()   // tạo mới
get...() / getAll...()        // lấy dữ liệu
update...() / patch...()      // cập nhật
delete...() / remove...()     // xóa
// Action nghiệp vụ:
approve(id)
markAsPaid(id)
recalculate(id)
// Internal/private helper:
private buildFormulaVariables(...)
private getOrThrow(id)        // lấy hoặc throw 404
```

### Controller endpoints
```
GET    /api/v1/{module}           → list
GET    /api/v1/{module}/{id}      → detail
POST   /api/v1/{module}           → create
PUT    /api/v1/{module}/{id}      → full update
PATCH  /api/v1/{module}/{id}      → partial update
DELETE /api/v1/{module}/{id}      → delete
POST   /api/v1/{module}/{id}/approve     → action
POST   /api/v1/{module}/generate         → action đặc biệt
GET    /api/v1/{module}/self      → self-service endpoint
```

### DTO inner classes
```java
// Trong XxxDTO.java:
Response    // trả về client (read)
Upsert      // tạo mới + sửa (write)
PatchRequest// partial update
XxxUpsert   // sub-object upsert (AttendanceUpsert, LeaveUpsert)
XxxSetting  // sub-object response (AttendanceSetting)
```

---

## Database / Payroll
- Tính lương theo quy định Việt Nam: BHXH 8%, BHYT 1.5%, BHTN 1%, thuế TNCN lũy tiến
- Thông số thuế / BH theo ngày hiệu lực ở bảng `tax_policies` (V13, bước I): giảm trừ bản thân / người phụ thuộc, biểu thuế (JSON),
  mức tham chiếu × hệ số = trần BHXH/BHYT, lương tối thiểu 4 vùng × hệ số = trần BHTN (`companies.min_wage_region`).
  Kỳ lương dùng chính sách hiệu lực ở **ngày cuối kỳ** (`TaxPolicyService.forDate(period.to())`); `PIT_VN(...)` dùng biểu của kỳ
  (`FormulaEngine.withPitBrackets`). Không viết cứng mức giảm trừ / biểu thuế trong code nữa. System admin sửa ở `/admin/tax-policies`
  (tab "Thuế & BH", nhật ký `TAX_POLICY_*`). Biến: `PERSONAL_DEDUCTION`, `DEPENDENT_DEDUCTION`, `DEPENDENTS` (0 tới bước M),
  `FAMILY_DEDUCTION`, `INSURANCE_BASE/CAP`, `UNEMPLOYMENT_BASE/CAP`. Phiếu lưu snapshot `family_deduction`, `insurance_base`.
  Test tạo chính sách phải dùng ngày xa (vd. 2099) và xoá lại — bảng dùng chung mọi công ty.
- `pay_type`: `DAILY` (lương theo ngày), `HOURLY` (lương theo giờ) hoặc `MONTHLY` (lương tháng, V47: `BASE_RATE` = lương cả tháng, đơn giá ngày = `BASE_RATE / STANDARD_WORK_DAYS`; cách trừ nghỉ không lương nằm trong công thức lương) — lấy từ `SalaryGrade`
- `standard_work_days`: số ngày công tiêu chuẩn/tháng, lưu trong `Company` (default 22), snapshot vào `Payroll` khi generate

## Entities quan trọng
| Entity | Bảng | Ghi chú |
|--------|------|---------|
| `Company` | `companies` | `standard_work_days` INT default 22 |
| `Employee` | `employees` | FK → Company, SalaryGrade |
| `SalaryGrade` | `salary_grades` | `pay_type` ENUM(DAILY, HOURLY, MONTHLY), `base_salary` |
| `Payroll` | `payrolls` | snapshot lương, unique(employee_id, year, month) |
| `TaxPolicy` | `tax_policies` | thông số thuế / BH theo `effective_from`, dùng chung mọi công ty |
| `Role` | `roles` | `roleViewAllCompany` bool, `roleViewDepartment` FK |
| `Permission` | `permissions` | `code` string, `module`, `requiredRule` |
| `Attendance` | `attendances` | chấm công, FK → Employee |
| `LeaveRequest` | `leave_requests` | nghỉ phép |
| `WorkShift` | `work_shifts` | ca làm việc |
| `LaborContract` | `labor_contracts` | hợp đồng; phụ lục `contract_appendices`, phụ cấp `contract_allowances` (V16) |
| `EmployeeDependent` | `employee_dependents` | người phụ thuộc, giảm trừ theo tháng (V17) |
| `EmployeeDocument` | `employee_documents` | tài liệu nhân sự, loại ở `document_types` (V18) |

## Migration & chi tiết tính năng — nơi tra cứu
- Migration cao nhất hiện tại: **V111** (V107 + V109–V111 module Kho, V108 FCM; `dev`/`main` còn V106) → migration tiếp theo là **V112** (số `V{n}` của `dev`, `release`, `main` phải nối tiếp nhau; kiểm bằng `ls backend/*/src/main/resources/db/migration | sort -t V -k2 -n | tail`).
- **Quy tắc rút ra khi làm Kho (25/11/2026, chi tiết `docs/thiet-ke/warehouse.md` mục 12–22):** (1) sổ kho ghi theo THỨ TỰ GHI SỔ, phiếu lùi ngày không cần tính lại; xuất vượt tồn dùng giá tạm và nhập bù ghi `wh_cost_adjustments` (V109); (2) trong giao dịch có khoá, kiểm điều kiện bằng truy vấn khoá (`SELECT … FOR UPDATE` trả trạng thái), KHÔNG dùng entity JPA đã nạp trước khoá (cache cấp 1 → ghi sổ trùng) và KHÔNG dùng `INSERT IGNORE` trên dòng sẽ bị `FOR UPDATE` (khoá chết); (3) việc đẩy thông báo sau commit phải mở giao dịch MỚI (`REQUIRES_NEW`); (4) bộ chuỗi `messages-*` / `excel-*` của module nằm ở jar `warehouse-contract`, không đặt trùng tên ở jar khác; (5) test Kho: `mvn -o -pl warehouse -am test` (cần Docker; `WhIntegrationTest`), và không chạy hai lệnh Maven cùng lúc trên một `target`.
- Từng số migration, quyết định thiết kế, API, test và việc chưa làm của MỌI tính năng (nhân sự, lương, chấm công, KPI, máy chấm công, gói AI, kho tệp, dùng thử, thanh toán, IP…) nằm ở **`docs/lich-su-tinh-nang.md`** (nguyên văn phần trước đây ở đây; tìm theo tiêu đề `##`). Sửa một tính năng thì đọc mục của nó trước; sửa xong cập nhật đúng mục đó (quy tắc 2).

## Quy tắc xuyên suốt (rút từ các mục tính năng; chi tiết ở `docs/lich-su-tinh-nang.md`)
- **Việc nền / `@Scheduled` phải an toàn khi chạy nhiều bản API cùng lúc:** thao tác idempotent; hoặc chiếm lượt bằng `UPDATE … SET cột = :at WHERE id = :id AND cột IS NULL` (giao dịch `REQUIRES_NEW`, chỉ gửi khi cập nhật được 1 dòng); không có cột sẵn thì `JobClaimService.tryClaim("tên-việc", "khoá-lượt")`; không thêm ShedLock. Đồng hồ lấy từ bean `Clock`; IP máy gọi chỉ lấy ở `ClientIp.of(request)` / `.current()`; bộ đếm chống lạm dụng dùng `RateLimiter` / `LoginAttemptService` (bảng dùng chung), không dùng `ConcurrentHashMap`.
- **Tính năng theo công ty:** API mới thuộc một tính năng → thêm dòng vào `routes()` của module chứa tính năng (nhân sự: `HrmFeatureModule`, dòng cụ thể đứng TRƯỚC dòng chung vì khớp theo thứ tự); tính năng mới → `features()` của module + `company_feature_utils.dart` + nhãn vi / en (CI `tools/ci/check_features.py`). Tính năng tắt = tắt hẳn: backend đọc `Company.xxxActive()`, không đọc cờ thô.
- **Loại dữ liệu Excel / gói AI mới:** descriptor (có `@Order` theo phụ thuộc) + `excelTypes()` của module + `AiPackRegistry.PACK_TYPES` + `DescriptorSection.featureOfType` + khoá `excel.sheet/col/example/note.*` vi + en + chip và `_typeGroup` ở `excel_import_export_screen` + test vòng xuất → sửa → nhập ở `ExcelRoundTripTest`. Lỗi service ném qua ranh giới giao dịch tham gia làm cả lượt nhập rollback-only: kiểm trước ở bước xem trước, bắt `ResponseStatusException` trong lớp service.
- **Phiếu in / PDF:** dựng bằng khung `PrintPage` (không tự ghép HTML thô); giấy của công ty không logo / thương hiệu BossKin (chân trang `print.poweredBy`); phiếu KHÔNG chứa thông tin đổi theo lần in (ngày giờ in…) vì mã băm bộ nhớ đệm đổi theo; tải PDF qua `.../pdf-link` (`PrintCacheService`), kiểm quyền + phạm vi TRƯỚC khi xin link.
- **Thông báo:** cho người dùng cuối luôn qua `PushService.notifyUser` (không gọi `FcmService` trực tiếp), loại có công tắc khai ở `notificationCategories()` của module; cho quản trị viên qua `NotifyService.publish` (thêm kênh = một lớp `NotifyChannel`).
- **Tệp:** ghi tệp phải ghi sổ (`DocumentStorageService.store(công ty, bytes, tên, kiểu, loại, người)`, `UploadController`, `ExcelHistoryHelper`); quyền xem / xoá theo từng loại tệp ở `StorageAccessPolicy`, không có đường vòng. Tài liệu cá nhân không dùng URL công khai.
- **Công thức lương:** chỉ một nơi tính (`FormulaEngine` + `PayrollService.computePayroll`) và một nơi kiểm (`FormulaValidationService`); biến hệ thống mới → `SYSTEM_VARS` + `var.desc.<tên>` vi / en; tên biến Global / khung giờ / KPI / sản phẩm không trùng biến hệ thống; chỗ đọc dữ liệu mới trong `computePayroll` phụ thuộc kỳ + nhân viên thì bọc `memo(...)`.
- **Máy chấm công:** thêm hãng / giao thức = thêm một driver (`TimeclockDriver`), không sửa phần ghép công; mọi lượt quẹt đi qua `TimeclockPunchService.ingest`; mọi kết nối server mở ra ngoài phải qua `NetGuard`; bí mật không bao giờ trả ra / ghi nhật ký.
- **Dữ liệu mẫu:** sinh bằng service nghiệp vụ (không ghi thẳng repository), mã danh mục tiền tố `M_`, ghi dấu `demo_data_marks` ngay sau khi tạo dòng gốc. **Xoá dữ liệu công ty** (`CompanyPurgeService`) đọc đồ thị khoá ngoại: bảng mới chứa dữ liệu công ty phải có `company_id` hoặc khoá ngoại tới bảng đã thuộc công ty, nếu không thì thêm xử lý riêng.
- **Chấm công:** giờ trên trục phút tuyệt đối từ 00:00 ngày công (`AttendanceTimes`); giờ gõ trong Excel / form chuẩn hoá bằng `TimeText.normalize`; ngày giờ nghiệp vụ theo `CompanyZone` / `Clock`, không `LocalDate.now()` trần. `AttendanceController` chỉ kiểm quyền chức năng rồi gọi `AttendanceViewService` / `ApprovalService` / `EditService` / `SelfService` (không đặt logic ở controller).

## Màn hình Flutter
| Screen | Path |
|--------|------|
| Payroll (HR) | `screens/payroll/payroll_screen.dart` |
| Payroll (self) | `screens/payroll/self_payroll_screen.dart` |
| Company Settings | `screens/company_settings/company_settings_screen.dart` |
| Employee | `screens/employee/` |
| Attendance | `screens/attendance/` |
| Leaves | `screens/leaves/` |
| Roles & Permissions | `screens/roles/` |
| Shifts | `screens/shift/` |
| Contracts | `screens/contracts/` |

---

## Quy tắc bổ sung — đúc kết từ thực tế

### Dialog & Navigator.pop
- **BẮT BUỘC**: Trong `builder: (ctx) =>` của `showDialog`/`showInstantDialog`, dùng `Navigator.pop(ctx, value)` — **không dùng** `Navigator.pop(context, value)` (context ngoài sẽ pop màn hình cha thay vì đóng dialog).

### Export/Import Excel — BẮT BUỘC TUYỆT ĐỐI

**Chất lượng dữ liệu export:**
- Export phải **đủ thông tin để import lại được** — tức là user export ra, sửa, rồi import vào phải hoạt động đúng.
- Export phải chứa **ít nhất tất cả các cột đang hiển thị trên màn hình** — không được thiếu cột so với UI.
- Cột dùng để định danh khi import (mã NV, mã ca, ...) phải luôn có trong file export.
- Cột readOnly (không import được) vẫn nên export để user tham khảo (ví dụ: tên phòng ban bên cạnh mã phòng ban).

**Luồng import bắt buộc — KHÔNG BAO GIỜ import thẳng:**
  1. User chọn file
  2. Gọi `/preview-import` → nhận diff list
  3. Hiện `ImportPreviewDialog` (CREATE/UPDATE/NO_CHANGE/warnings)
  4. User xác nhận → mới gọi `/import` thực sự

**Quy tắc kỹ thuật:**
- Backend **bắt buộc** có 2 endpoint riêng: `/preview-import` (readOnly) và `/import` (transactional).
- Import đọc theo **tên cột header** (`importRowsByHeader`) — không đọc theo index cột.
- Tên cột header export phải **khớp chính xác** tên cột trong `IMPORT_COLUMNS` để import hoạt động.
- Tên sheet Excel **không được chứa** `/`, `\`, `?`, `*`, `[`, `]` — dùng `-` thay `/` trong ngày tháng.
- Tên sheet tối đa **31 ký tự**.
- Bỏ dấu tiếng Việt trong tên sheet nếu dùng ký tự đặc biệt.
- Đầu cột xuất theo ngôn ngữ người dùng → khi đọc phải khớp **mọi bản dịch** (`excelI18n.allValues(key)`), không so chuỗi tiếng Việt cứng.
  Giá trị hiển thị trong file (cờ công, trạng thái công, thứ) lấy từ `excel.enum.attFlag.* / attStatus.* / weekday.*` theo ngôn ngữ người xuất, không viết cứng chữ Việt trong code.
- Nhập lại nguyên file vừa xuất phải là "không đổi" ở cả xem trước lẫn nhập thật (không ghi đè, không tạo dòng rỗng). Bảng công /
  chấm công theo ngày so với chính dòng bảng công như file xuất (`TimesheetSource`, giờ làm tròn, giờ nghỉ ca, tăng ca tính sẵn)
  và chỉ ghi ô đã đổi. Kiểm thử vòng xuất → sửa → nhập: `ExcelRoundTripTest` (thêm luồng Excel mới → thêm ca test ở đó).
- Giờ gõ trong Excel chấm công (giờ vào / ra, giờ sửa tay) được chuẩn hoá bằng `util/TimeText.normalize`: `7`, `17`, `7h`, `7:5`, `17h30`, `7.30`, `705`, `750` → `07:00`, `17:00`, `07:00`, `07:05`, `17:30`, `07:30`, `07:05`, `07:50` (giờ > 23 / phút > 59 giữ nguyên để báo `error.attendance.invalid_time`; test `TimeTextTest`). Áp ở mọi chỗ đọc giờ từ Excel / form: nhập chấm công (danh sách + bảng công `~`), nhập ca làm (giờ ca, nghỉ giữa ca), ô ca tuỳ chỉnh trong lưới phân ca (`7-17`, `7:00~15:00(12:00~13:00)`), khung giờ tính công (`TimeBandService`). Thêm chỗ đọc giờ mới → dùng `TimeText.normalize`, đừng `LocalTime.parse(…, "HH:mm")` trực tiếp (không nhận `7:00`).
- File mẫu nhập (`util/ExcelTemplate`): `GET /api/v1/excel/template?types=`, `/contracts/template`, `/holidays/template` — sinh từ chính danh sách
  cột nhập (chỉ tiêu đề, cột nhập được) + sheet "Hướng dẫn" CUỐI (màn nhập đọc sheet theo thứ tự). Ví dụ / ghi chú cột: `excel.example.X` /
  `excel.note.X` theo `excel.col.X` trong excel_*.properties. FE `widgets/excel_template_button.dart`. Excel chung: dòng để trống cột Lệnh bị
  bỏ qua; xem trước coi mã do sheet trước cùng file tạo (CREATE/MERGE) là có (`UniversalExcelService.PENDING_REFS`).

- **Màn Xuất / Nhập Excel chia nhóm + 3 loại chỉ xuất mới (16/11/2026):** chip loại dữ liệu xếp theo 7 nhóm (Nhân sự & hệ thống, Chấm công, Ca & lịch, Nghỉ phép, Tính tiền lương, Hợp đồng & tài liệu, KPI & quy trình) bằng bảng `_typeGroup` ở `excel_import_export_screen.dart` — loại mới phải thêm vào bảng này (test `excel_type_groups_test.dart` bắt thiếu). Ba loại chỉ xuất `leave_request` (LEAVE_VIEW, LEAVE_BASIC), `attendance_request` (ATTENDANCE_VIEW, ATT_REQUEST), `timeclock_punch` (TIMECLOCK_VIEW, TIMECLOCK): descriptor lấy dữ liệu qua ĐÚNG hàm của màn hình (`LeaveService.searchRequests`, `AttendanceRequestService.searchRequests`, `TimeclockService.listPunches`) nên phạm vi phòng ban / quyền giống màn hình, tối đa 10.000 dòng, không vào gói AI, nhập lại trả `error.excel.import_not_supported`. Nút Xuất ở Chấm công / Hợp đồng / Ngày lễ bọc `PermissionGuard` theo quyền xem. Đã gỡ hàm `exportExcel` không ai gọi ở `EmployeeRepository` / `AttendanceRepository`; các endpoint Excel cũ riêng từng màn (`/employees|attendances|departments|positions … /export|/preview-import|/import`, `/shifts/export-list`) đã gỡ ngày 21/11/2026 — chỉ còn `/api/v1/excel/**`.
- Quản lý trực tiếp trong Excel nhân viên (30/10/2026): cột **Mã quản lý trực tiếp** (`employee.managerCode`, kèm cột tên chỉ xuất) ở cả hai đường — `EmployeeExcelService` / `EmployeeController` (màn danh sách NV, ô trống = giữ nguyên) và `EmployeeDescriptor` (Excel chung, cột có mặt + ô trống = bỏ quản lý). Gán ở **lượt 2** sau khi mọi dòng đã nhập (`EmployeeImportService.applyManager`: cùng công ty, không tự quản lý, không vòng, ghi quá trình công tác) nên quản lý có thể nằm ở dòng sau trong cùng file; xem trước báo `error.import.manager_not_found|mã`, `manager_self`, `manager_cycle`. Test: `ExcelPhase0Test`.
- Nhập công thức / biến Global qua Excel kiểm biểu thức đúng như màn công thức (`FormulaValidationService`, cả xem trước lẫn nhập thật; biến tạo cùng file được tính hợp lệ nhờ `util/ImportContext` + `PENDING_REFS`). Bảng nhập tại chỗ (`workbookFromRows`) chỉ ghi tiêu đề cho cột có dữ liệu để gõ trùng mã không xoá cột chưa gõ.

### Soft Delete
- Tất cả entity quan trọng (Attendance, Employee, ...) dùng **soft delete** (`deleted = true`) — không `DELETE` cứng.
- Repository query phải thêm `AND a.deleted = false` vào mọi query.

### Bulk actions (chấm công)
- Bulk select dùng `Set<String>` (dateKey) cho tab tháng, `Set<int>` (employeeId) cho tab ngày.
- Header checkbox dùng `InkWell` + `IgnorePointer(child: Checkbox(...))` để tránh lỗi tristate không fire onTap.
- Nút approve chỉ hiện khi `attendanceId != null` (đã có record).

### EmployeeDTO
- `Response` phải map đầy đủ: `identityCard`, `bankAccount`, `bankName`, `personalEmail`, `leaveDate`.
- `UpdateRequest` phải có đủ field như `Response` để update từ form.
- `toResponse()` trong service phải map tất cả field — kiểm tra kỹ trước khi ship.

### Kỳ lương (PayrollPeriod)
- Dùng `PayrollPeriod.of(year, month, cutoffDay)` để tính from/to — không hardcode ngày 1 đến cuối tháng.
- `cutoffDay` lấy từ `CompanySettingService.getByCompanyId(companyId).getPayroll().getPayrollCutoffDay()`.

### Màu & giao diện tối (Bước F)
- **Không viết cứng màu nền / chữ / viền** (`Colors.white`, `Colors.grey[600]`, `Color(0xFF64748B)`, nền "-50" như `0xFFE3F2FD`):
  dùng `AppTheme.background` (thẻ / ô bảng), `surface` (nền trang / ô nhập), `surfaceAlt` (dòng xen kẽ), `textPrimary`,
  `textSecondary`, `textMuted`, `border`, `AppTheme.tint(màu)` (nền nhạt theo màu trạng thái). Màu thương hiệu / trạng thái
  (`primary`, `error`, `warning`, `secondary`) giữ nguyên; chữ trắng trên nền màu vẫn dùng `Colors.white`.
- Các màu theo chế độ là **getter**, không dùng trong `const` (`TextStyle(color: AppTheme.textSecondary)`, không `const TextStyle(...)`);
  hằng toàn cục chứa các màu này phải là getter (`Color get x => AppTheme.border;`), không `final` / `const`.
- `ThemeController` (core/theme) lưu chế độ (theo máy / sáng / tối), đặt `AppTheme.isDark`; `main.dart` dựng lại cả cây khi đổi
  (`KeyedSubtree(ValueKey(dark))`). Nút chọn ở Hồ sơ (`profile/appearance_card.dart`). Cổng /admin giữ nền tối riêng của nó.
- CI `tools/ci/check_ui_rules.py` (job frontend-build, 20/11/2026) chặn màu viết cứng mới (`Colors.grey`, nền `-50/-100`, literal `Color(0x…)`, `Colors.white` làm nền) và `RadioListTile` trong `Wrap`; code cũ ở `tools/ci/ui_rules_baseline.json` (giảm thì `--update`). Chỗ cố ý (màu của dữ liệu như bảng màu địa điểm): `// ui: ok` cuối dòng.

### Hạ tầng AWS & chuyển dữ liệu (Bước E)
- `infra/aws/bosskin.yaml`: stack CloudFormation (EB Corretto 17, RDS MySQL 8, S3, IAM, Secrets Manager, cảnh báo SNS); hướng dẫn
  `infra/aws/README.md`. Kiểm bằng `cfn-lint infra/aws/*.yaml` (CI `infra-lint.yml`). Đổi biến môi trường / tài nguyên → sửa stack + runbook.
  S3: chỉ `company-*/avatars/*`, `company-*/images/*` đọc công khai; thư mục ảnh mới cần đọc công khai → thêm vào bucket policy.
- Excel chung nhập theo `@Order` của descriptor (phòng ban 10 → chức vụ 20 → bậc lương 30 → ca 40 → loại phép 50 → biến 60 → công thức 70
  → nhân viên 80 → số dư phép 90 → phân ca 100 → chấm công 110 → lương 120). Descriptor mới phải có `@Order` theo phụ thuộc.
- Nhập phân ca: xoá + thêm trong cùng transaction mới (`ShiftExcelService.replaceOneInNewTx`), không xoá ở transaction ngoài.
  Số dư phép: một quỹ = (NV, loại phép, ngày cấp), MERGE cập nhật quỹ đó, không tạo thêm.
- Mẫu nhập dữ liệu thật `tools/onboarding/mau/` (tạo lại bằng `make_template.py` từ file xuất của công ty trống), hướng dẫn
  `docs/chuyen-du-lieu.md`; đối chiếu pilot `tools/onboarding/doi_chieu.py`. Đổi cột nhập Excel → tạo lại mẫu (quy tắc 2).
- Checklist thử điện thoại: `docs/thu-dien-thoai.md` (bước D) — tính năng mobile mới thì thêm kịch bản.

### Responsive điện thoại (17/10/2026)
- Màn rộng < 560–600 dp là điện thoại: **không đặt ô rộng cố định (`SizedBox(width: …)`) cạnh `Spacer()` trong một `Row`** (tràn mép phải) — dùng `LayoutBuilder`
  chia hàng / `Expanded` / `Wrap`. Mẫu: đầu màn Tổng quan (`dashboard_screen.dart`, nhánh `narrow`).
- Phần cố định (thanh dưới `BottomNavigationBar`, `PaginationBar`, tiêu đề + tab) phải gọn: không chiều cao cố định (dùng `minHeight`), chữ không phóng theo cỡ chữ hệ thống quá 1.1
  ở thanh dưới; nội dung cuộn mới là phần lớn màn hình. Cỡ chữ hệ thống chặn 1.3 (< 600 dp) / 1.4 (rộng) ở `main.dart`.
- Hộp thoại: lề `insetPadding` 16 (`AppTheme` → `dialogTheme`); nội dung `SizedBox(width: N)` trong `AlertDialog` tự bị cắt theo bề rộng khả dụng, nhưng bên trong
  đừng xếp nhiều ô rộng cố định cạnh nhau — dùng `Wrap` hoặc `Expanded`.
- Thanh công cụ nhiều nút (Chấm công, Nghỉ phép, Lương): `LayoutBuilder` → hẹp thì xếp cột / hàng nút cuộn ngang; form nhiều cột (`employee_form_screen.dart` `_row`) dưới 600 dp xếp một cột;
  `Row` chứa `Flexible`/`Expanded` phải có bề rộng giới hạn; ô chứa nhiều nút nhỏ cố định dùng `FittedBox(scaleDown)`. Nhãn thanh dưới dùng khoá `nav*Short`.
- Điện thoại (< 600 dp) dùng `AppTheme.compact()` (bọc ở `main.dart`): nút cao 34 / chữ 13, ô nhập + combobox cao 34, tab chữ 13 (xem quy tắc 1d) — đừng đặt `minimumSize` / chiều cao riêng cho nút thường.
- Công cụ quét tự động: `tools/mobile-audit/` (README, `setup.sh` cài môi trường một lần, `run.sh up|crawl|reload`); ảnh mẫu `docs/thiet-ke/img/mobile-audit/`.
- Kiểm tra: Flutter debug web + Playwright 390×844, bật `FlutterError.dumpErrorToConsole(forceReport: true)` tạm để thấy dòng `RenderFlex overflowed` kèm vị trí (không commit).

### Múi giờ & tiền tệ theo công ty (V32, 17/10/2026)
- `companies.timezone` (IANA, mặc định `Asia/Ho_Chi_Minh`) và `currency_code` (ISO 4217 trong `core/CompanyCurrency`, mặc định VND), chọn ở Cài đặt công ty → "Khu vực & tiền tệ"
  (`CompanySettingDTO.RegionalSetting`), tạo công ty nhận `currencyCode` / `timezone` tuỳ chọn. Đăng nhập / làm mới trả `companyCurrency`, `companyTimezone`, `companyUtcOffsetMinutes`.
- **Không gọi `LocalDate.now()` / `LocalDateTime.now()` / `LocalTime.now()` trần trong code nghiệp vụ**: dùng `CompanyZone.today()/now()/time()` hoặc bean `Clock` (cả hai theo múi giờ công ty của request).
  `CompanyZoneInterceptor` đặt múi giờ (ThreadLocal) từ `User.companyTimezoneId()` — `JwtAuthFilter` nạp sẵn vì công ty là LAZY; ngoài request (job nền) = Việt Nam.
  Việc nền có người nhận theo công ty phải tự đặt múi giờ (ví dụ `ShiftReminderScheduler`). Job hằng ngày theo giờ VN (cộng phép, nhắc hợp đồng / tài liệu, đóng đợt đăng ký) chưa chạy theo từng công ty.
- FE: `core/utils/company_currency_utils.dart` — `companyCurrency`, `currencySymbol()` / `currencySuffix()` (VND giữ "đ"), `moneyCurrencyFormat()`, `moneyCompactFormat()`, `moneyNumberFormat()` (số lẻ theo tiền tệ);
  `companyNow()` / `companyToday()` thay `DateTime.now()` cho ngày giờ nghiệp vụ (giữ `DateTime.now()` chỉ khi đo thời gian thực). Không viết cứng ₫ / đ. Bảng tiền tệ FE phải khớp `CompanyCurrency.java`.
- Chỉ đổi cách hiển thị tiền, không quy đổi số liệu; thuế / BH vẫn theo quy định Việt Nam (`tax_policies`). Test: `CompanyZoneTest`, `CompanyRegionalTest`.

### Xuất / nhập file trên điện thoại (21/10/2026)
- `core/utils/file_saver_utils*.dart` (`saveFileToDevice`) và `file_picker_excel_utils*.dart` / `file_picker_utils*.dart` có bản web (`dart:html`) và bản io. Bản io dùng
  `share_plus` (mở bảng chia sẻ của hệ thống để lưu / gửi — trước đây ghi vào thư mục riêng của app nên người dùng không thấy file) và `file_picker` (chọn .xlsx / tài liệu;
  trước đây `pickExcelFile` trả null nên Nhập Excel không làm gì). Không cần quyền bộ nhớ. Mọi màn xuất / nhập Excel phải đi qua các hàm này, đừng gọi `dart:html` / `dart:io` trực tiếp.

### Hover cursor
- Widget có `onTap`/`onPressed` trên desktop → thêm `MouseRegion(cursor: SystemMouseCursors.click)` để hiện bàn tay khi hover.

### Pre-loading data
- Dữ liệu tham chiếu nặng (grades, departments) → load song song khi mở màn hình cha, truyền vào form qua constructor (`initialGrades`) để tránh lag khi mở form.

### Attendance — hasRecord logic
- Nút duyệt/xóa hiện khi `attendanceId != null` (có record trong DB).
- Nút duyệt luôn hiện (kể cả chưa có check-in/out) để admin có thể duyệt ca trống.
- Nút xóa chỉ hiện khi `attendanceId != null`.

### Ca làm (Shift) — Export bảng ngang
- Sheet phân công ca: hàng = nhân viên, cột = ngày trong kỳ lương, ô = mã ca.
- Tháng export theo `PayrollPeriod` (cutoff day), không phải tháng calendar.
- Freeze 3 cột đầu (Mã NV, Họ tên, Phòng ban) khi export.
- Import phân công ca đọc tên sheet để parse tháng/năm.

---

### Cấu trúc file lớn (21/11/2026, nhánh dọn code)
- **Backend:** service quá 900 dòng thì tách theo trách nhiệm, không để một lớp ôm cả đọc / ghi / nhập / xuất: `LeaveService` → `LeaveBalanceService` / `LeaveTypeService` / `LeaveAccrualService`; báo cáo Excel → `HrReportService` / `AttendanceReportService` / `PayrollReportService` / `YearlyReportService` (+ `ReportExcelKit` tiện ích tĩnh); phần xuất / nhập Excel tách khỏi service nghiệp vụ (`AttendanceTimesheetExporter` / `AttendanceTimesheetImporter`, `ShiftExcelExporter`). Lớp con gọi ngược lớp gốc, lớp gốc không gọi lớp con (tránh vòng phụ thuộc bean). **Đừng tách phần nhập Excel đang bắt lỗi từng dòng (`catch ResponseStatusException`) ra bean khác nếu nó gọi hàm `@Transactional` của bean gốc:** gọi qua proxy làm giao dịch bị đánh dấu rollback-only dù đã bắt lỗi, cả lượt nhập mất (đã gặp khi thử tách `ContractImportService` / `KpiImportService`, review bắt được, đã hoàn lại). Lớp mới không thêm `@Transactional` cấp lớp nếu lớp gốc không có.
- **Flutter:** màn hình quá ~1.000 dòng thì chuyển các hộp thoại / widget private sang `part` file cùng thư viện, đặt tên `<màn>_<chủ đề>.dart` (`leaves_screen_grant_dialogs.dart`, `payroll_screen_payslip.dart`…). Không cắt ngang một lớp `State` đang giữ trạng thái chung. Kiểm bằng ảnh chụp trước / sau (`flow.js`, 2 cỡ) và so từng điểm ảnh.
- **Package con theo nhóm cho cả controller / entity / dto / repository của `hrm` (22/11/2026):** cùng danh sách nhóm với `service/` (attendance, timeclock, shift, leave, employee, payroll, contract, kpi, dashboard, report, workflow, calendar, location, ops, document, approval) + `setting` (cài đặt công ty / phòng ban / người dùng của nhân sự, `Hrm*Settings`, `CompanySetting*`). Lớp mới đặt vào đúng nhóm ở mọi tầng; thực thể dùng chung nhiều nhóm (`Employee`, `SalaryGrade`…) nằm ở nhóm sở hữu nó. **Lõi (`backend/core`) cũng chia nhóm ở 5 tầng `controller / entity / dto / repository / service`** (22/11/2026): `account` (người dùng, đăng nhập, 2FA, phiên), `company` (công ty, phòng ban, chức vụ, khu vực, lưu giữ dữ liệu), `role` (vai trò, quyền), `sysadmin`, `storage` (tệp, thư mục, S3), `excel` (khung Excel chung), `notification` (thông báo, FCM, push), `trial` (dùng thử), `demo`. Còn ở gốc: `BaseEntity`, `JobClaimService`, `RateLimiter`, `PageResponse` và `CompanySettingService` (hrm). Hai jar dùng chung gốc package nên `import` phải ghi đủ nhóm; không dùng `import …repository.*`. Baseline `core_purity_baseline.json` ghi theo đường dẫn mới. `check_db_defaults.py` đọc `entity/setting`.
- **Package con của `service/` (22/11/2026):** lớp mới của một nhóm nghiệp vụ đặt đúng package con (`com.bosskin.service.<nhóm>`), test đặt cùng package với lớp được test. Member dùng giữa các package phải `public` (không dựa vào package-private). Lõi (`backend/core`) vẫn ở `com.bosskin.service` gốc. Không tạo lớp nội (inner, không static) rồi khởi tạo qua bean khác: bean bị bọc proxy nên lớp nội trỏ vào bản proxy (các trường null) — thêm hàm tạo (`newContext(...)`) ở chính bean đó.
- Công cụ tách / ảnh chụp nội dung Excel: test `AttendanceSnapshotTest`, `ReportSnapshotTest` (đặt `SNAPSHOT_OUT`, chạy trước / sau, so hai tệp).

## Test (backend)

- Chạy: `cd backend && mvn verify` — cần Docker (Testcontainers dựng MySQL 8 thật, chạy toàn bộ migration).
  Phiên cloud (không có Docker sẵn): `dockerd &` chạy được (đã thử 25/11/2026), image `mysql:8.0`; test Kho ở `backend/warehouse/src/test/java/com/bosskin/warehouse/` (`WhIntegrationTest`, xem `docs/thiet-ke/warehouse.md` mục 21).
- Test tích hợp xếp theo nhóm tính năng: `backend/hrm/src/test/java/com/bosskin/it/<nhóm>/` (package `com.bosskin.it.<nhóm>`; nhóm trùng tên nhóm ở `service/` + `account`, `company`, `excel`, `notification`, `trial`, `platform` cho kiểm tra xuyên suốt / hạ tầng; `knownbugs/` giữ riêng). Test mới đặt đúng nhóm, không đặt thẳng ở `it/`.
- Integration test kế thừa `support/IntegrationTest`; dữ liệu mẫu lấy từ `Fixture`:
  - `fixture.standardCompany()` — 3 phòng ban, 10 NV, ca HC/DEM/SANG/CHIEU, vai trò Nhân viên/Quản lý chấm công/Kế toán, phép PN/KL, bậc lương NGAY300.
  - `fixture.newCompany()` — công ty trống chỉ có admin.
  - Gọi API qua `api.get/post/put/...(token, url, body)`; mỗi test tự tạo công ty riêng, không cần dọn DB.
- Test gắn `@Tag("known-bug")` tái hiện lỗi đã biết (xem `docs/review-2026-10/danh-gia.html`), bị loại khỏi build mặc định.
  Chạy riêng: `mvn test -Pknown-bugs`. Sửa xong lỗi nào thì **bỏ tag** của test đó để nó thành test hồi quy.
- Sửa lỗi nghiệp vụ → viết/bật test tương ứng trong cùng commit.
- CI: workflow chỉ chạy khi push `main` + PR (nhánh làm việc không chạy riêng), commit mới huỷ lượt cũ. **Repo `BK54anktran/bosskin` là private và hạn mức Actions là 2.000 phút / tháng (đã dùng 90% ngày 22/11/2026)** nên `test.yml` (Backend tests, ~25 phút / lượt, chiếm ~75% phút CI) chỉ chạy khi **chạy tay** (tab Actions → Run workflow) hoặc khi commit đẩy lên `main` đụng `backend/` **và có chữ `[test]` trong nội dung commit**; các lượt còn lại bị bỏ qua. Trước khi đẩy `main` luôn chạy đủ bộ test ở máy (`mvn test`, báo kết quả cho chủ dự án) — quy tắc 2b không đòi Backend tests xanh để triển khai (chỉ API jar, Frontend build, Site checks). Gom nhiều thay đổi vào một lần đẩy `main`; đừng đặt ngân sách Actions $0 (Web lấy gói dựng từ CI, bị chặn thì không triển khai được). `deploy.yml` (EB, chạy tay, đang tắt) chỉ deploy khi test xanh.

## Tài liệu hệ thống & trang trợ giúp (10/2026)
- `docs/he-thong/`: tài liệu kỹ thuật (kiến trúc, phân quyền, nghiệp vụ, bảo mật, triển khai). `api.md`, `csdl.md`, `quyen.md` **tự sinh**
  — không sửa tay: `MYSQL_CMD="docker exec -i <container> mysql -uroot -p<pw> bosskin" python3 tools/docs/gen_he_thong.py`
  (DB thử đã migrate hết, không dùng DB dev). `--check` (không cần DB) báo `api.md` lệch controller / `csdl.md` cũ hơn migration mới nhất.
  Mục "Kiểm tra đồng bộ" ở `quyen.md` phải ✔ (mã quyền trong code đều có trong bảng `permissions` và ngược lại).
- `help/`: trang trợ giúp tĩnh cho người dùng (22 trang theo vai trò, ~90 ảnh). Nội dung `help/src/NN-<slug>.md` → `python3 help/tools/build_help.py`
  → `help/*.html` (commit cả HTML). Host cùng trang giới thiệu ở `/help/`: image Docker (`landing/hrm/Dockerfile`) lấy `help/*.html` + `help/img` từ `main` lúc build; trang giới thiệu có link "Trợ giúp" ở menu và chân trang. Ảnh chụp bằng `help/tools/capture.py` trên môi trường thử riêng có dữ liệu "Nội thất An Phát"
  (`landing/hrm/video/seed_demo.py` + `help/tools/seed_help_extra.py`). Hướng dẫn: `help/README.md`.
- SEO: `build_help.py` gắn canonical cho trang trợ giúp và sinh `landing/hrm/sitemap.xml` (không sửa tay); `landing/hrm/robots.txt` trỏ tới sitemap;
  kiểm `tools/ci/check_sitemap.py` (CI `site-check.yml`). Thêm trang công khai mới ở `landing/hrm/` → thêm vào `write_sitemap` + canonical.
- Trợ giúp có bản tiếng Anh `help/src-en/` (cùng tên file) → `help/en/`: sửa trang vi thì sửa luôn bản en (xem `help/README.md`).
- Đổi màn hình / luồng → sửa trang trợ giúp tương ứng (biến lương, tên nút, bước) và chụp lại chương đó trong cùng đợt.
