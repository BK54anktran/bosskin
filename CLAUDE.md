# Bosskin — Claude Context

## Quy tắc làm việc (chủ dự án đặt — luôn áp dụng)

1. **Môi trường dev — toàn quyền.** Được tự commit, gộp và **push lên `main`** mà không cần hỏi.
   Database local (dev) được toàn quyền tạo / sửa / xoá dữ liệu và schema.
   Commit đứng tên `bk54anktran <bosskinhrm@gmail.com>`, **không** thêm chữ ký Claude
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
   Sửa `.graphifyignore` thì vẫn phải qua `dev` → `release` → `main`; đồ thị phải giữ < 25.000 nút (số nút xem ở `graph_stats` hoặc trang Graphify), thêm code lớn mà vượt thì bỏ thêm thư mục. **Không dùng `remember` để lưu mật khẩu, token hay dữ liệu khách**; repo công khai nên cũng không ghi bí mật vào `CLAUDE.md`.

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
Backend là Maven nhiều module (`backend/pom.xml` là gốc): **`backend/core`** (thư viện dùng chung), **`backend/hrm`** (nhân sự; main class `BosskinApplication` + cấu hình + migration nằm ở đây), **`backend/warehouse`** (module Kho, bản khung: chỉ `WarehouseFeatureModule`) và **`backend/app`** (chỉ lắp ráp: không có mã nguồn, phụ thuộc mọi module, đóng gói MỘT jar chạy được `app/target/bosskin-1.0.0.jar` — CI / Docker / Vibe Host dùng jar này; thêm module mới = thêm dependency ở `app/pom.xml`).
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
  entity/                   # JPA entities (kế thừa BaseEntity)
  dto/                      # Request/Response DTOs
  service/                  # Business logic
  controller/               # REST controllers (@RequestMapping /api/v1/...)
  repository/               # Spring Data JPA repos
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

## Migration version hiện tại
Cao nhất: **V81** (`V81__attendance_saved_location.sql`; danh sách dưới đây ghi theo thứ tự thêm vào) — V1 là baseline gộp V1–V117 cũ; V6 gắn thiết bị, V7 bắt đổi mật khẩu, V8 sổ phép, V9 nhật ký,
V10 index chấm công, V11 xác thực 2 lớp, V12 yêu cầu dùng thử, V13 thuế/BH theo ngày hiệu lực (`tax_policies`), V14 ngày lễ + lịch làm việc,
V15 quá trình công tác + quản lý trực tiếp + chế độ duyệt, V16 hợp đồng lao động + phụ lục + phụ cấp,
V17 MST / sổ BHXH / người phụ thuộc / BH công ty đóng / quyền xem dữ liệu nhạy cảm, V18 tài liệu nhân sự,
V19 bộ đếm mã NV + giá trị cũ của yêu cầu sửa hồ sơ, V20 khôi phục bậc lương / chức vụ bị xoá nhầm khi NV còn dùng (sửa dữ liệu, không đổi lược đồ),
V21 hiện lại NV bị nút Nghỉ việc cũ xoá mềm (sửa dữ liệu: INACTIVE + ngày nghỉ = ngày khoá tài khoản),
V22 định danh công ty (đuôi email unique + đổi mã NV `EMP…` → `<mã công ty>…`), V23 đăng ký lịch làm việc, V24 gói chức năng theo công ty (đã thay bằng V26),
V25 chấm công không cần xếp ca, V26 tính năng theo công ty (thay `disabled_modules`), V27 giờ sửa tay chấm công lưu datetime, V28 nhiều lượt chấm không ca (`punch_no`), V29 ngôn ngữ người dùng (`users.language`), V30 cờ vai trò hệ thống (`roles.is_system`: Admin sinh sẵn bị khoá, tài khoản admin đầu tiên không bị đổi vai trò / quyền / khoá), V31 chức vụ chung (`positions.company_id` + `department_id` NULL = chức vụ chung dùng ở mọi phòng ban; `Position.usableIn(deptId)`, API `GET /positions?departmentId=` trả chức vụ của phòng + chức vụ chung; Excel để trống mã phòng ban = chung)
V32 tiền tệ + múi giờ theo công ty (`companies.currency_code` / `timezone`; xem mục "Múi giờ & tiền tệ theo công ty")
V33 thông báo dùng chung (`fcm_tokens` (một thiết bị / tài khoản) thay `users.fcm_token`, hộp thư `user_notifications`, `users.notif_late_alert` / `notif_early_leave_alert`; xem mục "Thông báo dùng chung")
V34 giới hạn thời gian chấm công không ca (`companies.no_shift_max_session_minutes` / `no_shift_max_counted_minutes`)
V35 địa điểm làm việc (`work_locations`, `shift_assignments.work_location_id`, `companies.shift_location_enabled`; xem mục "Địa điểm làm việc")
V36 bán kính chấm công của địa điểm (`work_locations.radius_meters`)
V37 ghi chú lúc chấm (`attendances.check_in_note` / `check_out_note`, ≤ 255 ký tự; body `note` của `/attendances/self/check-in|out`, trả ở `AttendanceDTO.Response`, FE ô "Ghi chú" ở màn Check-in + hiện ở lịch sử; quản lý xem qua biểu tượng `widgets/punch_note_overlay.dart` ở ô giờ vào / ra tab Theo ngày + Bảng công, và 2 cột chỉ đọc "Ghi chú check-in/out" trong Excel xuất bảng công / theo ngày; test `PunchNoteTest`; 21/10/2026: dòng bảng công / theo ngày trả thêm toạ độ lúc tự chấm `checkIn/OutLatitude/Longitude`, `PunchNoteOverlay` hiện MỘT biểu tượng ở mép phải ô giờ vào / ra (có ghi chú / vị trí / giờ sửa tay) → popup `showPunchDetail` (`widgets/attendance_location_chip.dart`): các dòng chi tiết do `punchDetailLines` dựng (nhân viên, phòng ban, ngày, ca, địa điểm, giờ, giờ thực tế, giờ sửa tay + ghi chú, trạng thái, người duyệt) + ghi chú + bản đồ nhỏ có nút mở Google Maps)
V38 khung giờ tính công — ĐÃ THAY bằng khung theo bậc lương (xem V95–V97 và mục "Khung giờ tính lương theo bậc lương"): (`time_bands`, `salary_grade_band_rates`, `attendances.snap_band_hours`, `companies.time_band_enabled`; xem mục "Khung giờ tính công")
V39 phiếu lương theo khoảng ngày (`payrolls.period_type` MONTHLY | CUSTOM, unique `uq_payroll_monthly` + `uq_payroll_period`; `POST /payrolls/generate` nhận `{from,to}`; xem `docs/thiet-ke/phieu-luong-khoang-ngay.md`)
V40 khối thông tin đầu phiếu lương do công ty khai (`salary_formulas.display_vars`, `payrolls.display_entries`; nhóm `displayVars` của công thức, không cộng vào lương, trống = 5 dòng mặc định; xem `docs/he-thong/nghiep-vu.md`)
V41 báo quản lý khi nhân viên vắng (`users.notif_absent_alert` / `notif_absent_minutes`, `shift_assignments.absent_alert_sent_at`; xem mục "Thông báo dùng chung")
V42 báo quản lý khi nhân viên quên check-out (`users.notif_missed_checkout_alert` / `notif_missed_checkout_minutes`, `shift_assignments.missed_checkout_alert_sent_at`; xem mục "Thông báo dùng chung")
V43 quyền xem nhật ký `AUDIT_VIEW` tách sang nhóm riêng `AUDIT` (trước nằm nhóm `COMPANY`, là quyền `*_VIEW` duy nhất của nhóm nên `PermissionConsistencyService` coi là "quyền xem" của cả nhóm và tự thêm lại mỗi lần lưu khi vai trò còn `COMPANY_MANAGE` → không tắt được; test `AuditPermissionTest`)
V44 điền `payrolls.period_from/period_to` cho phiếu tháng cũ còn NULL (theo ngày chốt kỳ hiện tại của công ty) để kiểm tra chồng ngày bắt được; `PayrollService.requireNoOverlap` khoá dòng nhân viên (`EmployeeRepository.lockById`) nên hai yêu cầu tạo phiếu cùng lúc không cùng lọt qua (test `PayrollCustomPeriodTest.concurrentOverlapOnlyOne`)
V45 công tắc công ty `companies.show_punch_location` (mặc định bật; Cài đặt công ty → Chấm công → "Hiện vị trí lúc chấm cho quản lý"; tắt → `AttendanceController` xoá toạ độ khỏi dòng bảng công / theo ngày của quản lý (`clearPunchLocation`), lịch sử của chính nhân viên vẫn có; test `PunchLocationVisibilityTest`)
Làm tròn giờ chấm (`attendance.rounding*Minutes`): null = "Không áp dụng" nên app gửi kèm `roundingSet=true` để máy chủ ghi đè cả null (thiếu cờ = giữ giá trị cũ cho app cũ; test `RoundingClearTest`)
V46 phòng ban mặc định "Chưa phân phòng ban" (`departments.is_unassigned`; tạo nhân viên không chọn phòng ban — form hoặc Excel để trống — thì vào phòng này, `DepartmentService.getOrCreateUnassigned`; `employees.department_id` vẫn NOT NULL; chỉ người xem cả công ty mới tạo được; đầu cột Excel "Phòng ban (*)" cũ vẫn nhận qua khoá `excel.col.employee.departmentCode.alias`, `ExcelI18n.allValues` đọc cả `<khoá>.alias`; test `OptionalDepartmentTest`)
V47 loại lương tháng cho bậc lương (`salary_grades.pay_type` thêm `MONTHLY`; Dashboard từng ước tính chi phí theo `BASE_RATE / công chuẩn / giờ-ngày` — từ 18/11/2026 chi phí từng ngày chạy ĐÚNG công thức lương (xem mục "Công thức lương dùng chung"); import Excel báo `error.grade.pay_type_invalid` thay vì rơi về DAILY; test `SalaryGradeMonthlyTest`)
V48 (chọn khung giờ cho đơn OT) đã thay bằng V49: đơn tăng ca theo khoảng giờ (`attendance_requests.requested_overtime_from/_to`; form chỉ còn "Từ giờ – Đến giờ", chấm công tự tính trong ca / ngoài ca, ngày / đêm và chia khung giờ tính công đúng từng phút; đơn cũ số phút vẫn tính như trước; hệ số OT do công ty tự đặt bằng biến Global; giờ ngoài mọi khung vẫn là giờ thường, không dồn sang khung nào; test `OvertimeRangeTest`, `TimeBandTest`, `TimeBandSplitterTest`)
V50 công tắc công ty `companies.punch_note_enabled` (mặc định bật; Cài đặt công ty → Chấm công → "Cho nhân viên ghi chú lúc chấm công"; tắt → màn Check-in ẩn ô ghi chú, Chấm công ẩn tab "Ghi chú" (`CompanyFeatureService.punchNote`), `AttendanceController.punchNote` bỏ qua ghi chú gửi lên, `GET /attendances/notes` trả 403 `error.punch_note.disabled`; ghi chú đã lưu giữ nguyên). Tab "Ghi chú" (`attendance/tabs/attendance_notes_tab.dart`, `GET /api/v1/attendances/notes?from&to&keyword&page&size`, ATTENDANCE_VIEW + phạm vi phòng ban; phân trang theo dòng công — một dòng công có ghi chú vào + ra cho 2 dòng danh sách; test `PunchNoteListTest`)
V51 công tắc thông báo theo loại (`users.notif_muted` = danh sách mã loại đang TẮT, NULL = bật hết; mã hợp lệ `User.notifCategories()` (do `FeatureModule.notificationCategories()` của từng module khai báo; nhân sự ở `HrmFeatureModule`) = REQUEST_RESULT, PAYROLL, SHIFT_CHANGED, SHIFT_REGISTRATION, TEAM_APPROVAL, CONTRACT_EXPIRING, DOCUMENT_EXPIRING, PROFILE_EDIT; `PushService.notifyUser` bỏ qua người đã tắt loại đó; `PATCH /profile/notification-settings` nhận `categories`, `GET` trả `categories` + `available` — mục nào hiện ở FE do máy chủ quyết định theo quyền + tính năng / cài đặt công ty đang bật, `ProfileService.availableNotifications`; màn Thông báo → Cài đặt chia 3 nhóm gấp `CollapsibleCard`; thêm loại thông báo mới có công tắc → thêm mã vào `notificationCategories()` của module, `availableNotifications`, `notification_settings_tab.dart` + l10n; test `RequestResultNotifyTest`)
V52 quy trình tự tạo (đợt 1, 24/10/2026, nhánh `dev`; xem mục "Quy trình tự tạo")
V53 quy trình tự tạo đợt 2: trạng thái đơn `ACTION_FAILED` + lịch sử `ACTION_DONE` / `ACTION_FAILED` (bước hành động)
V54 quyền `WORKFLOW_VIEW` (xem mọi đơn quy trình, nhóm riêng; cấp cho vai trò / người đang có `WORKFLOW_MANAGE`, chuyển phạm vi phòng ban từ MANAGE sang VIEW)
V55 công tắc công ty `companies.workflow_enabled` (mặc định bật; Cài đặt công ty → thẻ "Quy trình" — hiện khi tính năng `WORKFLOW` bật; tắt → ẩn menu Quy trình + Mẫu đơn, mọi API `/workflows/**` trả 403 `error.workflow.disabled` qua `@ModelAttribute` của `WorkflowController`; `Company.workflowActive()`, `CompanyFeatureService.workflow`; test `WorkflowTest.companySwitch_disablesApi`)
V56 `WORKFLOW_VIEW` về chung nhóm `WORKFLOW` (màn Phân quyền hiện một nhóm Quy trình, Xem đứng trên Quản lý)
V57 dùng thử tự động 30 ngày (`companies.plan` ACTIVE | TRIAL, `trial_expires_at`, `signup_email` unique; bảng `trial_signups` chờ xác nhận email; xem mục "Dùng thử tự động")
V58 nhật ký đăng nhập & mật khẩu (`login_events`, `audit/LoginEvent*`; ghi qua `LoginEventService.record` (giao dịch riêng, cho đăng nhập sai / bị chặn) và `recordInTx` (cùng giao dịch, cho đổi / đặt lại mật khẩu); móc vào `LoginAttemptService` (sai, khoá, chặn, `unlock`) + `AuthService` (thành công, bị từ chối); `GET /api/v1/login-events` (AUDIT_VIEW) + `GET /admin/login-events`; đặt lại mật khẩu gỡ khoá đăng nhập của tài khoản đó; test `LoginEventTest`; chưa có màn hình / chưa tự dọn dòng cũ)
V59 máy chấm công (`timeclock_devices`, `timeclock_punches`, `employees.timeclock_code`, quyền `TIMECLOCK_VIEW` / `TIMECLOCK_MANAGE`, tính năng `TIMECLOCK`; xem mục "Máy chấm công"; test `TimeclockAdmsTest`)
V60 máy chấm công loại chung (`timeclock_devices.serial_no` cho phép NULL, `ingest_token_hash`, `mapping_json`; xem mục "Máy chấm công")
V61 server gọi vào máy (`pull_json`, `pull_secret` mã hoá AES-GCM, `pull_next_at`, `pull_last_at`, `pull_last_error`; xem mục "Máy chấm công")
V62 nền tảng kết nối đa giao thức (`driver_json`, `secrets_json`, `config_version`, `stream_owner`/`stream_lease_until`, `last_sync_ok_at`/`last_error_at`/`last_event_at`; `timeclock_punches.source_ref`; xem mục "Máy chấm công")
V63 nhật ký đồng bộ máy chấm công (`timeclock_sync_logs`; ghi mỗi lần gọi vào máy / đổi trạng thái streaming; dọn theo `TIMECLOCK_LOG_RETENTION_DAYS`; `GET /timeclock/devices/{id}/logs`; xem mục "Máy chấm công")
V64 mẫu đơn Quy trình giới hạn vai trò (`workflow_templates.submit_role_ids` / `view_role_ids`, JSON mảng id vai trò, NULL/rỗng = không giới hạn thêm): gửi cần `WORKFLOW_SUBMIT` VÀ giữ ≥ 1 vai trò được gửi (`WorkflowTemplateService.canSubmit`, 403 `error.workflow.submit_role_denied`, hộp chọn `forSubmit` lọc theo); xem đơn: người có `WORKFLOW_VIEW` ngoài vai trò được xem không thấy đơn của mẫu đó (`hiddenTemplateIds`), người gửi / người duyệt / `WORKFLOW_MANAGE` luôn thấy; vai trò lạ công ty → 400 `error.workflow.role_invalid`; FE chọn bằng danh sách tích chọn trong hộp mẫu đơn; test `WorkflowTest`
V65 KPI tuỳ biến theo công ty (xem mục "KPI tuỳ biến"; `kpi_sets`, `kpi_set_versions`, `kpi_assignments`, `kpi_targets`, `kpi_entries`, `companies.kpi_enabled`, `payrolls.kpi_snapshot`, quyền `KPI_SELF` / `KPI_VIEW` / `KPI_MANAGE`)
V66 tệp / ảnh đính kèm bản ghi KPI (`kpi_files`, trường loại `FILE`: tải lên `POST /kpi/sets/{id}/files` (cần quyền ghi bộ), gắn khi lưu bản ghi, link ký `GET /kpi/files/{id}/link` cho người xem được bản ghi; nhật ký `KPI_FILE_VIEW`)
V67 nhắc lịch dùng thử (`trial_reminders`: mỗi (công ty, mốc, ngày hết hạn) nhắc một lần; xem mục "Dùng thử tự động")
V68 lương theo sản phẩm (`companies.piece_enabled`, `payrolls.piece_snapshot`, `salary_grades.pay_type` thêm `PIECE` + `piece_coefficient`, bảng `piece_products` / `piece_prices` / `piece_entries`, quyền `PIECE_SELF` / `PIECE_VIEW` / `PIECE_EDIT` / `PIECE_MANAGE`; xem mục "Lương theo sản phẩm")
V69 mở rộng `excel_history.module` lên 1000 ký tự (nhập / xuất nhiều loại Excel cùng lúc không còn lỗi 409; tên file nhập chỉ ghi tối đa 3 loại, nhiều hơn ghi `nhieu-loai`)
V70 thử lại có lùi dần cho máy chấm công kiểu thăm dò (`timeclock_devices.pull_fail_count`: số lần đồng bộ lỗi liên tiếp; lỗi → gọi lại sau `min(chu kỳ, 30 giây × 2^(lần lỗi − 1))`, thành công → 0; xem mục "Tích hợp thiết bị tuỳ chỉnh")
V71 bằng chứng đồng ý của form dùng thử (`trial_requests.consent_at` + `consent_policy_version`: thời điểm tích đồng ý theo giờ máy chủ + phiên bản chính sách lấy từ `TRIAL_POLICY_VERSION`, mặc định `0.1`; dòng cũ để NULL; `TrialRequestService.submit`, test `TrialRequestTest`; chưa hiện ở màn quản trị, kho Supabase cũ không ghi)
V72 bằng chứng đồng ý Điều khoản dịch vụ khi kích hoạt dùng thử (`trial_signups.terms_accepted_at` + `terms_version` từ `TRIAL_TERMS_VERSION`, mặc định `0.1`; `POST /public/trial-signups/activate` bắt buộc `acceptTerms=true`, thiếu → 400 `error.trial.terms_required`; trang `kich-hoat.html` có ô đồng ý; test `TrialSignupTest`)
V73 tự xoá dữ liệu theo thời hạn lưu (`companies.deactivated_at` đặt khi vô hiệu hoá công ty, `purged_at` khi đã xoá; `CompanyService.toggleActive`; xem mục "Tự xoá dữ liệu theo thời hạn lưu")
V74 công tắc cấp module cho từng công ty (`companies.enabled_modules`: danh sách mã module BẬT (HRM, SALES, WAREHOUSE…), NULL = mặc định = chỉ module khai báo `FeatureModule.defaultEnabled()` (hiện chỉ HRM), `-` = chủ ý tắt hết; tính năng của module đang tắt coi như tắt hết (`Company.disabledFeatureSet()` = tắt riêng ∪ tính năng của module tắt; `ownDisabledFeatureSet()` là công tắc từng tính năng, màn system admin hiện và lưu cái này để bật lại module thì tính năng giữ nguyên); `UpdateCompanyRequest.appModules` / `CreateCompanyRequest.appModules` (không gửi = giữ / chỉ HRM); `CompanyResponse.appModules` + `availableModules`; đăng nhập trả `user.appModules`; nhật ký `COMPANY_APP_MODULES`; test `CompanyModuleSwitchTest`; công ty mới chỉ bật HRM)
V76 chiếm lượt việc nền khi chạy nhiều bản API (`job_run_claims`: khoá (`job_key`, `run_key`), `INSERT IGNORE` qua `core/service/JobClaimService.tryClaim`, dọn dòng quá 60 ngày; xem mục "Chạy nhiều bản API")
V77 bộ đếm đăng nhập sai + giới hạn tần suất dùng chung (`login_attempts`, `rate_limit_hits`; xem mục "Chạy nhiều bản API")
V78 đề nghị thanh toán + gói dịch vụ cho system admin (`billing_items`, `billing_subscriptions`, `payment_requests` + `_lines` + `_counters`; xem mục "Đề nghị thanh toán & gói")
V79 ngày sử dụng đến của công ty "Đang sử dụng" (`companies.active_until`; chỉ để theo dõi, hết ngày KHÔNG khoá công ty; system admin sửa ở hộp Sửa công ty (`UpdateCompanyRequest.activeUntil` + cờ `activeUntilSet`, gửi null = xoá); ghi nhận thu phiếu Đề nghị thanh toán có kỳ → đặt bằng ngày hết kỳ của phiếu, không lùi ngày đã có, công ty dùng thử thì thành "Đang sử dụng" + ngày này; chuyển về dùng thử thì xoá; nhật ký `COMPANY_PLAN`; test `PaymentRequestTest.activeUntilFollowsPayments`). Nhắc sắp đến hạn: `ActiveReminderService` 10:05 giờ VN, còn đúng 3 ngày → thông báo trong app cho tài khoản `COMPANY_SETTING_MANAGE` + email (email đăng ký dùng thử, không có thì email công ty) + Discord đội BossKin (chủ đề `billing-due`); không doạ khoá; chiếm lượt ở `trial_reminders` milestone 1003 (tách khỏi nhắc dùng thử); test `ActiveReminderServiceTest`
V80 ghi nhớ đăng nhập lâu (`companies.remember_login_enabled`, `users.remember_login_days`; xem mục "Bảo mật tài khoản")
V81 địa điểm đã lưu của lượt chấm (`attendances.check_in_location_id` / `check_out_location_id`; xem mục "Địa điểm làm việc")
V82 tách công tắc địa điểm làm việc thành hai (`companies.work_locations_enabled` = "Quản lý địa điểm": menu + danh mục + đánh dấu địa điểm đã lưu; `shift_location_enabled` giữ nguyên = "Gắn địa điểm vào ca": chọn địa điểm khi xếp ca, vùng chấm công của ca, hiển thị, báo cáo — độc lập với công tắc quản lý địa điểm (xem V83); `HrmCompany.workLocationsActive` / `shiftLocationActive`, `WorkLocationService.requireEnabled` / `requireShiftEnabled`; Cài đặt công ty: thẻ "Quản lý địa điểm" + công tắc trong thẻ "Ca & lịch làm việc"; công ty đang bật cũ được bật cả hai; test `WorkLocationTest.directLocationAtShift`)
V83 địa điểm nhập trực tiếp tại ca (`work_locations.direct_entry`: dòng ẩn khi công ty tắt "Quản lý địa điểm" mà bật "Gắn địa điểm vào ca" — hai công tắc ĐỘC LẬP; `POST /api/v1/shifts/locations/direct` + `directLocation` {tên, vị trí, bán kính} ở các API gán ca → `WorkLocationService.resolveDirect` tìm / tạo dòng ẩn, mã nội bộ `D`+băm(tên, vị trí, bán kính) nên các ca giống nhau gộp một địa điểm; dòng ẩn bị lọc khỏi danh mục, Excel, đánh dấu địa điểm đã lưu, `WorkLocation.displayCode()` = null; vẫn là vùng chấm công của ca; FE `shift/direct_location_dialog.dart`, `workLocationCreator`; test `WorkLocationTest.directLocationAtShift`)
V84 tách TÍNH NĂNG của system admin thành hai: `WORK_LOCATION` = Quản lý địa điểm (route `/work-locations/**`, quyền `WORK_LOCATION_VIEW` / `MANAGE`, loại Excel `work_location`) và `SHIFT_LOCATION` = Gắn địa điểm vào ca (giữ mã cũ: gán khi xếp ca, nhập trực tiếp, báo cáo, quyền `WORK_LOCATION_ASSIGN`; `/shifts/locations/direct`, `/shifts/assignments/*/location`, `/reports/work-locations`); công ty đã tắt `SHIFT_LOCATION` thì V84 tắt luôn `WORK_LOCATION` (mã mới không có trong `disabled_features` = bật). V85 quyền `WORK_LOCATION_ASSIGN` chỉ đòi `SHIFT_VIEW` (`required_rule`) để cấp được khi `WORK_LOCATION` tắt
V92 kiểm tra IP mạng khi chấm công (`companies.ip_check_enabled` / `allowed_ips`, `departments.allowed_ips`, `attendances.check_in|out_ip` + `_ip_result`; xem mục "Kiểm tra IP mạng")
V93 danh sách IP riêng của nhân viên (`employees.allowed_ips`)
V93 danh sách IP riêng của nhân viên (`employees.allowed_ips`), V94 chặn chấm công khi sai IP (`companies.ip_check_enforced`)
V95 ô giờ khi duyệt công (`attendances.snap_hour_minutes`: JSON phút thường / OT theo TỪNG Ô 1 GIỜ trên trục phút tuyệt đối từ 00:00 ngày công, khoá `"<giờ>"` (25 = 01–02h hôm sau), `"x"` = có phút không rõ giờ; `AttendanceCalculationService.applyBandSnapshot` luôn ghi, kể cả khi tính năng khung giờ tắt; tổng ô = đúng tổng `snap_*`; chưa dùng cho lương, công cũ chưa bù; kế hoạch chuyển khung giờ sang bậc lương theo giờ: xem lịch sử trao đổi / `docs/thiet-ke/khung-gio-tinh-cong.md`)
V96 khung giờ tính lương THEO BẬC LƯƠNG theo giờ (`salary_grade_bands`: bậc × khung (`time_band_id`, mã khung vẫn là danh mục `time_bands`) + giờ bắt đầu 0–23 / kết thúc +1..24 (>24 = qua nửa đêm) tròn giờ + đơn giá / giờ; migration chép từ `salary_grade_band_rates` và DỪNG nếu có khung không tròn giờ; `GET|PUT /api/v1/salary-grades/{id}/bands` (PAYROLL_VIEW + PAYROLL_CREATE, tính năng `TIME_BAND`; chỉ bậc `HOURLY`, không chồng giờ, mỗi mã khung một lần; `TimeBandService.saveGradeBands`). Lương (`PayrollService.putBandVars`): bậc có khung riêng + công có ô giờ (V95) → giờ chia theo khung của bậc (`HourSlotBands`), `<MÃ>_RATE` = giá của bậc, giờ ngoài mọi khung vào `BAND_OUTSIDE_HOURS` / `BAND_OUTSIDE_OT_HOURS` (công ty tự cộng bằng giá cơ bản trong công thức, hệ thống không tự cộng); công chưa có ô giờ vẫn đọc `snap_band_hours` + đơn giá khung cũ (chờ bù dữ liệu). Chưa làm: màn hình Bậc lương, Excel / gói AI cho khung theo bậc, bù ô giờ cho công cũ, gỡ `snap_band_hours` + `salary_grade_band_rates`)
V97 khung giờ khai thẳng trong bậc lương: `salary_grade_bands` có `code` + `name` thay `time_band_id` (chép từ `time_bands`), bỏ quyền `TIME_BAND_MANAGE`; bảng / cột cũ chờ gỡ (TODO: drop after deploy)
Bù ô giờ cho công đã duyệt cũ: `POST /api/v1/attendances/backfill-hour-minutes` {from, to (≤ 366 ngày), departmentId?, dryRun?} (ATTENDANCE_APPROVE + phạm vi phòng ban; KHÔNG duyệt lại: tổng phút lấy đúng từ `snap_*` đã chốt, chỉ khoảng giờ dựng lại từ dữ liệu chấm công; kỳ đã khoá vẫn bù; bỏ dòng đã có ô giờ / không có giờ; phút không rõ giờ vào ô `x` và được đếm ở `withUnknownMinutes`; nhật ký `ATTENDANCE_HOUR_BACKFILL`). Đã thử: xoá tạm ô giờ của 608 dòng rồi bù → khớp bản gốc 608/608; dry-run không ghi gì; chạy lại ghi 0 dòng.
V98 đơn giá giờ OT riêng của khung (`salary_grade_bands.ot_rate`, NULL = dùng đơn giá thường; chỉ hiện ở hộp Bậc lương khi công ty bật tăng ca; biến `<MÃ>_OT_RATE`, `BAND_OT_PAY` tính theo đơn giá OT của từng khung), V99 đơn giá giờ OT cơ bản của bậc (`salary_grades.base_ot_rate`, NULL = dùng đơn giá cơ bản; `SalaryGradeRequest.baseOtRate` + cờ `baseOtRateSet`; biến `BASE_OT_RATE` cho giờ OT ngoài mọi khung — công thức tự nhân với `BAND_OUTSIDE_OT_HOURS`; Excel bậc lương có cột "Đơn giá OT cơ bản", trống giữ, `-` bỏ)
→ Migration tiếp theo phải là **V100** (số `V{n}` của các nhánh phải nối tiếp nhau)

## Chạy nhiều bản API (11/2026 — nhánh `dev`; điều kiện triển khai ở `docs/runbook.md`, kết luận từng việc nền ở `docs/he-thong/kien-truc.md`)
- Backend chạy được nhiều bản sau cân bằng tải. **Việc nền / @Scheduled mới phải an toàn khi hai bản chạy cùng lúc**: ưu tiên (1) thao tác idempotent; (2) dấu "đã làm" ngay trên dữ liệu nghiệp vụ, chiếm bằng `UPDATE … SET cột = :at WHERE id = :id AND cột IS NULL` trong giao dịch riêng (`REQUIRES_NEW`), chỉ gửi khi cập nhật được 1 dòng (mẫu: `ShiftAssignmentRepository.claimShiftReminder|claimCheckInNotif|claimCheckOutNotif|claimAbsentAlert`); (3) không có cột sẵn thì `JobClaimService.tryClaim("tên-việc", "khoá-lượt")` (khoá gồm ngày / công ty). Việc đồng bộ trạng thái cần chạy lại khi bản chiếm bị chết thì KHÔNG chiếm lượt, để idempotent. Không thêm ShedLock (không cần phụ thuộc + bảng riêng).
- Đồng hồ trong job nền lấy qua bean `Clock` (`clock.withZone(zone)` khi cần múi giờ công ty) để test đặt giờ giả; test chạy trùng: `MultiInstanceSafetyTest` (nhiều luồng gọi cùng một job).
- IP máy gọi lấy ở MỘT chỗ: `com.bosskin.util.ClientIp.of(request)` / `.current()` (lõi). Không gọi `getRemoteAddr()` hay đọc `X-Forwarded-For` trực tiếp. App chỉ tự đọc header khi `app.client-ip.trust-forwarded-for` (`TRUST_FORWARDED_FOR`) bật VÀ `server.forward-headers-strategy` = `none`; với `native` (prod) Tomcat đã xử lý header nên luôn dùng `getRemoteAddr()`; không dùng `framework` (lấy phần tử đầu của header, giả được) (`ClientIpConfig.effectiveTrust`; đọc lại header = lấy phần client tự khai, giả được — test `ClientIpConfigTest`).
- Cân bằng tải: Vibe Host không có replica — dùng project nginx `infra/lb/` (biến `UPSTREAMS`, health check mỗi 5 giây, Host riêng từng bản) đặt trước nhiều project API; đã dựng + thử cục bộ nhưng CHƯA triển khai, hiện vẫn 1 bản API chạy thẳng (xem `docs/runbook.md`). Đổi `infra/lb/*` thì thử lại bằng 2 backend giả.
- Bộ đếm chống lạm dụng phải dùng chung giữa các bản: đăng nhập sai = `LoginAttemptService` (bảng `login_attempts`, V77), giới hạn tần suất mới = `RateLimiter.tryAcquire(xô, tối đa, giây)` (`rate_limit_hits`) — đừng thêm `ConcurrentHashMap` đếm lượt gọi. Còn trong bộ nhớ có chủ ý: `MapTileService` (ô bản đồ, tần suất cao), `AlertThrottle`.

## Đề nghị thanh toán & gói (V78, 13/11/2026 — nhánh `dev`; backend xong, giao diện chờ duyệt ảnh; thiết kế: `docs/thiet-ke/de-nghi-thanh-toan.md`)
- Sổ nội bộ của BossKin cho system admin (`/admin/billing/**`, package `com.bosskin.billing` ở lõi): bảng giá theo chức năng, gói của từng công ty, phiếu **Đề nghị thanh toán** `DN-<năm>-<nnnn>` (KHÔNG phải hoá đơn GTGT — hoá đơn điện tử phát hành ở hệ thống khác, chỉ ghi `einvoice_no` để đối chiếu). Không dùng từ nhân sự trong lõi: mã mục giá (GPS, lương…) là DỮ LIỆU do admin nhập, không viết cứng ở mã.
- Tiền = số nguyên đồng; thành tiền dòng = số người × đơn giá × số tháng; thuế (0 / 5 / 8 / 10 %) tính MỘT lần trên tổng, làm tròn nửa lên (`BillingMath`, MỘT nơi tính). Giá chép vào phiếu / gói nên đổi bảng giá không đổi phiếu cũ.
- Phiếu: NHÁP (sửa / xoá được, chưa có số) → ĐÃ GỬI (cấp số, chỉ sửa ghi chú + số hoá đơn điện tử) → ĐÃ THU (một lần, đúng tổng) | ĐÃ HUỶ. Thu phiếu gắn công ty đang dùng thử → công ty thành "đang sử dụng" qua `CompanyService.update` (có nhật ký `COMPANY_PLAN`), kỳ của gói kéo dài. Gói chỉ để theo dõi — hết kỳ KHÔNG tự khoá công ty.
- **Chứng từ không bị xoá theo công ty**: `payment_requests.company_ref_id` không phải khoá ngoại / không tên `company_id`, ba bảng phiếu nằm trong `CompanyPurgeService.SKIP`; `billing_subscriptions` có `company_id` nên đi theo công ty. Nhật ký thao tác của phiếu không gắn `company_id`. Phiếu chỉ giữ tên + MST + địa chỉ khách.
- In: `GET /admin/billing/requests/{id}/print` trả HTML (và `/pdf` tải PDF) (`PaymentRequestPrinter` dựng bằng khung in dùng chung — mục "Khung in dùng chung" bên dưới), web tải bằng token rồi mở blob để In / Lưu PDF — không thêm thư viện PDF. Số tiền bằng chữ `VnMoneyWords` (nay ở gói `print`).
- Nhắc thu tiền `BillingReminderService` (mỗi giờ 10h–20h, chủ đề `billing-due`, Discord, `NOTIFY_DISCORD_WEBHOOK_BILLING_DUE`): phiếu còn 3 ngày / đúng hạn / quá hạn 1, 7, 14 ngày; gói còn 7 ngày / hết kỳ; mỗi mốc một lần nhờ `JobClaimService`. Biến in phiếu `BILLING_*` ở `docs/runbook.md`.
- Giao diện Flutter (13/11/2026, đã duyệt ảnh): tab "Đề nghị thanh toán" ở /admin (`screens/admin/billing/`: Phiếu / Gói công ty / Bảng giá, `billing_repository.dart`, in qua `openHtmlInNewTab` ở `bosskin_core`); ảnh tư liệu `docs/hinh-anh/2026-11-13-de-nghi-thanh-toan/`.
- Chưa làm: seed bảng giá, thu nhiều lần, tự tạo phiếu kỳ sau, nhắc khách qua email, dòng "giữ chứng từ 10 năm" ở Chính sách bảo vệ dữ liệu (chờ chủ dự án duyệt). Test: `PaymentRequestTest`, `BillingMathTest`, `VnMoneyWordsTest` (gói `print`).

## Khung in dùng chung (16/11/2026 — nhánh `dev`)
- Mọi phiếu in (A4, HTML một tệp; web tải bằng token → mở blob → In / Lưu PDF, không thư viện PDF) dựng bằng `backend/core/.../print/`: `PrintPage` (đầu phiếu: logo, tiêu đề, cột số chứng từ, con dấu; thân: mục, khối chữ, bảng, bảng tổng, "bằng chữ"; chân trang), `PrintResponse.html(...)` (UTF-8, `no-store`, `nosniff` — controller trả phiếu in bằng hàm này) và `PrintResponse.pdf(bytes, tên tệp)` (tải về luôn, tên tệp được lọc chống chèn header), `PrintPdf.render(page)` (PDF A4 dựng ở máy chủ bằng openhtmltopdf + PDFBox 2.0.37, font Be Vietnam Pro Regular / Bold nhúng ở `resources/print/fonts` (OFL), chặn mọi tài nguyên ngoài trừ ảnh `data:`, không cần Chrome hay font hệ thống; phiếu dùng CSS riêng `PDF_CSS` vì bộ dựng không có flexbox / transform), `PrintFormat` (số nhóm theo ngôn ngữ, ngày dd/MM/yyyy), `PrintAssets.logoDataUri()` (logo ở `resources/print/logo.png`), `VnMoneyWords`. Khung KHÔNG nhận HTML thô: người gọi đưa chuỗi thuần, khung thoát ký tự cho mọi chuỗi (test `PrintPageTest`) — đừng tự ghép HTML / CSS cho phiếu mới.
- Module mới cần phiếu in: viết lớp `XxxPrinter` gọi `PrintPage.create(locale, tiêu đề tab).…render()`, chữ tĩnh theo khoá `<module>.print.*` ở `messages-<module>_vi|en.properties` (chữ chung của khung — nút In — là `print.button` ở messages-core); controller kiểm quyền như mọi API (phiếu in có thể chứa dữ liệu nhạy cảm) rồi `return PrintResponse.html(html)` (trang in) và / hoặc `return PrintResponse.pdf(PrintPdf.render(page), tên)` (tải PDF) — printer nên tách `page(...)` trả `PrintPage` để hai đường dùng chung. FE dùng lại `openHtmlInNewTab` (`bosskin_core`). Phiếu đầu tiên: Đề nghị thanh toán (`PaymentRequestPrinter`, đầu ra giống bản trước khi tách, chỉ khác thứ tự thẻ `<i><b>` ở "Bản nháp" và bỏ một dấu cách thừa ở tiêu đề tab).
- Bản PDF: phiếu Đề nghị thanh toán có `GET /admin/billing/requests/{id}/pdf` (tệp tên = số phiếu). `PrintPage.compact()` = bảng nhỏ 7,5pt cho bảng nhiều cột; `PrintPdf.renderAll(List<PrintPage>)` gộp nhiều phiếu một tệp (mỗi phiếu một trang); `PrintFile(bytes, tên)` + `PrintResponse.pdf(PrintFile)`; `PrintFormat.money(locale, số, mã tiền tệ)` (khớp `company_currency_utils.dart`).
- **Giấy tờ thuộc về công ty (phiếu lương, hợp đồng, bảng công…) không mang thương hiệu BossKin (chủ dự án đặt 16/11/2026):** không logo, đầu phiếu ghi TÊN CÔNG TY, chỉ một dòng ngắn ở chân trang (`print.poweredBy` = "Tạo bởi BossKin · bosskin.io.vn"). Chỉ giấy của chính BossKin (Đề nghị thanh toán) mới có logo + thông tin BossKin ở đầu phiếu. Phiếu mới của công ty: không gọi `.logo(...)`, thêm `print.poweredBy` vào chân trang.
- **Bộ nhớ đệm PDF trên kho tệp (16/11/2026):** mỗi loại PDF có thêm `.../pdf-link` (billing `/admin/billing/requests/{id}/pdf-link`, `/payrolls/{id}/pdf-link`, `/payrolls/payslips-pdf-link`, `/payrolls/self/{id}/pdf-link`, `/contracts/{id}/pdf-link`, `/attendances/timesheet-pdf-link`, `/attendances/self/timesheet-pdf-link`) trả `StorageLinkDTO` {url, expiresAt, fileName}; FE tải tệp bằng link (cùng cách tải tài liệu: `DocumentRepository.fetchLink` + `saveFileToDevice`) nên máy chủ không phải dựng / chuyển tiếp PDF. `PrintCacheService.pdfLink(công ty, loại, trang(s), tên tệp)` (lõi): khoá `documents/<công ty>/print/<loại>/<SHA-256 nội dung>.pdf` (`PrintPage.fingerprint()` gồm `PrintPdf.VERSION`) trong `DocumentStorageService` (S3 riêng tư hoặc local; link ký 5 phút) — chưa có thì dựng PDF rồi lưu (`storeAt`), có rồi thì chỉ ký link. Sửa dữ liệu = nội dung đổi = khoá mới, không cần xoá đệm; đổi font / CSS PDF → tăng `PrintPdf.VERSION`. **Phiếu KHÔNG được chứa thông tin đổi theo lần in (ngày giờ in…)** vì sẽ làm mã băm đổi mỗi lần (vì vậy chân trang không còn "In ngày"). Giấy của BossKin (không thuộc công ty) dùng công ty số 0 (không bị dọn theo công ty); công ty bị xoá dữ liệu → `deleteCompanyFiles` xoá cả `documents/<id>/print/`. `PrintCacheCleanup` 04:10 giờ VN xoá tệp đệm quá `app.print.cache-days` (30) ngày (`purgePrintCache` chỉ đụng `documents/<số>/print/`, chiếm lượt bằng `JobClaimService`). Quyền + phạm vi kiểm TRƯỚC khi xin link (link không tự kiểm quyền). Endpoint `/pdf` (trả byte, không đệm) vẫn còn cho client API. Test: `PrintCacheServiceTest` (thuần, kho local), tích hợp trong `PayslipPdfTest` / `DocumentPdfTest` / `PaymentRequestTest`.
- **PDF của nhân sự (16/11/2026, nhánh `dev`):** dùng đúng khung trên, mỗi loại một `*Printer` ở `backend/hrm/.../service` + chữ `payslip.print.*` / `contract.print.*` / `timesheet.print.*` ở `messages_vi|en.properties` (bản PDF theo ngôn ngữ request, tiền theo tiền tệ công ty). (1) **Phiếu lương** (`PayslipPrinter`, `PayslipPdfService`): `GET /payrolls/{id}/pdf` (`PAYROLL_VIEW` + phạm vi phòng ban, có dòng BH công ty đóng), `GET /payrolls/payslips-pdf?year&month&ids` (nhiều người một tệp, mỗi người một trang, tối đa 300, dùng chung `PayrollExcelService.scopedPayslips` nên cùng phạm vi với xuất Excel; nhật ký `PAYROLL_PDF`), `GET /payrolls/self/{id}/pdf` (`ATTENDANCE_SELF`, chỉ phiếu của mình và đã duyệt / chi trả — phiếu nháp hoặc của người khác = 404, không có dòng BH công ty). (2) **Hợp đồng** (`ContractPrinter`, `ContractPdfService`): `GET /contracts/{id}/pdf` (`CONTRACT_VIEW` + phạm vi qua `ContractService.get`) — BẢN TÓM TẮT dữ liệu (thông tin, điều khoản, phụ cấp, phụ lục), không phải mẫu hợp đồng pháp lý. (3) **Bảng công cá nhân** (`TimesheetPrinter`): `GET /attendances/timesheet-pdf?employeeId&from&to` (`ATTENDANCE_VIEW` + phạm vi, cùng kiểm tra với export-timesheet) và `GET /attendances/self/timesheet-pdf?from&to` (`ATTENDANCE_SELF`); tối đa 93 ngày (`error.attendance.pdf_range_invalid|93`); nhãn trạng thái / thứ dùng chung khoá `excel.enum.*` với file Excel. Test thuần: `PayslipPrinterTest`, `ContractPrinterTest`, `TimesheetPrinterTest`; tích hợp (cần Docker → CI): `PayslipPdfTest`, `DocumentPdfTest`. Chưa có nút trên giao diện ở các màn lương / hợp đồng / bảng công (chờ duyệt ảnh). Giới hạn đã biết: bản PDF không có chữ nghiêng (chỉ nạp font thường + đậm), chân trang cố định ở cuối vùng nội dung mỗi trang nên bảng dài nhiều trang có thể đè sát chân trang, chưa thử chạy trên image Alpine thật (đã kiểm: dựng PDF không nạp lớp font của AWT nên không cần fontconfig).
- Chưa có: phiếu in của nhân sự (phiếu lương, hợp đồng, giấy xác nhận), cỡ giấy khác A4 / in ngang, tiêu đề thương hiệu theo từng công ty (logo hiện là logo BossKin), nhiều trang tự ngắt bảng dài (trình duyệt tự ngắt, chưa lặp tiêu đề cột).

## Vận hành (Bước 2)
- Build frontend: `.github/workflows/frontend-build.yml` (job check → web; job apk chỉ chạy tay — Run workflow, tích ô apk — để tiết kiệm phút Actions, APK lỗi không chặn gói web; chạy khi push `main` + PR, commit mới huỷ lượt cũ cùng nhánh; Flutter ghim 3.47.6; APK ký bằng `android/key.properties` do CI tạo từ
  secrets `ANDROID_KEYSTORE_*`; thiếu thì ký debug). Gradle 8.14.3, AGP 8.11.1, Kotlin 2.2.20; Gradle heap 4G (`gradle.properties`).
- Web build với `--pwa-strategy=none` + nginx `no-cache` cho `index.html` / `main.dart.js` / `flutter_bootstrap.js`: sau mỗi lần triển khai chỉ cần tải lại trang là thấy bản mới (trước đây service worker giữ bản cũ, phải xoá dữ liệu trình duyệt).
- Runbook: `docs/runbook.md` (biến môi trường, deploy, rollback, sao lưu/khôi phục DB, sự cố). Đổi cách deploy/biến môi trường → sửa runbook.
- Deploy EB **chạy tay** (workflow_dispatch); push `main` chỉ chạy test. Gói: jar + Procfile + `.ebextensions`.
- Health: `GET /actuator/health` (công khai, không chi tiết); actuator khác bị chặn (SecurityConfig chain 0).
- Mã request: `RequestIdFilter` (header `X-Request-ID`, MDC `rid`, body lỗi `requestId`).
- Nhật ký thao tác: `audit/AuditService` — `audit.log("ACTION").entity(type, id).summary(...).detail(map).save()`.
  Thao tác nhạy cảm mới (sửa công, lương, quyền…) phải ghi nhật ký + thêm nhãn ở `audit_log_screen.dart` và l10n.
  Xem: `/api/v1/audit-logs` (quyền `AUDIT_VIEW`), `/admin/audit-logs` (system admin); FE màn `/audit-logs`.

## Thử nghiệm nội bộ (09/10/2026)
- Báo cáo `docs/pilot-2026-10.md`. Quy tắc rút ra: không tự duyệt/sửa/trả lương của mình (`error.payroll.cannot_process_own`);
  không duyệt công ngày không ca + không dữ liệu; đơn nghỉ nhiều ngày chỉ tính ngày có ca; báo cáo cần quyền xem module
  + phạm vi phòng ban (`ReportController.checkModule`); file báo cáo dùng khoá `excel.report.*`, `excel.enum.*`.
- S3: không có `AWS_ACCESS_KEY` → DefaultCredentialsProvider (IAM role trên EB).
- Bước A: duyệt hàng loạt `POST /api/v1/attendances/approve-bulk` {from,to,departmentId?} (≤ 62 ngày, lô 50 dòng/transaction,
  `entityManager.clear()` sau mỗi lô — phiên JPA open-in-view phình làm chậm dần). Chỉ duyệt ngày đã qua (hôm nay/tương lai → `notEnded`),
  bỏ dòng chấm thiếu một đầu vào/ra (`incomplete`, quản lý duyệt từng dòng). Nghỉ theo giờ trừ giờ nghỉ giữa ca
  (`LeaveService.hoursExcludingBreaks`); có lịch ca ±7 ngày mà ngày xin không có ca → `error.leave.no_shift_days`.
  Tổng quan: ô lương = kỳ gần nhất không còn phiếu nháp (`DashboardService.latestPayroll`).

## Nghỉ phép & lương (Bước 1)
- Quỹ phép tách theo loại: `leave_grants.leave_type_id` = loại được dùng; NULL = quỹ chung cho mọi loại trừ quỹ.
  Trừ quỹ riêng trước, rồi quỹ chung (`LeaveGrantRepository.findUsableGrantsForType`).
- L13 sổ trừ/hoàn `leave_ledger_entries`: mỗi lần trừ ghi phần đổi trên từng quỹ theo đơn gốc (đơn lẻ / đơn cha);
  hoàn phép đảo đúng các dòng đó (quỹ trừ sau hoàn trước). Đơn trước V8 không có sổ → hoàn theo cách cũ.
  API `GET /api/v1/leaves/ledger?employeeId=`; FE: hộp "Lịch sử phép" → tab "Sổ trừ/hoàn".
- Tổng khấu trừ thống nhất = GROSS − NET (`Payroll.totalDeduction`) cho phiếu lương, Excel, báo cáo.
- Lỗi công thức trả chi tiết: `error.formula.invalid|<chi tiết>`, `error.payroll.formula_evaluation_failed|<NV>|[biến] lý do`.

## Bảo mật tài khoản (Bước 1)
- Access token 30 phút (`JWT_EXPIRATION_MS`, mặc định 1800000), refresh 7 ngày; FE tự refresh khi 401. **Ghi nhớ đăng nhập lâu (V80, 14/11/2026 — nhánh `dev`):** công ty bật `companies.remember_login_enabled` (tính năng `REMEMBER_LOGIN` nhóm ACCOUNT do system admin bật / tắt cho công ty — tắt thì cả hai API 403 `feature_disabled` và phiên về 7 ngày; `GET|PUT /api/v1/company/login-policy`, cần `COMPANY_SETTING_MANAGE`, nhật ký `COMPANY_LOGIN_POLICY`) thì tài khoản tự chọn 30 / 90 ngày / vĩnh viễn (36500) ở `GET|PUT /api/v1/profile/remember-login` {days, password}, lưu `users.remember_login_days`, nhật ký `REMEMBER_LOGIN_SET`; `core/service/RememberLoginService.refreshTtlMs` quyết thời hạn refresh token ở đăng nhập + làm mới (trượt); công ty tắt / người dùng tắt thì phiên cũ hết hạn theo mức hiện tại; đổi mật khẩu thu hồi mọi phiên (`revokeAllByUserId`). Test `RememberLoginTest`.
- Chính sách mật khẩu `core/PasswordPolicy`: ≥ 8 ký tự, có chữ và số — áp ở tạo công ty, tạo NV, tạo tài khoản, import, đổi mật khẩu.
  FE dùng `isStrongPassword` (force_change_password_screen.dart) cho cùng quy tắc.
- `users.must_change_password`: tài khoản do người khác đặt mật khẩu → `true`; `JwtAuthFilter` chỉ cho `/api/v1/auth/*`,
  `GET /api/v1/profile`, `PATCH /api/v1/profile/password`, còn lại 403 `error.auth.password_change_required`.
  FE chuyển về `/change-password`. Test: `Fixture` gỡ cờ cho tài khoản test; seed tạo bằng mật khẩu tạm rồi đổi.
- Mã lỗi có tham số: `"error.x.y|a|b"` → FE thay `{0}`, `{1}` trong bản dịch (error_utils.dart).
- Hết phiên / không token → **401** `error.auth.unauthorized` (`security/RestAuthenticationEntryPoint` trong `SecurityConfig`), **403** = đã đăng nhập nhưng thiếu quyền. FE chỉ tự refresh khi 401 (`api_service.dart`);
  đừng bỏ entry point này — mặc định Spring trả 403 cho token hết hạn nên app để lâu sẽ báo 403 mãi. Test: `UnauthorizedStatusTest`.

## Công thức lương dùng chung (23/10/2026)
- Chỉ một nơi tính: `FormulaEngine` + `PayrollService.computePayroll` (tạo phiếu tháng / khoảng ngày, tính lại, sửa tay phiếu nháp đều đi qua). Chỉ một nơi kiểm tra: `FormulaValidationService` (`validateFormula`, `validateGlobalVariables`) — màn "kiểm tra" và lúc lưu dùng chung, không copy ở controller.
- Danh mục biến: mọi biến trong `ALLOWED_VARIABLES` phải có trong `SYSTEM_VARS` (hiện ở tab Biến số + file Excel) và có `var.desc.<tên>` vi + en (test `FormulaCatalogTest`). Thêm biến hệ thống mới → thêm vào cả hai + hai file messages.
  Tên biến Global không được trùng biến hệ thống: `FormulaEngine.isSystemName` (dùng ở tạo biến và nhập Excel); riêng `OVERRIDABLE_VARS` (`SOCIAL_INS`, `HEALTH_INS`, `UNEMPLOYMENT_INS`, `TOTAL_INSURANCE`, `PIT`) công ty được định nghĩa lại bằng biến Global cùng tên (tab Biến số chỉ hiện bản của công ty).
- Công chuẩn: `WorkCalendarService.standardDaysOf` dùng chung cho biến `STANDARD_WORK_DAYS` của phiếu lương và ước tính chi phí bậc lương tháng ở Tổng quan (theo lịch làm việc của kỳ lương chứa ngày công, `PayrollPeriod.containing`). Test `FormulaConsistencyTest`.
- **Chi phí theo ngày ở Tổng quan (18/11/2026)**: `DashboardService.buildGradeBreakdown` gọi `PayrollService.dayGross(nhân viên, ngày, nền)` — chạy công thức lương của bậc (theo mốc công tác ở cuối kỳ lương chứa ngày, như phiếu) trên KỲ chứa ngày nhưng chỉ với công của ngày đó (bộ lọc công `attendanceFilter` của `computePayroll`), rồi trừ "nền" của cùng (nhân viên, kỳ) khi không có công nào (phụ cấp / thưởng / lương sản phẩm cố định theo kỳ nên không bị tính lặp mỗi ngày). Chỉ là phần do CÔNG của ngày tạo ra (GROSS), không gồm khoản cố định theo kỳ, thuế, BH. Lỗi cấu hình (chưa có công thức, thiếu đơn giá khung giờ…) thì quay về ước tính theo giờ công như trước. Một lượt phân tích mở MỘT giao dịch đọc (`@Transactional(readOnly = true)` ở `getAnalytics`) và bộ nhớ tạm `DAY_MEMO` (`beginDayCostScope` / `endDayCostScope`: công thức, lịch, hợp đồng, KPI… của từng (nhân viên, kỳ) chỉ truy vấn một lần; đo trên dữ liệu mẫu 42 ngày × 31 nhân viên: 20.376 → 824 câu truy vấn, 11,6 → 1,1 giây). Thêm chỗ đọc dữ liệu mới vào `computePayroll` → bọc `memo(...)` nếu phụ thuộc kỳ + nhân viên. Test `FormulaConsistencyTest.dashboardCostFollowsPayrollFormula`.

## Ca làm (Mốc 2b)
- `WorkShift.shiftType`: `FIXED` | `FLEXIBLE` (linh hoạt: `requiredMinutes` trong khung `startTime–endTime`, thiếu giờ = LATE).
  Loại ca và số phút được snapshot vào `shift_assignments` như giờ ca.
- Tối đa `WorkShiftService.MAX_SHIFTS_PER_DAY` = 4 ca/ngày; kiểm tra chồng giờ dùng `validatePlacement`.
- Mẫu xoay ca `shift_rotations` (`/api/v1/shift-rotations`, sinh phân ca `/{id}/generate`), đổi/nhường ca
  `shift_swap_requests` (`/api/v1/shift-swaps`, quyền duyệt `SHIFT_SWAP_APPROVE`). Màn FE: tab "Xoay ca" ở Ca làm, màn "Đổi ca".

## Ngày lễ & lịch làm việc (Bước J)
- V14: `holidays` (`company_id` NULL = mẫu hệ thống theo năm; `type` HOLIDAY | COMPENSATORY | SWAP_WORKDAY, `paid`; unique `(company_key, date_key)`),
  `work_calendars` (`week_pattern` 7 ký tự T2→CN: F cả ngày / H nửa ngày / O nghỉ, mặc định `FFFFFOO`; ≤ 1 lịch `is_default`/công ty),
  `departments.work_calendar_id`, `companies.standard_days_from_calendar`, `payrolls.standard_work_days` decimal(5,2).
- Copy-on-write: công ty chưa chỉnh năm nào thì dùng mẫu năm đó; lần thêm/sửa/xoá đầu tiên chép mẫu năm đó sang công ty.
  System admin sửa mẫu ở `/admin/holidays` (tab "Ngày lễ mẫu"). Mẫu 2026–2027: ngày liền kề 2/9, nghỉ bù / hoán đổi phải đối chiếu thông báo hằng năm.
- Lịch của NV: lịch phòng ban → phòng cha → mặc định công ty (`WorkCalendarService`, snapshot `CalendarView`). Không viết cứng T7/CN nữa.
- API `/api/v1/holidays` (?year, CRUD, export, preview-import/import theo ngày, cột "Xóa (x)"), `/api/v1/work-calendars` (CRUD, `default`,
  `departments`, `view?from&to` — đọc được với CALENDAR_VIEW / SHIFT_VIEW / ATTENDANCE_VIEW / ATTENDANCE_SELF). Quyền `CALENDAR_VIEW`/`CALENDAR_MANAGE`.
  Nhật ký `HOLIDAY_*`, `HOLIDAY_TEMPLATE_*`, `WORK_CALENDAR_*`.
- Lương: bật "Công chuẩn theo lịch làm việc" → `STANDARD_WORK_DAYS` = F 1 / H 0,5, SWAP_WORKDAY +1, lễ có lương + trọng số thứ đó, lễ không lương 0;
  tắt → số cố định như cũ. Biến `HOLIDAY_DAYS`, `HOLIDAY_OT_HOURS`. Ví dụ 11/2026 lịch mặc định = 21 (24/11 nghỉ có lương), `FFFFFHO` = 23.
- Đơn nghỉ 1 ngày vào ngày lễ nghỉ → `error.leave.holiday`; đơn nhiều ngày bỏ qua ngày lễ nghỉ. Sinh xoay ca có `skipHolidays`.
- FE: Cài đặt công ty có tab "Chung" + "Lịch làm việc" (cần CALENDAR_VIEW); lưới ca và bảng công tô màu ngày lễ / ngày nghỉ (`holidayName`).
  Test: `WorkCalendarTest`.

## Quá trình công tác & quản lý trực tiếp (Bước K)
- V15: `employee_job_histories` (mỗi dòng = ảnh chụp phòng ban / chức vụ / bậc lương / quản lý từ `effective_from`; `change_type`
  HIRE | TRANSFER | PROMOTION | SALARY_CHANGE | MANAGER_CHANGE | OTHER; `applied`), `employees.manager_id`, `companies.approval_mode`
  (PERMISSION mặc định | MANAGER_THEN_HR), `manager_approved_by/_at/_note` trên `leave_requests`, `attendance_requests`, `shift_swap_requests`
  (interface `ManagerApprovable`), `payrolls.department_id/_name`.
- `JobHistoryService`: dòng hiện hành = mới nhất ≤ hôm nay, `sync()` chép vào `employees`; `@Scheduled` 00:05 VN `applyDue()` áp mốc tới ngày.
  Tạo NV ghi HIRE; sửa form / import đổi 1 trong 4 trường → `recordIfChanged` ghi mốc hôm nay. Chỉ xoá mốc chưa tới ngày
  (`error.job_history.past_readonly`). Quản lý: cùng công ty, không tự quản lý, không vòng (`error.employee.manager_*`). Nhật ký `JOB_HISTORY_*`.
- Nghỉ việc **không xoá** NV (13/10/2026): `POST /api/v1/employees/{id}/resign` {leaveDate ≤ hôm nay, ≥ ngày vào làm} → INACTIVE,
  khoá tài khoản, `clearManager`, gỡ phân ca sau ngày nghỉ chưa có công (`WorkShiftService.removeAssignmentsAfter`); `/reinstate` mở lại.
  Nhật ký `EMPLOYEE_RESIGN` / `EMPLOYEE_REINSTATE`. `DELETE /employees/{id}` vẫn là xoá mềm (ẩn hẳn), FE không gọi nữa.
- `EmployeeDTO.UpdateRequest.managerId` có cờ "đã gửi": không gửi = giữ, gửi null = bỏ quản lý. Lưu ý PUT nhân viên không gửi
  `positionId` / `salaryGradeId` thì hai trường đó bị xoá (hành vi cũ).
- Lương: `effectiveOn(emp, period.to())` → phòng ban + bậc (mốc chưa có bậc → bậc hiện tại); phiếu lưu phòng ban; Excel / báo cáo / lọc phòng ban
  dùng `COALESCE(p.departmentId, e.department.id)`.
- Chế độ duyệt (`ManagerApprovalService`): bật MANAGER_THEN_HR + NV có quản lý còn làm → HR duyệt cuối bị 409 `error.approval.manager_pending`
  tới khi quản lý duyệt (người duyệt chính là quản lý → ghi luôn 2 bước). Quản lý dùng `/api/v1/team-approvals` (GET, `/count`,
  `POST /{LEAVE|ATTENDANCE|SWAP}/{id}/approve|reject`), quyền theo quan hệ quản lý; từ chối đơn nghỉ hoàn phép. Báo đẩy FCM cho quản lý khi có đơn
  (`FcmService.sendSimple`). Nhật ký `MANAGER_APPROVE` / `MANAGER_REJECT`.
- API `/api/v1/employees/{id}/job-histories` (GET EMPLOYEE_VIEW, POST + EMPLOYEE_UPDATE), `DELETE /api/v1/employees/job-histories/{id}`,
  `/api/v1/org-chart` (EMPLOYEE_VIEW, lọc phạm vi).
- FE: hộp "Quá trình công tác" (`employee/job_history_dialog.dart`, nút ở danh sách NV), `ManagerDropdown` trong form NV, màn `/org-chart`
  (`employee/org_chart_screen.dart`), màn `/team-approvals` (menu chỉ hiện khi `TeamApprovalService.visible`), `StatusBadge.managerStep`
  ở danh sách đơn nghỉ / sửa công / đổi ca, chọn chế độ ở Cài đặt công ty. Test: `JobHistoryTest`.

## Hợp đồng lao động (Bước L)
- V16: `labor_contracts` (DRAFT | ACTIVE | TERMINATED; "hết hạn" = ACTIVE có `end_date` < hôm nay, không lưu; unique `contract_no_key` theo công ty),
  `contract_appendices` (trường NULL = giữ giá trị trước; `overrides_allowances` thay cả bộ phụ cấp), `contract_allowances`
  (`appendix_id` NULL = phụ cấp gốc; `code` → biến `ALLOWANCE_<code>`, cờ `insurable` / `taxable`), `companies.contract_expiry_warning_days` (30).
  Migration chuyển mỗi NV có `contract_salary` > 0 thành HĐ INDEFINITE ACTIVE `HD-<mã NV>` từ ngày vào làm.
- `ContractService`: kiểm loại (FIXED_TERM ≤ 36 tháng, INDEFINITE không có ngày kết thúc, PROBATION / SEASONAL cần ngày kết thúc),
  chặn 2 HĐ không nháp chồng ngày (`error.contract.overlap|<số HĐ>`), phụ lục phải sau ngày bắt đầu và trong thời hạn.
  Chấm dứt: `termination_date` = ngày làm cuối. Nhật ký `CONTRACT_*`.
- `employees.contract_salary` **chưa xoá** (chờ chủ dự án đồng ý): dự phòng cho NV chưa có HĐ, tự đồng bộ = lương HĐ hiệu lực hôm nay
  (`syncEmployeeSalary` khi lưu HĐ / phụ lục và `dailyJob` 07:30 VN). NV đã có HĐ không nháp → PUT nhân viên đổi lương = 409
  `error.contract.salary_managed_by_contract`; import NV bỏ qua cột lương HĐ.
- Lương (`ContractService.payTerms`): `CONTRACT_SALARY` = bình quân lương từng đoạn theo công chuẩn lịch (`calendar.periodDays`), ngày không có HĐ
  bỏ qua; `INSURANCE_SALARY` (mức riêng hoặc lương + phụ cấp đóng BH, ở ngày cuối kỳ có HĐ) → `INSURANCE_BASE` / `UNEMPLOYMENT_BASE`;
  `ALLOWANCE_<mã>`, `CONTRACT_ALLOWANCE`, `TAXABLE_ALLOWANCE`, `NON_TAXABLE_ALLOWANCE`. Không có HĐ → như cũ. `FormulaEngine` nhận mọi
  `ALLOWANCE_*` (thiếu = 0); mã `MANUAL` cấm (trùng `ALLOWANCE_MANUAL`).
- Cảnh báo: `/expiring?days=` (ACTIVE kết thúc ≤ hôm nay + N hoặc đã quá hạn, NV chưa nghỉ, chưa có HĐ nối tiếp không nháp), mục
  `contractExpiring` ở `/dashboard/risks` (khi có CONTRACT_VIEW), FCM cho tài khoản có CONTRACT_VIEW khi còn đúng N / 7 / 0 ngày.
- API `/api/v1/contracts` (CONTRACT_VIEW + phạm vi; sửa CONTRACT_EDIT; xoá CONTRACT_DELETE), `/{id}/activate`, `/{id}/terminate`,
  `/{id}/appendices`, `/appendices/{id}`, `/export` (sheet hợp đồng + sheet phụ cấp), `/preview-import`, `/import` (sheet 2 vắng = giữ phụ cấp).
- FE: màn `/contracts` (`screens/contracts/`), `DateField` (widgets), `ManagerDropdown(allowNone: false)` để chọn NV, `formatMoney`
  (text_utils), ô báo trước ở Cài đặt công ty. Mã lỗi lồng (`error.contract.import_row|HD|error.contract.overlap|HD0`) được
  `error_utils` dịch đệ quy. Test: `ContractTest`.
- Chủ dự án chọn **giữ** `employees.contract_salary` và `salary_histories` (10/10) — không xoá.

## Thuế & bảo hiểm của nhân viên (Bước M)
- V17: `employees.tax_code`, `social_insurance_no`, `health_insurance_place`, `insurance_join_date`; `employee_dependents` (quan hệ
  CHILD/SPOUSE/PARENT/OTHER, `deduction_from` / `deduction_to` lưu ngày 01, NULL = chưa kết thúc; `registration_status`
  NOT_REGISTERED không tính, PENDING / REGISTERED được tính; xoá mềm); `companies.employer_*_rate` (0.175 / 0.03 / 0.01);
  `payrolls.dependents`, `employer_social_ins`, `employer_health_ins`, `employer_unemployment_ins`.
- Che dữ liệu (đóng một phần D5): `core/SensitiveData` — thiếu `EMPLOYEE_SENSITIVE_VIEW` (chỉ cấp sẵn cho Admin) thì CCCD, số tài khoản,
  MST, sổ BHXH (cả MST / CCCD người phụ thuộc) trả `****1234` ở `EmployeeService.toResponse`, Excel NV (2 đường), báo cáo.
  Gửi lại đúng bản che khi PUT / import → giữ giá trị cũ (`SensitiveData.incoming`). Job nền (không có người dùng) xem đủ.
- API `/api/v1/dependents?employeeId=` (EMPLOYEE_VIEW + phạm vi), POST / PUT / DELETE (EMPLOYEE_UPDATE, nhật ký `DEPENDENT_*`),
  `/self` (NV xem ở Hồ sơ, không che). Lỗi `error.dependent.invalid_period|not_found|employee_change`.
- Lương: `DEPENDENTS` = `DependentService.countDeductible(employeeId, YearMonth(năm, tháng phiếu))`; lương đóng BH có sàn
  `INSURANCE_FLOOR` = lương tối thiểu vùng khi `INSURANCE_SALARY` > 0; BH công ty đóng = `INSURANCE_BASE` × tỷ lệ (BHTN dùng
  `UNEMPLOYMENT_BASE`), không vào NET. Cài đặt công ty `payroll.employer{Social,Health,Unemployment}Percent` (%, 0–50,
  `error.company.employer_rate_invalid`).
- Báo cáo: lương thêm cột "BH công ty đóng" + "Tổng chi phí"; `/reports/insured-employees` (NV đang làm có ngày tham gia BH hoặc số sổ),
  `/reports/dependents` (EMPLOYEE_VIEW + phạm vi phòng ban).
- FE: mục "Thuế & bảo hiểm" ở form NV, hộp `employee/dependents_dialog.dart` (nút ở danh sách NV), `profile/my_dependents_card.dart`,
  `PayslipTaxInfo(showEmployerCost:)`, 3 ô tỷ lệ ở Cài đặt công ty, 2 báo cáo mới. Test: `DependentTest`.

## Tài liệu nhân sự (Bước N)
- V18: `document_types` (theo công ty, mã unique qua `code_key`, `required`, `has_expiry`; 6 loại mặc định — công ty mới do
  `DocumentService.createDefaultTypes` cấp trong `CompanyService.create`), `employee_documents` (`file_key` không phải URL, ngày cấp /
  hết hạn, `contract_id` phải cùng NV, `status` PENDING/APPROVED/REJECTED, xoá mềm). Quyền `EMPLOYEE_DOCUMENT_VIEW` (phạm vi phòng ban) /
  `EMPLOYEE_DOCUMENT_EDIT`, cấp sẵn cho Admin.
- File riêng tư: `DocumentStorageService` — `app.documents.storage` `s3` (presigned GET) | `local` (thư mục, link
  `/api/v1/public/document-files?t=` ký HMAC bằng `jwt.secret`); trống = s3 khi có bucket. TTL `link-ttl-seconds` (300).
  Test chạy `local`. Không dùng `UploadController` / URL công khai cho giấy tờ cá nhân. PDF / ảnh / Word ≤ 10 MB.
- API `/api/v1/document-types`, `/api/v1/employee-documents` (+ `/pending`, `/expiring?days=`, `/missing`, `/{id}/link`,
  `/{id}/approve|reject`, `/self`, `/self/{id}/link`, `DELETE /self/{id}` khi còn chờ). Nhật ký `DOCUMENT_TYPE_*`, `DOCUMENT_UPLOAD|UPDATE|
  DELETE|APPROVE|REJECT|VIEW` (mỗi lần lấy link). NV tự gửi = PENDING, không tự duyệt bản của mình (`error.document.cannot_review_own`).
- Sắp hết hạn: bản đã duyệt hết hạn muộn nhất mỗi NV × loại, trong `companies.contract_expiry_warning_days`; Tổng quan
  `documentExpiring`; báo đẩy 07:35 (N / 7 / 0 ngày). Thiếu bắt buộc: chưa có bản đã duyệt còn hạn.
- FE: `widgets/document_widgets.dart` (`DocumentTile`, `DocumentUploadDialog`, `downloadDocument`), `employee/employee_documents_dialog.dart`,
  màn `/documents` (`screens/documents/`), `profile/my_documents_card.dart`; `pickDocumentFile()` (web: PDF / ảnh / Word, mobile: ảnh).
  Test: `DocumentTest` (`Api.uploadWith`, `Api.rawGet`).

## Dọn mục còn mở trước UAT (O–Q, 10/10/2026)
- Mã NV: `EmployeeCodeService.next(companyId)` (bảng `employee_code_counters`, V19; `SELECT … FOR UPDATE`, cần transaction của người gọi —
  `Propagation.MANDATORY`), dạng `<mã công ty>00001` (V22, trước là `EMP00001`), bỏ qua mã đã dùng kể cả NV đã xoá. Không dùng `count + 1` nữa. Cột tên `last_seq`
  (`last_value` là từ khoá MySQL 8).
- Phòng ban: đổi cha chặn chọn con / cháu (`error.department.parent_cycle`), `recomputeLevels(companyId)` sau mỗi lần đổi cha; import gắn cha ở
  bước sau (thứ tự dòng tuỳ ý), chặn vòng (`error.import.department_cycle|mã`), không xoá phòng còn NV (`error.import.department_has_employees|mã|số`).
  Đếm NV theo phòng: `EmployeeRepository.countByDepartment` (GROUP BY), không dùng `d.getEmployees().size()` trong danh sách.
- Excel (`util/ExcelText`): cột chữ xuất định dạng Text ("@", cả default column style), đọc ô số theo định dạng "000…" giữ số 0;
  `EmployeeDTO.ImportRow.setPhone/setIdentityCard` tự bù số 0 (SĐT 9 số, CCCD 10–11 số, CMND 8 số).
- Mật khẩu: `PasswordPolicy.generate(n)` (dùng chung với system admin). Import để trống mật khẩu → ngẫu nhiên. `POST /api/v1/users/{id}/reset-password`
  (USER_MANAGE + phạm vi, không cho chính mình `error.user.cannot_reset_self`) trả `{password}`; `POST /api/v1/users/initial-passwords` trả file Excel
  mật khẩu tạm cho tài khoản còn `must_change_password` (`error.user.no_pending_accounts`). Nhật ký `USER_RESET_PASSWORD`, `USER_ISSUE_INITIAL_PASSWORDS`.
  FE: chìa khoá trên thẻ người dùng + nút "Xuất mật khẩu tạm" ở tab Người dùng (`roles_screen.dart`).
- Yêu cầu sửa hồ sơ: lọc / đếm / duyệt theo phạm vi `EMPLOYEE_UPDATE`, không tự duyệt (`error.profile.cannot_process_own`), lưu `old_*` + `processed_at`;
  đơn đã duyệt trả `current*` = giá trị trước khi duyệt. Nhật ký `PROFILE_EDIT_APPROVE` / `PROFILE_EDIT_REJECT`.
- Phân ca: `GET /shifts/assignments` lọc theo phạm vi SHIFT_VIEW (`WorkShiftService.inShiftScope`), `/assignments/employee/{id}` ngoài phạm vi 403.
  Ca lấy `findByCompanyIdAndActiveTrue`, không `findAll()`.
- Phạm vi phòng ban gửi lên (vai trò, người dùng): `DeptScopeService.requireValidScopeIds` — chỉ phòng của công ty hoặc -1/-2/-3.
  Danh sách người dùng: `UserRepository.findForListing` + `UserPermDeptScopeRepository.findScopesMaps` (theo lô).
- Chưa làm (chờ chốt): job dọn phiên / nhật ký / file tạm (D12), chia tỷ lệ bậc lương giữa kỳ (L17), phân trang báo cáo (D10).
- Test FE: `apps/hrm/test/` (`flutter test`, CI frontend-build) — `AuthService.debugSetUser`, `debugLookupServerKey` chỉ cho test.
  Mã lỗi backend mới phải có bản dịch vi + en: `tools/ci/check_error_keys.py` (CI backend) và `error_translations_test.dart`.
- Diễn tập sao lưu / khôi phục: `tools/ops/backup_restore_drill.sh` (runbook mục 5). Kịch bản nghiệm thu: `docs/uat-kich-ban.md`.

## Định danh công ty (V22, 13/10/2026)
- `core/CompanyIdentity`: mã công ty 2–12 ký tự `[A-Z][A-Z0-9]` = **tiền tố mã NV** (`EmployeeCodeService` cấp `<MÃ>00001`); khi tạo không trùng
  và không là tiền tố của mã khác (`error.company.code_prefix_conflict|mã`); sửa công ty (`UpdateCompanyRequest`) không đổi mã (`error.company.code_immutable`).
- Đuôi email `companies.domain` bắt buộc khi tạo, chuẩn hoá chữ thường bỏ "@", unique (`error.company.domain_duplicate|đuôi`); đổi đuôi khi còn tài khoản
  đuôi cũ → `error.company.domain_accounts_mismatch|đuôi|số`. Mọi tài khoản mới (admin đầu, tạo NV, `POST /users`, import Excel) phải `…@domain`
  (`error.email.domain_mismatch|đuôi`); mã NV nhập tay phải bắt đầu bằng mã công ty (`error.employee.code_prefix|MÃ|mã`). Đồng bộ tài khoản từ NV bỏ qua email sai đuôi.
- Đăng nhập trả `companyCode` / `companyDomain` (FE `AuthUser`); FE kiểm bằng `core/utils/company_identity_utils.dart`. Hộp "Sửa công ty" ở /admin (mã chỉ xem).
- Danh mục khác (phòng ban, ca, loại phép, bậc lương…) mã unique theo công ty, tra cứu luôn lọc `company_id` — không gắn tiền tố.
- Test: `Fixture.newCompany()` đặt đuôi `<mã>.test`, dùng `c.email("x")`; `CompanyIdentityTest`.

## Đăng ký lịch làm việc (V23, 14/10/2026)
- Thiết kế + quyết định của chủ dự án: `docs/thiet-ke/dang-ky-ca.md`. Công ty bật / tắt (`companies.shift_registration_enabled`, cài đặt
  `shiftRegistration.enabled`); tắt → API 403 `error.shift_registration.disabled`, FE ẩn menu / tab qua `CompanyFeatureService`.
- `shift_registration_rounds` (DRAFT | OPEN | CLOSED, ≤ 62 ngày, phòng ban + phòng con, hạn chót tự đóng — job 5 phút, hai đợt chung phòng không chồng ngày)
  + `shift_registrations` (`kind` SHIFT | CUSTOM | ANY = rảnh cả ngày, ≤ 2 khung / ngày, PENDING | APPROVED | REJECTED, `assignment_id`).
- Quyền `SHIFT_REGISTRATION_SELF` (vai trò mặc định "Nhân viên") / `SHIFT_REGISTRATION_MANAGE` (cần `SHIFT_VIEW`, phạm vi phòng ban theo SHIFT_VIEW).
- Duyệt theo ngày `POST /shift-registration-rounds/{id}/days/{date}/approve {anyShiftId?}` hoặc từng ô → `WorkShiftService.assign`
  (mỗi ô một giao dịch, lỗi trả trong `skipped`); không tự duyệt của mình. Đăng ký chỉ là nguyện vọng, quản lý vẫn xếp ca bình thường.
- `ShiftRegistrationService`, `ShiftRegistrationController`; FE `shift/shift_registration_tab.dart` (tab "Đăng ký lịch" ở Ca làm),
  `shift/my_shift_registration_screen.dart` (`/shift-registration`), `core/utils/shift_registration_utils.dart`. Test: `ShiftRegistrationTest`.
- Chưa làm: xuất Excel lưới, nhắc trước hạn chót, ảnh trợ giúp, đợt mẫu trong seed.

## Tính năng theo công ty (V26, 15/10/2026; thay gói chức năng V24)
- **Màn Xuất / Nhập Excel chỉ hiện và chỉ cho dùng loại dữ liệu của tính năng đang bật (31/10/2026):** `ExcelModulePermissions.canExport/canImport` kiểm thêm `enabled(user, type)` = tính năng của loại (`featureOf`, MỘT bảng dùng chung với gói AI) còn bật VÀ công tắc riêng của công ty (KPI, sản phẩm, quy trình, khung giờ, địa điểm, đăng ký lịch; `User.isSwitchOff`, JwtAuthFilter nạp sẵn qua `Company.inactiveSwitchSet`) còn bật. Tắt → không có trong `/excel/meta`, xuất / nhập / tải file mẫu bị 403, FE ẩn ô chọn (`excel_import_export_screen`). Thêm loại Excel mới thuộc tính năng → thêm vào `featureOf` (+ công tắc nếu có). Test: `ExcelFeatureFilterTest`.
- System admin bật / tắt **46 tính năng** cho từng công ty ở hộp "Sửa công ty" (/admin), chia nhóm, có hiệu lực ngay; tiền tính ngoài app (app chỉ giữ công tắc).
  `core/CompanyFeatures` (danh mục + "cần"), `companies.disabled_features` (NULL = bật hết), nhật ký `COMPANY_FEATURES`. Lõi (nhân viên, phòng ban, phân quyền,
  cài đặt, tổng quan, nhật ký, bảo mật) luôn có. Thiết kế + danh mục: `docs/thiet-ke/goi-chuc-nang.md`; cơ chế chặn: `docs/he-thong/phan-quyen.md`.
- Chặn 3 lớp: `User.getPermissions()` bỏ quyền gắn riêng tính năng tắt; `security/FeatureRouteInterceptor` + `core/FeatureRoutes` (bảng đường dẫn → tính năng, gộp từ `FeatureModule.routes()`; bảng của nhân sự ở `hrm/HrmFeatureModule`) trả 403
  `error.company.feature_disabled`; nghiệp vụ / job tự kiểm `CompanyFeatures.require(user|company, F)`. **Thêm API mới thuộc tính năng → thêm dòng vào `routes()` của module chứa tính năng đó (nhân sự: `HrmFeatureModule`)**;
  thêm tính năng → `features()` của module (+ hằng mã, nếu entity lõi cần) + `company_feature_utils.dart` + nhãn vi / en (CI `tools/ci/check_features.py` kiểm khớp). `ATTENDANCE_SELF` là quyền chung, thuộc `ATT_SHEET`.
- Tính năng `PDF_EXPORT` (nhóm Tiện ích, 16/11/2026): tắt → mọi API tải PDF của nhân sự (`/payrolls/**/pdf|pdf-link`, `payslips-pdf*`, `/contracts/**/pdf*`, `/attendances/**/timesheet-pdf*`) 403 `feature_disabled` (dòng đầu bảng `routes()` của `HrmFeatureModule`, khớp theo thứ tự nên đứng trước dòng chung) và FE ẩn các nút Tải PDF (`hasFeature('PDF_EXPORT')`); mặc định bật. Phiếu Đề nghị thanh toán của system admin không bị chặn. Test `PdfExportFeatureTest`.
- Màn Phân quyền ẩn quyền của tính năng tắt (`GET /roles/permissions` lọc theo công ty); lưu vai trò / quyền riêng giữ nguyên quyền + phạm vi đang bị ẩn (`keepHiddenFeaturePermissions`).
- Tương thích app cũ: đăng nhập / làm mới trả `features` và `modules` (7 gói V24 = tính năng gốc còn bật); `PUT /admin/companies/{id}` nhận `features` hoặc `modules`.
- FE: `AuthUser.hasFeature`, `routeFeature` (nav_access), Cài đặt công ty ẩn mục của tính năng tắt, app lấy lại quyền + tính năng (`AuthService.syncPermissions`, qua refresh token)
  khi mở app và khi API trả 403 `error.permission.denied` / `module_disabled` / `feature_disabled` (tối đa 1 lần / phút). Màn lõi không gọi API của tính năng khi thiếu quyền
  (vd. Nhân viên chỉ tải bậc lương khi có `PAYROLL_VIEW`).
- Cài đặt của tính năng tắt = tắt: backend dùng `Company.xxxActive()` / `effectiveApprovalMode()` thay vì đọc cờ thô; lương, job nền, thẻ Tổng quan nhắc hợp đồng / tài liệu đã theo tính năng. Còn lại (giai đoạn 2): lịch + ngày lễ khi `CAL_*` tắt, thẻ Tổng quan khác, ẩn nút / tab trong các màn còn lại — xem `docs/thiet-ke/goi-chuc-nang.md`.

## Giờ chấm công dạng datetime (V27, 15/10/2026)
- `attendances.override_check_in/out` là `datetime(6)` (trước là `time`): giờ sửa tay lưu đủ ngày. Giờ công tính trên trục phút tuyệt đối từ 00:00 ngày công
  (`AttendanceCalculator.calculate(…, int checkIn, int checkOut, …)`), hợp lệ khi 0 < ra − vào < 24 giờ; không còn đoán "ra nhỏ hơn vào là qua đêm".
- `core/AttendanceTimes` chọn ngày cho giờ chỉ có HH:mm (`resolveIn/resolveOut`: có ca theo khung ca; không ca ra ≤ vào → +1 ngày). Entity giữ getter/setter
  `LocalTime` tương thích; dòng bảng công / theo ngày trả `checkIn/checkOut/checkInRaw/checkOutRaw/overrideCheckIn/overrideCheckOut` dạng
  `yyyy-MM-ddTHH:mm` (đủ ngày, không có trường offset riêng). FE (`data/models/attendance.dart`) tách "HH:mm" + số ngày lệch so với ngày công và hiện "+N"
  nhỏ phía trên giờ bằng `widgets/day_offset_text.dart`. Lỗi `error.attendance.override_range_invalid`.
- V27 xoá cột cũ → quay lại bản API cũ cần khôi phục DB: **sao lưu DB trước khi deploy**. Test: `AttendanceTimesTest`, `AttendanceCalculatorTest`, `AttendanceDateTimeTest`.

## Ngôn ngữ phía server (V29, 16/10/2026)
- Mọi chữ hiển thị do server sinh ra đi qua `i18n/AppText` + `messages_vi.properties` / `messages_en.properties` (test `AppTextTest` bắt buộc hai file đủ khoá
  như nhau): nhãn biến lương hệ thống, lỗi công thức, nhãn trường xem trước nhập Excel, tên ca tuỳ chỉnh, giới tính / trạng thái trong file Excel, thông báo đẩy,
  dữ liệu mặc định. `AppText.t(key, args)` theo ngôn ngữ request, `AppText.msg(...)` dùng được ở chỗ không tiêm bean, `msgIn(locale, ...)` khi đã có locale.
  **Không viết chuỗi tiếng Việt cứng** trong Java ngoài log / chú thích; lỗi cho app vẫn là mã `error.*` do app dịch.
- Ngôn ngữ request: `LocaleConfig` (`AcceptHeaderLocaleResolver`, chỉ `vi` / `en`, thiếu hoặc lạ → `vi`). App luôn gửi `Accept-Language`; test tải file mặc định `en`
  (`Api.download`) — test cần tiếng Việt phải truyền `"vi"`.
- Thông báo đẩy chạy ở job nền / request của người khác nên dùng ngôn ngữ **của người nhận**: `users.language` (null = vi) do `UserLanguageInterceptor`
  cập nhật khi app gọi API kèm `Accept-Language` khác giá trị đã lưu (người đổi ngôn ngữ nhận đúng ngôn ngữ từ lần gọi API kế tiếp). Người gửi lấy
  `AppText.localeOf(user.getLanguage())`.
- Dữ liệu mặc định của công ty mới (vai trò "Admin" / "Nhân viên", 6 loại tài liệu) theo `CreateCompanyRequest.language` (hộp tạo công ty ở /admin có ô Ngôn ngữ,
  mặc định theo ngôn ngữ app; trống = vi). Công ty đã có giữ nguyên chữ trong DB nhưng **app dịch lúc hiển thị** các tên / mô tả mặc định còn nguyên bản
  (`core/utils/default_text_utils.dart`, áp ở `AppRole` / `DocumentType` / `EmployeeDocument.typeName`; tên người dùng đã sửa giữ nguyên) — bảng cặp vi / en phải khớp `default.*` trong
  `messages_*.properties`. Vai trò mặc định tìm bằng cờ `is_default`, không theo tên.
- FE: `core/utils/locale_utils.dart` (thứ / tháng / ngày theo ngôn ngữ, nhãn trạng thái), `moneyNumberFormat()` ở `text_utils.dart` (vi `12.000.000`, en `12,000,000`).

## Địa điểm làm việc (V35, 20/10/2026)
- Thiết kế + quyết định: `docs/thiet-ke/dia-diem-lam-viec.md`. Danh mục `work_locations` (mã duy nhất theo công ty, loại OFFICE | WAREHOUSE | SITE | HOME | OTHER, địa chỉ, toạ độ tuỳ chọn, màu, ngừng dùng) + `shift_assignments.work_location_id`
  (từng phân ca; NULL = chưa gắn). Hai lớp bật / tắt như Đăng ký lịch: hai tính năng (system admin, từ V84) `WORK_LOCATION` (Quản lý địa điểm) và `SHIFT_LOCATION` (Gắn địa điểm vào ca) và hai công tắc công ty (từ V82) `companies.work_locations_enabled` (thẻ "Quản lý địa điểm") / `shift_location_enabled` (công tắc "Gắn địa điểm làm việc vào ca" trong thẻ "Ca & lịch làm việc"), mặc định tắt → `HrmCompany.workLocationsActive()` / `shiftLocationActive()` (mỗi cái = công tắc + tính năng tương ứng, ĐỘC LẬP nhau; tắt danh mục thì nhập địa điểm trực tiếp tại ca, V83);
  tắt → 403 `error.work_location.disabled`. Kiểm bật / tắt trong `WorkLocationService.requireEnabled(user)` (nạp công ty qua repo — `user.getCompany()` là LAZY, đừng gọi `shiftLocationActive()` trên proxy ngoài giao dịch).
- Quyền (module SHIFT): `WORK_LOCATION_VIEW` (cần `SHIFT_VIEW`), `WORK_LOCATION_MANAGE`, `WORK_LOCATION_ASSIGN` (gắn địa điểm khi xếp ca; controller kiểm thêm `SHIFT_MANAGE` + phạm vi `SHIFT_VIEW`). Địa điểm có toạ độ (+ `radius_meters`, V36) là **vùng chấm công của ca** gắn địa điểm đó: thay vị trí NV / phòng ban / công ty cho ca đó, áp cả khi công ty tắt "kiểm tra vị trí" (`AttendanceController.geofenceOf`, `error.attendance.out_of_work_location|tên`); `/self/today` trả `workLocation` + `allowedLocations` `source=workLocation`. Không toạ độ = ca đó chấm công ở đâu cũng được (31/10/2026: không rơi về vị trí phòng ban / công ty dù công ty bật kiểm tra vị trí; `AttendanceController.isLocationFree`; ca không gắn địa điểm vẫn theo nhân viên → phòng ban (lên phòng cha) → công ty).
- Địa điểm đã dùng không xoá được (`error.work_location.in_use`) — ngừng dùng thay vì xoá. Xoá khoá dòng địa điểm (`findByIdAndCompanyIdForUpdate`) và `requireAssignable` khoá chia sẻ tới hết giao dịch gán nên không có ca trỏ tới địa điểm vừa xoá; tạo / sửa trùng mã cùng lúc → 409 `code_duplicate` (bắt `DataIntegrityViolationException`); gán hàng loạt tối đa 200 nhân viên (`error.work_location.too_many_employees|200`). Ngừng dùng chỉ chặn gán mới — ca đã gán vẫn là vùng chấm công của địa điểm đó (chủ dự án chốt 15/11/2026). **Đánh dấu địa điểm đã lưu (V81, 15/11/2026):** mỗi lượt TỰ chấm vào / ra có toạ độ (`/attendances/self/check-in|out`) được so với các địa điểm đang dùng có toạ độ của công ty (khi công ty bật chức năng địa điểm): nằm trong bán kính thì dòng công ghi `check_in_location_id` / `check_out_location_id` — nhiều vòng chồng nhau lấy địa điểm có TÂM GẦN NHẤT (`WorkLocationService.matchSaved`, haversine ở `util/Geo`); ngoài mọi vòng / không toạ độ / máy chấm công (không có toạ độ) → NULL. Áp cho cả ca có địa điểm, ca không địa điểm và chấm không cần xếp ca. API trả `checkIn|OutSavedLocationName|Code` ở `/attendances/self/history` và dòng bảng công / theo ngày; công ty tắt "hiện vị trí lúc chấm" thì dòng của quản lý không mang (như toạ độ). Test `WorkLocationTest.savedLocationMark`. Hiển thị (đã duyệt ảnh 15/11/2026): dòng "Địa điểm đã lưu" ở popup chi tiết lượt chấm (`punchDetailLines(savedLocation:)`), nhãn `Check-in · <tên>` ở lịch sử chấm công cá nhân, hai cột chỉ xem "Địa điểm đã lưu (vào / ra)" ở Excel xuất bảng công / theo ngày (ẩn khi công ty tắt "hiện vị trí lúc chấm"). Màn Check-in có dòng nhỏ dưới ngày tháng cho biết vị trí hiện tại: tên địa điểm đã lưu (`GET /attendances/self/place?latitude&longitude`, ATTENDANCE_SELF) hoặc toạ độ. Gán: `POST /shifts/assignments` + `/assignments/bulk` nhận `workLocationId`; `PATCH /shifts/assignments/{id}/location`; `POST /shifts/assignments/location`
  (nhân viên × khoảng ngày). Đổi ca / nhường ca: địa điểm đi theo ca. Xoay ca / duyệt đăng ký lịch tạo ca không kèm địa điểm.
- Báo cáo `GET /reports/work-locations` (`ReportService.reportWorkLocations`, SHIFT_VIEW + (WORK_LOCATION_VIEW hoặc WORK_LOCATION_ASSIGN) + công ty bật "Gắn địa điểm vào ca", theo phạm vi); dòng bảng công / theo ngày trả `workLocationName/Code/Color`. Nhật ký `WORK_LOCATION_CREATE|UPDATE|DELETE`, `SHIFT_LOCATION_SET`, `SHIFT_LOCATION_BULK_SET`.
- Excel: descriptor `WorkLocationDescriptor` (`@Order(35)`, loại `work_location`) + cột Mã / Tên địa điểm ở `ShiftAssignmentDescriptor` (trống = giữ, `-` = bỏ). Nhập phân ca mà ca không đổi → sửa ghi chú / địa điểm tại chỗ
  (`WorkShiftService.updateAssignmentMeta`), nhập lại nguyên file = không đổi. Bảng ngang không mang địa điểm.
- FE: `data/models/work_location.dart`, `data/repositories/work_location_repository.dart`, `core/utils/work_location_utils.dart`, `widgets/work_location_dropdown.dart`; màn riêng `/work-locations` (menu "Địa điểm làm việc" nhóm Ca & chấm công, 15/11/2026 — trước là tab của Ca làm): `shift/work_location_tab.dart`, `work_location_form_dialog.dart`,
  `work_location_bulk_dialog.dart`, ô địa điểm trong `shift_assign_tab.dart` (hộp chọn ca, bảng Xếp nhanh, nút gán hàng loạt); `CompanyFeatureService.shiftLocation`. Test: `WorkLocationTest`, `ExcelRoundTripTest.workLocations`.

## Khung giờ tính lương theo bậc lương (V95–V97, 20/11/2026 — nhánh `dev`; thay thiết kế V38)
- Thiết kế cũ + lịch sử: `docs/thiet-ke/khung-gio-tinh-cong.md` (đầu tệp ghi rõ phần đã thay). **Không còn** danh mục khung chung, công tắc `companies.time_band_enabled`, tính năng `TIME_BAND` cũ của system admin (thay bằng tính năng mới `PAY_BAND` 21/11/2026, xem dưới), quyền `TIME_BAND_MANAGE`, thẻ "Chia giờ công theo khung giờ" ở Cài đặt công ty, `recalculate-bands`, Excel `time_band` / `salary_grade_band_rate`.
- **Công lưu phút theo ô 1 giờ**: lúc duyệt công (`AttendanceCalculationService.applyHourSnapshot`, gọi ở `doApprove` + duyệt lúc nhập) ghi `attendances.snap_hour_minutes` = JSON `{"<giờ>":{"m":thường,"ot":tăng ca}}`, giờ = số giờ kể từ 00:00 NGÀY CÔNG (25 = 01–02h hôm sau, âm = trước 00:00), `"x"` = có phút mà không rõ giờ. Luôn ghi, không phụ thuộc cấu hình. Tổng ô = ĐÚNG tổng `snap_*` (`TimeBandSplitter` chế độ `wrap=false`, tái dùng toàn bộ logic làm tròn / cắt giờ / OT theo khoảng giờ / giờ sửa tay). Ngày lễ vẫn theo ngày công.
- **Tính năng `PAY_BAND` (21/11/2026, nhóm Tính lương, cần `PAY_BASIC`):** system admin bật / tắt khung giờ cho từng công ty ở hộp "Sửa công ty"; công ty KHÔNG có công tắc riêng. Tắt → `/salary-grades/*/bands` 403 `feature_disabled` (dòng đứng trước `/salary-grades/**` trong `routes()`), hộp Bậc lương ẩn công tắc khung giờ + không gọi API khung, loại Excel / gói AI `salary_grade_band` ẩn, lương (`PayrollService.putBandVars`) không chia giờ theo khung (biến khung = 0, công thức không vỡ); khung đã lưu giữ nguyên. Test `CompanyFeatureBehaviorTest.payBandOff_blocksBandsOnly`.
- **Khung khai trong bậc lương theo giờ** (`salary_grade_bands`, V96 + V97): mã khung (= tên biến công thức `[A-Z][A-Z0-9_]{0,29}`) + tên + từ giờ 0–23 + đến giờ (≤ từ giờ = qua nửa đêm, lưu +24) tròn giờ + đơn giá / giờ. `GET|PUT /api/v1/salary-grades/{id}/bands` (PAYROLL_VIEW + PAYROLL_CREATE, thuộc tính năng `PAY_BASIC`); chỉ bậc `HOURLY`, không chồng giờ, mỗi mã một lần. MỘT nơi kiểm: `SalaryGradeBandService.validate` (tên không trùng từ khoá / biến hệ thống / biến Global / tiền tố `ALLOWANCE_` `PIECE_` `KPI_`); chiều ngược lại (tạo biến Global / KPI / sản phẩm) chặn bằng `variableNames` / `isBandVariable`. Mã tên biến hợp lệ của công thức = hợp mã của mọi bậc trong công ty (chưa kiểm chặt theo từng bậc); cùng mã ở hai bậc được có giờ / giá khác nhau.
- **Lương** (`PayrollService.putBandVars`): bậc có khung → giờ chia theo khung của bậc (`HourSlotBands.bandOf`), biến `<MÃ>`, `<MÃ>_OT`, `<MÃ>_RATE` (mọi mã của công ty luôn có, = 0 nếu bậc không có), `BAND_PAY`, `BAND_OT_PAY`, và `BAND_OUTSIDE_HOURS` / `BAND_OUTSIDE_OT_HOURS` = giờ ngoài mọi khung của bậc (công thức tự nhân với giá cơ bản, hệ thống không tự cộng). Bậc không có khung → mọi biến khung = 0. Công đã duyệt trước V95 chưa có ô giờ mà bậc có khung → lỗi rõ `error.payroll.hour_minutes_missing|NV|ngày` (không tính lặng lẽ thiếu tiền): chạy bù ô giờ.
- **Bù ô giờ cho công cũ**: `POST /api/v1/attendances/backfill-hour-minutes` {from, to (≤ 366 ngày), departmentId?, dryRun?} (ATTENDANCE_APPROVE + phạm vi phòng ban; KHÔNG duyệt lại: tổng phút lấy từ `snap_*` đã chốt, chỉ khoảng giờ dựng lại từ dữ liệu chấm công; kỳ đã khoá vẫn bù; bỏ dòng đã có ô giờ / không có giờ; phút không rõ giờ vào ô `x`, đếm ở `withUnknownMinutes`; nhật ký `ATTENDANCE_HOUR_BACKFILL`). Đã thử: xoá tạm ô giờ 608 dòng rồi bù → khớp bản gốc 608/608; dry-run không ghi; chạy lại ghi 0 dòng. **Triển khai: chạy bù cho từng công ty có công đã duyệt TRƯỚC khi bậc lương của họ có khung** (công ty đang dùng khung V38: migration V96 / V97 chép đơn giá khung cũ sang `salary_grade_bands`, dừng nếu có khung không tròn giờ — kiểm dữ liệu prod trước).
- **Đơn giá OT (V98, V99, 20/11/2026):** hộp Bậc lương chỉ hiện ô "Đơn giá OT" của khung và "Đơn giá OT cơ bản" khi bậc theo giờ VÀ công ty bật tăng ca (`CompanyFeatureService.otEnabled`); trống = dùng đơn giá thường / đơn giá cơ bản; tắt tăng ca thì ô ẩn và giá đã nhập được giữ. Nhân bản bậc lương (nút ở dòng bậc, 20/11/2026): điền sẵn từ bậc gốc kèm khung giờ, chỉ mã bậc để trống, KHÔNG copy công thức (dùng "Nhân bản công thức" ở tab Công thức lương).
- Excel / gói AI: loại `salary_grade_band` (`SalaryGradeBandDescriptor`, `@Order(31)`; khoá = mã bậc + mã khung; ô trống ở dòng đã có = giữ, DELETE = bỏ khung; kiểm qua `SalaryGradeBandService.validate`). FE: hộp sửa bậc lương (`payroll/salary_grade_tab.dart`): công tắc "Tính lương theo khung giờ" + dòng khung (rộng: một hàng; điện thoại: mỗi khung một thẻ), chỉ hiện với bậc "Theo giờ"; bỏ công tắc / đổi loại bậc = xoá hết khung khi lưu.
- **TODO: drop after deploy** (migration riêng, sau khi chủ dự án đồng ý, đã triển khai và đã chạy bù): bảng `time_bands`, `salary_grade_band_rates`, cột `attendances.snap_band_hours`, `companies.time_band_enabled` — không còn code đọc / ghi. Khung của bậc không có phiên bản theo ngày: sửa khung làm đổi kết quả khi tính lại phiếu nháp kỳ cũ. Test: `HourSlotBandsTest`, `TimeBandSplitterTest` (thuần); `SalaryGradeBandTest`, `ExcelRoundTripTest.gradeBands` (cần Docker → CI).

## Chấm công không cần xếp ca (V25, 15/10/2026)
- Cài đặt công ty `attendance.checkInWithoutShift` (`companies.check_in_without_shift`, mặc định tắt). Bật → ngày NV không có ca (và không đang trong
  khung ca qua đêm hôm qua) vẫn tự chấm vào / ra **nhiều lượt** (V28: `attendances.punch_no`, mỗi cặp vào / ra một dòng công, chưa chấm ra thì chưa vào lượt mới; bảng công / theo ngày hiện mỗi lượt một dòng): công `shift_assignment_id` NULL, trạng thái PRESENT (không xét đi muộn), giờ theo giờ thực tế;
  chấm ra trong 24 giờ kể từ lúc vào (qua đêm được; V34: đổi được ở cài đặt, xem dưới). Ngày có ca vẫn theo khung giờ ca. Lỗi `error.attendance.already_checked_in|already_checked_out|not_checked_in`;
  `/self/today` trả `message = attendanceNoShiftFreeCheckIn`. Test: `CheckInWithoutShiftTest`.
- V34 giới hạn lượt chấm không ca (cài đặt `attendance.noShiftMaxSessionHours` / `noShiftMaxCountedHours`, gửi kèm `noShiftLimitsSet=true`; null/≤ 0 = bỏ): quá giờ tối đa của lượt (mặc định 24, 1–48) thì không chấm ra được (`error.attendance.session_expired`), lượt đó giữ không có check-out và không chặn lượt mới; giờ tính công tối đa mỗi lượt (1–24) cắt tổng giờ làm + tăng ca (`AttendanceCalculationService.capNoShift`, qua `AttendancePolicy.noShiftMaxCountedMinutes`, áp cả giờ sửa tay). Sai khoảng → `error.company.no_shift_limit_invalid`.

## Thông báo dùng chung (V33, 17/10/2026)
- Cài đặt thông báo **theo tài khoản** (không theo máy): `users.shift_reminder_minutes`, `check_in_out_notif_minutes`, `notif_late_alert`, `notif_early_leave_alert`. Thiết bị nhận push ở `fcm_tokens`
  (mỗi tài khoản MỘT thiết bị — máy bật sau cùng; một token chỉ thuộc một tài khoản — đăng ký ở `PATCH /profile/notification-settings`, gỡ khi đăng xuất / FCM báo chết). **Không** còn `users.fcm_token`.
- Hộp thư ở máy chủ: `user_notifications` + `NotificationController` (`GET /api/v1/notifications`, `/unread-count`, `POST /read-all`, `/{id}/read`, `DELETE /{id}`, `DELETE`); chỉ thao tác trên thông báo của chính mình.
  Mọi nơi gửi thông báo phải qua `PushService.notifyUser(user, type, title, body, data)` (ghi hộp thư + đẩy tới thiết bị của tài khoản) — **không** gọi `FcmService.sendSimple` trực tiếp với token riêng lẻ. Nhắc ca / check-in dùng `PushService.record` + gửi token.
- Quản lý trực tiếp (`employees.manager_id`) nhận báo đi trễ (`ATTENDANCE_LATE`, khi check-in quá dung sai) / về sớm (`ATTENDANCE_EARLY`, check-out sớm hơn giờ kết thúc ca trừ dung sai về sớm; ca linh hoạt / không ca bỏ qua)
  nếu tự bật ở **Thông báo → Cài đặt** (`AttendanceAlertService`, gọi từ `AttendanceController` tự chấm; lỗi gửi không làm hỏng chấm công).
- FE: màn `/notifications` (`screens/notifications/`: tab Hộp thư + Cài đặt), menu "Thông báo" nhóm *Của tôi*, chuông dùng chung `NotificationTile`; `NotificationService.refreshInbox()` tải hộp thư (khi mở app, mỗi 2 phút, khi có push);
  hộp thư **không** còn lưu ở SharedPreferences. Lịch sử chấm công cá nhân (`GET /attendances/self/history`) trả thêm toạ độ vào / ra (`AttendanceDTO.Response.fromSelf`) — chip vị trí nhỏ ở màn Check-in.
  Test: `NotificationInboxTest`, `FcmTokenTest`.
- V41 báo vắng (`ATTENDANCE_ABSENT`, 20/10/2026) + V42 báo quên check-out (`ATTENDANCE_MISSED_CHECKOUT`, 20/10/2026): quản lý bật "Nhân viên vắng mặt" / "Nhân viên quên check-out" kèm ô số phút ở Thông báo → Cài đặt
  (`users.notif_absent_alert` + `notif_absent_minutes`, `notif_missed_checkout_alert` + `notif_missed_checkout_minutes`; phút NULL = 15, hợp lệ 5–120, sai → `error.profile.absent_minutes_invalid` / `error.profile.missed_checkout_minutes_invalid`;
  `PATCH /profile/notification-settings` nhận `absentAlert` / `absentMinutes` / `missedCheckoutAlert` / `missedCheckoutMinutes`, null = giữ nguyên). Khác báo đi trễ / về sớm: nhân viên không phải bấm gì — việc nền
  `ManagerAttendanceAlertScheduler` (`@Scheduled` mỗi 5 phút, một vòng quét cho cả hai loại) quét phân ca hôm qua + hôm nay của nhân viên ACTIVE do quản lý đó quản lý trực tiếp, bỏ qua ca linh hoạt:
  **vắng** khi `giờ vào ca + N ≤ bây giờ < giờ vào ca + N + 60 phút`, ca chưa hết, chưa có công thực sự (`isActuallyPresent`), không ngày lễ nghỉ, không có đơn nghỉ đã duyệt (nghỉ theo giờ khi khung nghỉ chạm [giờ vào ca, giờ vào ca + N]);
  **quên check-out** khi `giờ ra ca + N ≤ bây giờ < giờ ra ca + N + 60 phút` (ca qua đêm: giờ ra ở ngày hôm sau), dòng công chưa duyệt có giờ vào (chấm hoặc sửa tay) mà chưa có giờ ra — ca không check-in nào là vắng chứ không phải quên check-out.
  Cửa sổ 60 phút để khởi động lại / bật công tắc muộn không báo dồn. Cả hai bỏ qua công ty tắt `ATT_SELF` / `SHIFT_BASIC`.
  Chống trùng: `ShiftAssignmentRepository.claimAbsentAlert` / `claimMissedCheckoutAlert` = `UPDATE … SET <absent_alert_sent_at | missed_checkout_alert_sent_at> WHERE id = ? AND <cột> IS NULL`, chỉ gửi khi cập nhật được 1 dòng, mỗi lần chiếm một giao dịch riêng
  (tối đa một lần / phân ca / loại, hai loại độc lập, an toàn khi nhiều instance; gửi lỗi sau khi chiếm thì không gửi bù). Giờ lấy từ bean `Clock` đổi sang múi giờ công ty của quản lý. Test: `AbsentAlertTest`, `MissedCheckoutAlertTest`.

- 23/10/2026 báo kết quả cho nhân viên: `service/EmployeeNotifier.notify(employee, type, key, data, args)` (khoá `push.<key>.title/body`, lỗi gửi chỉ ghi log) gọi ở duyệt / từ chối đơn nghỉ (`LeaveService`), sửa công, đổi ca (+ báo người nhận ca `SHIFT_CHANGED`), sửa hồ sơ, tài liệu, phiếu lương duyệt / chi trả (`PayrollService`). Luôn bật; công tắc theo nhóm (Của tôi / Quản lý / Nhân sự) chờ chủ dự án duyệt ảnh bố cục. Test: `RequestResultNotifyTest`.

## Quy trình tự tạo (V52, 24/10/2026 — đợt 1, nhánh dev)
- Công ty tự dựng mẫu đơn: các ô (TEXT, TEXTAREA, NUMBER, MONEY, DATE, SELECT, BOOL, FILE, EMPLOYEE; SELECT có `source`: CUSTOM tự nhập `options`, hoặc DEPARTMENT / POSITION / SALARY_GRADE / LEAVE_TYPE / WORK_SHIFT / WORK_LOCATION lấy từ danh sách có sẵn — giá trị lưu là id, `valueLabels` trả tên; `GET /workflows/source-options?source=` (kèm EMPLOYEE: theo phạm vi EMPLOYEE_VIEW + mình + cấp dưới trực tiếp, `WorkflowSourceService`); FE ô chọn có tìm kiếm không dấu `widgets/searchable_select_field.dart`) + chuỗi duyệt tuần tự (bước: DIRECT_MANAGER, MANAGER_LEVEL cấp 2–5, ROLE, USER). Mẫu lưu JSON ở `workflow_templates` (`fields_json` / `steps_json`, `version` tăng khi sửa);
  mỗi đơn `workflow_requests` chụp lại bản mẫu lúc gửi (sửa / xoá mẫu không ảnh hưởng đơn cũ); `workflow_approvers` = người được duyệt ở bước hiện tại (tính lại khi sang bước), `workflow_actions` = lịch sử, `workflow_files` = tệp (tải trước, gắn khi gửi; kho riêng `DocumentStorageService`).
- 24/10/2026 (sau advisor review; V54): quyền **`WORKFLOW_VIEW`** (xem mọi đơn) tách riêng, cùng nhóm `WORKFLOW` (V56; `WORKFLOW_SUBMIT` được miễn "phải có Xem" ở `FeatureModule.noViewRequiredPermissions()` (`PermissionConsistencyService`) để Gửi đơn không kéo theo Xem), có **phạm vi phòng ban** như quyền `*_VIEW` khác (cấu hình ở màn Phân quyền, theo phòng ban của người gửi đơn; trống = toàn công ty; `inViewScope`, `findForManage`) — áp cho danh sách `scope=all`, xem đơn / tệp, thực thi lại hành động, báo lỗi hành động. `WORKFLOW_MANAGE` (dựng mẫu, thực thi lại) yêu cầu có `WORKFLOW_VIEW` (`PermissionConsistencyService` tự thêm). Danh sách đơn có tìm kiếm (`keyword`: tên mẫu / người gửi) + lọc `status`, `templateId`, ô "Hiển thị" (đơn của tôi / chờ tôi duyệt / tất cả). Người duyệt (vai trò / người cụ thể / quản lý) **phải có `WORKFLOW_SUBMIT`**: không hiện ở hộp chọn, lưu mẫu chọn người không có quyền → `error.workflow.step_invalid`, `resolve()` bỏ qua người thiếu quyền. Đơn bị khoá dòng (`findByIdAndCompanyIdForUpdate`) khi duyệt / từ chối / huỷ / gửi lại / thực thi lại; kiểm người duyệt bước sau trước khi chạy hành động; gửi lại mà đổi ô của bước hành động → duyệt lại từ bước đầu.
- Trạng thái đơn PENDING → APPROVED / REJECTED; NEEDS_INFO (người duyệt yêu cầu bổ sung, người gửi sửa và gửi lại về đúng bước đó); CANCELLED (người gửi huỷ). Người gửi không tự duyệt; bước không có người duyệt (vd. chưa có quản lý trực tiếp) → 409 `error.workflow.no_approver|<tên bước>` ngay lúc gửi.
- Quyền (module `WORKFLOW`): `WORKFLOW_SUBMIT` (gửi đơn + xem đơn của mình; cấp cho Admin và vai trò mặc định, `FeatureModule.defaultEmployeePermissions()`), `WORKFLOW_MANAGE` (dựng mẫu + xem mọi đơn). Người được chỉ định duyệt không cần quyền riêng (kiểm theo `workflow_approvers`) nhưng cần `WORKFLOW_SUBMIT` để thấy menu.
  Tính năng công ty `WORKFLOW` (nhóm HR, `FeatureRoutes` `/api/v1/workflows/**`). Thông báo loại `WORKFLOW` (có công tắc ở nhóm "Của tôi", `User.notifCategories()`). Nhật ký `WORKFLOW_*`.
- API `/api/v1/workflows`: `templates` (GET theo quyền, `?forSubmit`), `approver-options`, `requests` (`?scope=mine|pending|all`), `requests/{id}` + `approve|reject|request-info|cancel`, `PUT requests/{id}` (gửi lại), `files` (tải) + `files/{id}/link`. FE: `screens/workflows/` (đơn, chi tiết, form theo mẫu, danh sách + trình dựng mẫu), menu "Quy trình" (nhóm Đơn từ & phê duyệt) + "Mẫu đơn & quy trình" (Hệ thống). Test: `WorkflowTest`.
- Đợt 2 (V53) — bước **hành động** (`StepDef.type = ACTION`, `action`, `params` {employee, value, date} = khoá ô của biểu mẫu): `SET_SALARY_GRADE` (nguồn SALARY_GRADE), `SET_POSITION` (POSITION), `TRANSFER_DEPARTMENT` (DEPARTMENT) → `JobHistoryService.applyFromWorkflow` (giao dịch riêng `REQUIRES_NEW`, ghi mốc Quá trình công tác theo ngày hiệu lực, không kiểm phạm vi vì chuỗi duyệt là thẩm quyền; `ChangeType` SALARY_CHANGE / PROMOTION / TRANSFER).
  Hành động chỉ đứng sau ít nhất một bước duyệt, ba ô tham chiếu phải đúng loại + `required`, người dựng cần `EMPLOYEE_UPDATE` (`error.workflow.action_invalid|n`, `action_permission`). Duyệt xong bước trước → `WorkflowRequestService.advance` chạy các bước hành động liền nhau; lỗi → đơn `ACTION_FAILED` (lịch sử `ACTION_FAILED` kèm mã lỗi, báo người có `WORKFLOW_MANAGE`), `POST /requests/{id}/retry-action` (WORKFLOW_MANAGE) thực thi lại; thành công / lỗi ghi nhật ký `WORKFLOW_ACTION_DONE|FAILED|RETRY`. Thêm hành động mới → `WorkflowDTO.ACTIONS` + `runAction` + `workflowActionKinds` / nhãn FE.
- Chưa làm (các đợt sau): điều kiện rẽ nhánh theo giá trị ô, hạn xử lý + nhắc quá hạn, người duyệt thay khi vắng, duyệt song song, hành động khác (nghỉ việc, cộng phép, gán địa điểm, thưởng / tạm ứng / phụ lục hợp đồng dạng bản nháp chờ xác nhận), xuất giấy xác nhận mẫu.

## Dùng thử tự động (V57, 25/10/2026)
- Luồng: form trang giới thiệu (email bắt buộc, gửi `language`) → `POST /api/v1/public/trial-requests` lưu yêu cầu như cũ + `TrialSignupService.start` gửi email **liên kết xác nhận** (token ngẫu nhiên 256-bit, chỉ lưu băm SHA-256 ở `trial_signups`, một lần, 24 giờ) →
  khách mở `landing/hrm/kich-hoat.html?t=…` (gọi `GET /api/v1/public/trial-signups/preview` + `POST …/activate {token,password}`), **tự đặt mật khẩu** → tạo công ty bằng `CompanyService.create` (admin toàn quyền, `must_change_password=false`)
  với `plan=TRIAL`, hết hạn = hôm nay + `CompanyService.TRIAL_DAYS` (30), `signup_email` = email khách → email chào mừng. Bấm lại token đã dùng = trả lại thông tin đăng nhập, không tạo thêm; đăng ký lại cùng email = email nhắc tài khoản (luôn trả `received:true`, không lộ email đã có).
- Chỉ chạy khi `app.trial.auto-signup` (`TRIAL_AUTO_SIGNUP=true`) VÀ có SMTP (`SmtpMailService.available()`: `SPRING_MAIL_HOST` + `SMTP_FROM`); không thì chỉ lưu yêu cầu để gọi tay như trước. Trần `app.trial.max-per-day` (100) đăng ký tự động / 24 giờ; quá thì chỉ lưu yêu cầu. Cấu hình ở `docs/runbook.md`.
- Mã công ty sinh từ tên (bỏ dấu, ≤ 6 ký tự, trùng thì thêm số; tuần tự hoá bằng khoá trong JVM + thử mã khác khi trùng / trùng tiền tố). **Đuôi email do khách chọn** ở trang kích hoạt (ghi chú: áp cho mọi tài khoản của công ty; ô kiểm tra ngay `GET …/domain-check?token&domain` — chỉ người có liên kết còn hiệu lực hỏi được; trùng công ty khác → 409 `error.company.domain_duplicate|đuôi` để đổi); tài khoản mặc định `admin@<đuôi khách chọn>`. Không kiểm khách có sở hữu tên miền đó (chỉ là đuôi định danh, không gửi thư tới); đổi đuôi sau này chỉ khi không còn tài khoản đuôi cũ (`domain_accounts_mismatch`).
- **Mỗi email chỉ được tạo một công ty dùng thử** (`companies.signup_email` unique, kiểm không phân biệt hoa thường; kích hoạt lại = 409 `error.trial.email_used`; đăng ký lại cùng email = email nhắc tài khoản). Chưa có luồng quên mật khẩu nên khách quên thì system admin đặt lại.
- Hết hạn: `Company.trialExpired`, `CompanyRepository.existsUsable` dùng ở `AuthService` (đăng nhập, làm mới, 2FA → 403 `error.company.trial_expired`) và `JwtAuthFilter` (token cũ cũng bị chặn ngay). System admin vẫn đăng nhập thay (impersonate) được. Dữ liệu giữ nguyên, không xoá tự động. System admin đổi ở hộp "Sửa công ty": *Trạng thái sử dụng* (Đang sử dụng / Dùng thử) + *Hết hạn dùng thử* (gia hạn); nhật ký `COMPANY_PLAN`, `TRIAL_SIGNUP_ACTIVATE`. Thẻ công ty hiện "Dùng thử đến …".
- **Nhắc lịch dùng thử (V67, 29/10/2026)**: `TrialReminderService` chạy **10:00 giờ VN** hằng ngày (`TRIAL_REMINDER_CRON`), công ty `plan=TRIAL` đang bật còn đúng **20 / 10 / 3 / 1 ngày** (`trial_expires_at` − hôm nay; ngày hết hạn là ngày dùng được cuối cùng) thì nhắc số ngày còn lại; mốc **3 và 1 ngày kèm cảnh báo** "liên hệ quản trị BossKin, nếu không công ty sẽ bị khoá (dữ liệu vẫn được giữ)" (số + email liên hệ: `TRIAL_CONTACT_PHONE`, `TRIAL_CONTACT_EMAIL`). Người nhận: email tới `companies.signup_email` (cần SMTP) + thông báo trong app (hộp thư + đẩy, loại `TRIAL_REMINDER`, luôn bật) tới tài khoản quản trị công ty (quyền `COMPANY_SETTING_MANAGE`), theo ngôn ngữ của từng người. Mỗi (công ty, mốc, ngày hết hạn) nhắc đúng **một** lần: chiếm chỗ bằng `INSERT IGNORE` vào `trial_reminders` rồi mới gửi (an toàn nhiều instance; gửi lỗi sau khi chiếm không gửi bù); gia hạn (đổi ngày hết hạn) thì nhắc lại theo ngày mới. Khởi động lại sau 10:00 thì chạy bù một lượt (`TRIAL_REMINDER_CATCHUP=false` để tắt) — không nhắc trùng. Đồng thời báo cho **đội BossKin** qua kênh thông báo quản trị (chủ đề `TRIAL_EXPIRING`, chỉ Discord, webhook riêng `NOTIFY_DISCORD_WEBHOOK_TRIAL_EXPIRING`; mốc 3 và 1 ngày mức WARN kèm cảnh báo). Test: `TrialReminderServiceTest` (không cần Docker); đã thử chạy thật với MySQL + SMTP giả (nhắc đúng 4 mốc, không trùng sau lượt chạy thứ hai và sau khởi động lại).
- Chưa làm: lọc việc nền / thông báo đẩy cho công ty hết hạn (hiện chỉ chặn đăng nhập, như công ty `active=false`), hạn mức dung lượng tệp cho công ty dùng thử, CAPTCHA, thu hồi quyền INSERT của anon trên Supabase khi form chuyển sang `apiUrl`, giới hạn IP lưu trong DB. Test: `TrialSignupTest` (mail giả `MailStub`).

## Máy chấm công (V59, 27/10/2026 — nhánh `dev`, chưa gộp `main`)
- Thiết kế + quyết định: `docs/thiet-ke/may-cham-cong.md`. Giai đoạn 1 = backend + API, bộ chuyển đổi **ZKTeco ADMS / iClock** (máy tự đẩy dữ liệu; cũng là giao thức của Ronald Jack, eSSL, Anviz…); màn hình FE đã có (xem cuối mục). Chưa kiểm chứng giao thức trên máy thật — phần ghép công đã có test, phần giao thức (phản hồi bắt tay, `Stamp`) lấy từ các bản cài ADMS mã nguồn mở.
- Kiến trúc: mọi hãng quy về **lượt quẹt chuẩn** `timeclock_punches` (giữ thô, không xoá, unique `(máy, mã, giờ)` nên máy gửi lại không tạo trùng); ghép vào dòng công do `TimeclockPunchService` + **`AttendancePunchService`** (tách từ `AttendanceController`: chọn ca theo khung chấm vào / ra, ca qua đêm, ca linh hoạt, chấm không cần xếp ca) — chấm bằng app và bằng máy cùng một luật. Thêm hãng mới = một bộ chuyển đổi mới (như `TimeclockAdmsService`) gọi `TimeclockPunchService.ingest`, không đổi phần ghép.
- Cổng nhận `/iclock/**` (`IclockController`, chuỗi bảo mật riêng `Order(3)` công khai, ngoài `/api/v1`): máy chỉ gửi số serial → phải **khai báo trước** ở `/api/v1/timeclock/devices`, máy lạ / bị tắt / công ty tắt tính năng hoặc dùng thử hết hạn = bỏ qua (vẫn trả `OK`). Đọc thân yêu cầu TRƯỚC khi phân tích query (form urlencoded nuốt thân). Thân ≤ 1 MB, ≤ 2000 dòng; dòng sai định dạng bị bỏ, lỗi hệ thống ném ra để máy gửi lại cả lô.
- Mỗi lượt quẹt một giao dịch riêng `REQUIRES_NEW` + `READ_COMMITTED` + khoá dòng nhân viên (`EmployeeRepository.lockById`) — một dòng lỗi không làm hỏng lô, hai máy đẩy cùng lúc không cùng ghi một dòng công. Hướng vào / ra của máy **không được tin**: có dòng công đang mở thì là chấm ra, không thì chấm vào ca trong khung. Trạng thái `APPLIED | DUPLICATE (cách < 120 giây một lượt đã ghi, hoặc sát sau lúc chấm vào kể cả bằng app) | UNMAPPED | REJECTED` + `reason` = mã `error.timeclock.*` (`before_accept_from`, `time_in_future`, `employee_inactive`, `period_locked`, `already_approved`, `no_shift`, `outside_window`, `already_punched`). Không gửi thông báo đi muộn / về sớm cho lượt từ máy. Giờ máy = giờ theo múi giờ công ty; máy chỉ nhận từ `accept_from` (mặc định ngày khai báo; xử lý lại luôn đọc lại ngày này) để không tự tạo công các tháng cũ khi máy đẩy lịch sử.
- Mã (PIN) của nhân viên trên máy: `employees.timeclock_code` (unique theo công ty, dùng chung mọi máy; `PUT /employees/{id}` nhận `timeclockCode`, null = giữ, rỗng = xoá). Lượt chưa gán mã = UNMAPPED → `GET /timeclock/unmapped`, `POST /timeclock/unmapped/{code}/assign` (gán xong xử lý lại theo thứ tự thời gian; việc gán commit trước, không để chung giao dịch với xử lý lại), `POST /timeclock/punches/reprocess {from,to}`. Gán mã / xử lý lại cần xem được cả công ty (lượt chưa gán không thuộc phòng ban nào). `GET /timeclock/punches` lọc theo phạm vi phòng ban của `TIMECLOCK_VIEW`.
- Máy đã có lượt quẹt không xoá được (chỉ tắt `active`). Nhật ký `TIMECLOCK_DEVICE_CREATE|UPDATE|DELETE`, `TIMECLOCK_ASSIGN`, `TIMECLOCK_REPROCESS`. Tính năng `TIMECLOCK` (nhóm ATTENDANCE, cần `ATT_SHEET`; `FeatureRoutes` `/api/v1/timeclock/**`).
- Chưa làm: trang trợ giúp; cột "Mã chấm công" ở Excel nhân viên; chương trình trung gian kéo qua LAN, Hikvision ISAPI; đẩy danh sách nhân viên xuống máy; danh sách IP cho phép; hiện máy ở popup chi tiết lượt chấm (qua `timeclock_punches.attendance_id`); cảnh báo máy mất kết nối; dọn lượt quẹt cũ.
- **Cổng chung (V60) + server gọi vào máy (V61), 27/10/2026** — chủ dự án chốt chỉ hai cách: máy đẩy lên (1) và server gọi vào máy (2); nhập file coi như nhập Excel thường. Chi tiết: `docs/thiet-ke/may-cham-cong.md` mục "Cổng chung". Loại máy `vendor`: `ZK_ADMS` | `GENERIC` | `HTTP_PULL`; tạo bằng `template` + `templateValues` (`GET /timeclock/templates`: `ZKTECO_ADMS`, `JSON_FLAT`, `CSV_HEADER`, `QUERY_PARAMS`, `HIKVISION_ISAPI`, `ZKBIO_TIME`, `SUPREMA_BIOSTAR2`; **chưa mẫu nào đối chiếu với máy thật**, `verified=false`) hoặc tự khai báo `mapping` + `pull` ("Tuỳ chỉnh").
  Đọc dữ liệu: `dto/TimeclockMapping` (JSON / CSV / QUERY, giờ ISO / epoch / mẫu nghiêm ngặt, múi giờ) qua `service/TimeclockMappingParser` (hàm thuần, KHÔNG dùng regex người dùng nhập vì cổng công khai); `POST /timeclock/mapping/test` thử không ghi gì; `GET /mapping/presets`. Đẩy: `POST /api/v1/public/timeclock/push[/{token}]` (`TimeclockPushController`, mã bí mật 256 bit chỉ lưu băm). Gọi vào máy: `dto/TimeclockPull` + `service/TimeclockPullService` (URL http / https, header, thân, biến `{from}{to}{username}{password}{token}{page}{offset}`, Basic / Digest / Bearer, đăng nhập lấy token, phân trang, chống SSRF, mật khẩu `core/SecretBox`), việc nền `TimeclockPullScheduler` 30 giây, `POST /devices/{id}/poll` gọi ngay. Nhập file: `/devices/{id}/preview-import` + `/import` (CSV / TXT / JSON / .xlsx). Trạng thái máy `status` = DISABLED | NEVER | ONLINE | OFFLINE | ERROR. Cấu hình: `TIMECLOCK_PULL_ENABLED`, `TIMECLOCK_PULL_ALLOW_PRIVATE` (xem runbook). Test: `TimeclockGenericTest`, `TimeclockPullTest`, `TimeclockMappingParserTest`. FE (đã duyệt ảnh 27/10/2026): màn `/timeclock` (`screens/timeclock/`: tab Lượt quẹt / Máy / Mã chưa gán; `timeclock_device_dialog.dart` chọn Máy đẩy lên | Server gọi vào máy → mẫu hãng (`GET /templates`, chỉ nhập vài trường, mẫu pull có ô chu kỳ) hoặc Tuỳ chỉnh; `timeclock_mapping_editor.dart` (cách đọc + ô Thử cấu hình), `timeclock_pull_editor.dart`, `timeclock_token_dialog.dart` (địa chỉ nhận dữ liệu, hiện một lần)), thẻ máy có chip trạng thái + nút Gọi ngay / Tạo lại mã, ô "Mã chấm công" ở form nhân viên; `core/utils/timeclock_utils.dart` (nhãn trạng thái / mẫu / mã lỗi gọi máy). Chưa làm: chương trình trung gian LAN (đã loại), giao diện nhập file xuất của máy (API đã có), trang trợ giúp, đối chiếu mẫu hãng với máy thật.

## Tích hợp thiết bị tuỳ chỉnh — nâng cấp (31/10/2026, nhánh `dev`; thiết kế + đối chiếu tài liệu hãng: `docs/thiet-ke/may-cham-cong.md`)
- **Chế độ**: đẩy (`GENERIC`, `ZK_ADMS`), gọi vào (`HTTP_PULL`, `ZK_TCP`, `SOCKET`), liên tục (`WEBSOCKET`, `MQTT`), và **HYBRID** = máy gọi vào có thêm mã đẩy (`TimeclockDevice.pushCapable`; `regenerate-token` cho cả `HTTP_PULL`; gói AI xuất `mode = HYBRID` khi đã có mã; không trùng lượt giữa hai đường nhờ khoá `(máy, mã, giờ)` + quy tắc `DUPLICATE`; test `TimeclockPullTest.hybridPushAndPull`).
- **Định dạng đọc dữ liệu** (`TimeclockMapping.format`): JSON, CSV, QUERY và **XML** (StAX, DOCTYPE / thực thể / tài nguyên ngoài tắt, sâu ≤ 32, ≤ 200.000 phần tử; `recordsPath` gồm tên phần tử gốc, trường `@thuộc_tính` / `#text`) và **TEXT** (`textLayout` KEYVALUE | FIXED `a-b`). Không dùng regex người dùng nhập (cổng nhận dữ liệu công khai). Trường mới của mapping → `normalizeExtras` / `normalizeText` + `MAPPING_KEYS` + `timeclock_*.md` + giữ giá trị cũ ở màn hình cũ (`TimeclockService.doUpdate`).
- **Thử kết nối + xem trước** cho máy HTTP (`POST /timeclock/devices/test-connection` `vendor = HTTP_PULL`; `TimeclockService.testPull`): không ghi lượt quẹt; dấu che `********` của header / tham số khoá được thay bằng giá trị đã lưu (`restoreScreenMarks`), mật khẩu lấy từ máy đã lưu khi nơi gọi không đổi. Ô "Thử" trên dữ liệu mẫu (`/mapping/test`) dùng được cho mọi định dạng.
- **Hạn + thử lại**: `pull.timeoutSeconds` (5–120, mặc định 20), `pull.maxRetries` (0–3) — thử lại tức thì chỉ với lỗi tạm thời (`TimeclockPullService.transientCode`: connect, timeout, 429, 5xx), không vượt hạn 60 giây của cả lượt; lùi dần giữa các lượt gọi theo `pull_fail_count` (V70, `ConnectorRuntime.retryDelaySeconds`); `DeviceResponse.consecutiveFailures`.
- **Lịch sử đồng bộ**: `GET /timeclock/devices/{id}/logs` (V63) có hộp xem ở màn Máy (`timeclock_sync_log_dialog.dart`).
- **Driver `SOCKET`** (`service/connector/drivers/SocketDriver`, vendor ≤ 20 ký tự): TCP / UDP hỏi – đáp, server **gọi ra** (Vibe Host chỉ mở cổng HTTP nên không có cổng nghe vào cho TCP / UDP). Gửi MỘT lệnh (`request` văn bản với `\r \n \t \\ \xHH` và biến `{from} {to} {fromEpoch} {toEpoch} {username} {password}`, hoặc `requestFormat = HEX`), đọc tới `readUntil` / đóng kết nối / hết hạn, đọc bằng `mapping`; qua `NetGuard.connect|udp`, chặn cổng thư; mật khẩu không được có ký tự điều khiển. Thêm loại máy mới = `TimeclockDevice` (+ `POLLING_VENDORS`) + `TimeclockDeviceDescriptor` (`CREATABLE`, `DRIVER_KEYS`, `DRIVER_TYPES`, `mapOk`, `modeOf`) + `TimeclockService.targetOf` + mẫu `TimeclockTemplates` + schema `timeclock_*.md` + `TimeclockDevice.driverVendors` ở FE. Test: `TimeclockSocketTest` (máy chủ TCP / UDP thật), `SocketDriverTest`, `TimeclockAiPackTest.socketDevice`.
- **SDK của hãng** = điểm mở rộng `TimeclockDriver` + `DriverRegistry` (hướng dẫn trong `docs/thiet-ke/may-cham-cong.md`, hợp đồng ở `DriverExtensionTest`); BossKin không đóng gói SDK nào.
- **Đối chiếu tài liệu hãng**: chỉ Suprema BioStar 2 đã đối chiếu với tài liệu chính thức (đã đọc 4 bài: bỏ `offset` không có trong tài liệu, phân trang chính thức là `hint` chưa hỗ trợ nên phân trang theo thời gian; `datetime` là UTC-0; mốc đồng bộ nhích theo MỌI dòng đọc được — `SyncResult.lastAt`); ZKTeco ADMS / ZKBio Time chỉ đối chiếu với mã nguồn cộng đồng (khớp thứ tự cột ATTLOG, `OK: n`; mẫu `ZKBIO_TIME_JWT`), Hikvision chưa có tài liệu chính thức (xem tài liệu thiết kế); chưa mẫu nào kiểm chứng với máy thật (`verified=false`). ZKTeco PUSH 3.x (`/iclock/registry`, `/iclock/push`) chưa hỗ trợ.

## KPI tuỳ biến theo công ty (V65 + V66, 28/10/2026 — nhánh `dev`; màn hình đã duyệt ảnh)
- Thiết kế + quyết định: `docs/thiet-ke/kpi.md`. Hai lớp bật / tắt như khung giờ: tính năng `KPI` (system admin) + công tắc `companies.kpi_enabled` (mặc định tắt, cần `KPI_MANAGE` để đổi, `Company.kpiActive()`); tắt → mọi API `/api/v1/kpi/**` 403 `error.kpi.disabled` (`KpiController.guard`).
- Bộ KPI (`KpiSet`: mã không đổi, kỳ `MONTHLY` | `QUARTERLY` | `YEARLY` + `calc_months` = các tháng tính kết quả 3/6/9/12…) + phiên bản nội dung `kpi_set_versions.spec_json` (`KpiDTO.Spec`: **Nội dung** = trường NUMBER / MONEY / PERCENT / TEXT / TEXTAREA / DATE / BOOL / SELECT (lựa chọn có giá trị số) kèm cách gộp `SUM` `AVG` `COUNT` `MIN` `MAX` `LAST`; **Mục tiêu** = chỉ tiêu (trường số + cách gộp + trọng số tổng 100% + HIGHER / LOWER), thang mức thưởng `from` (% điểm) → `factor` + xếp loại, trần hoàn thành mặc định 150%). Bản ghi `kpi_entries` nhớ `set_version`; sửa bộ = phiên bản mới; bộ đã có bản ghi không xoá, không bỏ trường / chỉ tiêu. Trường FILE (V66) đã có. Chưa làm: trường tính FORMULA, chốt kỳ, duyệt bản ghi, Excel.
- Phân công `kpi_assignments` (người × khoảng ngày, không chồng ngày cùng bộ), mục tiêu `kpi_targets` (người × THÁNG TÍNH × chỉ tiêu). Bản ghi chỉ ghi được cho người đã được gán vào ngày đó, không ghi ngày tương lai.
- Quyền: `KPI_SELF` (xem của mình; vai trò mặc định "Nhân viên"; được miễn "phải có Xem" ở `FeatureModule.noViewRequiredPermissions()`), `KPI_VIEW` (phạm vi phòng ban), `KPI_MANAGE` (dựng bộ, gán, mục tiêu, bật / tắt; kéo theo KPI_VIEW). Mỗi bộ có danh sách vai trò **được xem** và **được ghi** (`view_role_ids` / `write_role_ids`; rỗng = chỉ KPI_MANAGE); người xem / ghi cần `KPI_VIEW` + phạm vi phòng ban, nhân viên luôn xem bản ghi của mình, `self_entry` cho tự ghi (nếu vai trò nằm trong danh sách ghi). Sửa / xoá bản ghi: người quản lý hoặc chính người đã ghi. Logic ở `KpiService` (`canSeeSet`, `canWriteSet`, `canViewEmployee`, `canWriteEmployee`).
- Công thức lương: `KpiPayrollService.variables` (gọi từ `PayrollService.computePayroll` ngay sau `putBandVars`) sinh biến `KPI_<BỘ>_<TRƯỜNG>`, `KPI_<BỘ>_THUCTE_<CHỈ TIÊU>`, `_MUCTIEU_`, `_HOANTHANH_` (%), `KPI_<BỘ>_DIEM` (điểm tổng, %), `KPI_<BỘ>_HESO`; mọi biến luôn có (= 0 khi chưa gán / không phải tháng tính). Khoảng ngày KPI = từ đầu kỳ lương của tháng sau "tháng tính" liền trước (cùng năm; chưa có thì từ tháng 1) đến cuối kỳ lương tháng đang tính (`KpiCalc.window`); phiếu khoảng ngày tuỳ chọn coi là một kỳ tháng, lấy đúng khoảng đó. Tiền thưởng chỉ tính ở công thức lương (KPI chỉ xuất điểm / hệ số / thực tế / mục tiêu). Phiếu lưu `payrolls.kpi_snapshot` (JSON: phiên bản, khoảng ngày, điểm, hệ số, từng biến). Tên biến được kiểm một chỗ (`KpiService.checkVariableNames` + `FormulaValidationService` + `FormulaVariableController`): không trùng nhau / biến hệ thống / Global / khung giờ (`error.kpi.variable_conflict|tên`).
- FE (đã duyệt ảnh 28/10/2026): màn `/kpi` (`screens/kpi/`: `kpi_screen.dart` 3 tab — Bản ghi & kết quả (`kpi_entries_tab.dart`: thẻ điểm từng người từ `GET /kpi/sets/{id}/results?year&month` + danh sách bản ghi trong khoảng ngày của kỳ, `kpi_entry_dialog.dart`), Bộ KPI (`kpi_sets_tab.dart` + `kpi_set_dialog.dart`: Nội dung / Mục tiêu / Thang / vai trò xem + ghi dạng danh sách tích chọn), Áp dụng & mục tiêu (`kpi_assign_tab.dart`); hai tab sau chỉ hiện với `KPI_MANAGE`); menu "KPI" nhóm Nhân sự (`CompanyFeatureService.kpi`), thẻ bật / tắt ở Cài đặt công ty, `core/utils/kpi_utils.dart`, `data/models/kpi.dart`, `data/repositories/kpi_repository.dart`. Ảnh tư liệu: `docs/hinh-anh/2026-10-28-kpi/`. Trợ giúp: `help/src/23-kpi.md` (+ `src-en`).
- Tính thuần (không CSDL, test không cần Docker): `core/KpiCalc` (`window`, `aggregate`, `compute`, `variableNames`, `variableValues`). Test: `KpiCalcTest` (ví dụ A: 270/300 + 12/10 → điểm 99%, hệ số 0,8; ca biên), `KpiTest` (công tắc, kiểm tra bộ, phân công, mục tiêu, bản ghi, ma trận quyền theo vai trò, biến vào lương + snapshot). Ghi chú: biến KPI được nạp theo từng nhân viên bằng truy vấn có chỉ mục (không gộp một lượt cho cả công ty như thiết kế ban đầu).

## Lương theo sản phẩm (V68, 30/10/2026 — nhánh `dev`; backend xong, màn hình chờ duyệt ảnh)
- Thiết kế + quyết định: `docs/thiet-ke/luong-san-pham.md`. Hai lớp bật / tắt như KPI: tính năng `PIECE` (system admin; cần `PAY_FORMULA`) + công tắc `companies.piece_enabled` (mặc định tắt, đổi cần `PIECE_MANAGE` qua `PUT /company-settings` `piece.enabled`, `Company.pieceActive()`); tắt → `/api/v1/piece/**` 403 `error.piece.disabled`, bậc lương PIECE không tạo / đổi sang được (bậc đã có giữ nguyên).
- Dữ liệu: `piece_products` (mã không đổi `[A-Z][A-Z0-9_]{0,19}`, ngừng dùng thay vì xoá khi đã có sản lượng), `piece_prices` (mốc đơn giá theo ngày hiệu lực, giá ngày D = mốc lớn nhất ≤ D, xoá cứng có chủ ý, ghi nhật ký `PIECE_PRICE_*`), `piece_entries` (sản lượng người × ngày × sản phẩm, số nguyên, PENDING | APPROVED | REJECTED, xoá mềm). Bậc lương `pay_type = PIECE` chỉ có `piece_coefficient` (hệ số nhân đơn giá, 0 < hệ số ≤ 10, `baseRate` = 0); Excel bậc lương có cột "Hệ số đơn giá sản phẩm" (đầu cột cũ của cột loại vẫn nhận qua `.alias`).
- Quyền (module `PIECE`): `PIECE_SELF` (ghi / xem / sửa-xoá bản CHƯA DUYỆT của mình; vai trò mặc định "Nhân viên"; miễn "phải có VIEW"), `PIECE_VIEW` (phạm vi phòng ban), `PIECE_EDIT` (ghi hộ, sửa, duyệt / từ chối, duyệt hàng loạt; không tự duyệt của mình `error.piece.cannot_review_own`), `PIECE_MANAGE` (danh mục + đơn giá + công tắc). Chỉ nhân viên đang ở bậc PIECE được ghi (`error.piece.employee_not_piece`); không ghi ngày tương lai / sau ngày nghỉ việc. Mọi thao tác ghi qua `PeriodLockService.requireOpen` + phiếu lương không còn nháp chứa ngày đó → 409 `error.period.locked`. Sửa số liệu bản đã duyệt / từ chối → về PENDING. Thông báo kết quả duyệt / từ chối cho nhân viên (loại `PIECE`, có công tắc ở Thông báo).
- API `/api/v1/piece`: `products` (+ `/{id}/prices`), `entries` (`?from&to&employeeId&departmentId&productId&status&keyword&page&size`, `approve|reject`, `approve-bulk` ≤ 62 ngày, lô 50 dòng / giao dịch). Logic ở `PieceService`; tên biến ở `PieceVariableService` (tiền tố `PIECE_` dành riêng — biến Global / mã khung giờ không được bắt đầu bằng nó).
- Lương: `PiecePayrollService.variables` (gọi trong `PayrollService.computePayroll` ngay sau KPI) lấy bản ghi APPROVED trong kỳ, đơn giá theo `work_date`, nhân hệ số bậc lương hiệu lực ở ngày cuối kỳ; biến `PIECE_PAY`, `PIECE_PAY_OFFDAY` (ngày nghỉ hằng tuần), `PIECE_PAY_HOLIDAY` (ngày lễ), `PIECE_COEF`, `PIECE_<MÃ>_QTY`, `PIECE_<MÃ>_PAY` (mọi sản phẩm của công ty luôn có biến, = 0 khi không có). Hệ thống KHÔNG tự cộng `PIECE_PAY` vào lương — công ty tự đặt trong công thức của bậc lương PIECE. Thiếu đơn giá ở ngày làm → 400 `error.piece.price_missing|NV|mã|ngày`. Phiếu lưu `payrolls.piece_snapshot` (chép lại khi tính lại).
- Chưa làm: màn hình Flutter (menu "Sản lượng", hộp Bậc lương chọn loại + hệ số, thẻ bật / tắt ở Cài đặt công ty, ghi / duyệt), trợ giúp, seed, khoán tổ nhóm, đơn giá bậc thang, trừ phế phẩm, Excel sản lượng, số lượng thập phân, ước tính chi phí bậc PIECE ở Tổng quan. Test: `PieceCalcTest` (thuần), `PieceTest` (tích hợp, cần Docker → chạy ở CI).

## Sổ tệp lưu trữ & dung lượng (V86, 16/11/2026 — nhánh `dev`; tính năng công ty `FILE_STORAGE`)
- Bảng `storage_files` (lõi; chỉ khoá ngoại tới `companies`): MỖI TỆP một dòng — `storage_key` (unique), `category`, `size_bytes` (**DB nhớ kích thước để tính dung lượng**, không liệt kê kho mỗi lần), `file_name`, `content_type`, `created_by`, `deleted_at` (mất khỏi kho thì đánh dấu, không tính). Có `company_id` nên `CompanyPurgeService` xoá theo công ty. Thống kê: `StorageFileRepository.usageAll|usageOf` (công ty × loại).
- Nơi ghi tệp PHẢI ghi sổ: `DocumentStorageService.store(công ty, bytes, tên, kiểu, loại, người)` (tài liệu `DOCUMENT`, KPI, quy trình; bản 4 tham số cũ không ghi sổ), `UploadController` (`UPLOAD`: ảnh / tệp tải lên), `ExcelHistoryHelper` (`EXCEL_HISTORY`). `StorageRegistry.record` chạy giao dịch riêng, lỗi chỉ ghi log (không làm hỏng việc lưu tệp). Bộ nhớ đệm phiếu in (`documents/<số>/print/`) KHÔNG ghi sổ từng tệp (nhiều, tự dọn). Mã loại riêng của module: khai báo ở module (nhân sự: `HrmStorageCategoryResolver.KPI|WORKFLOW`), lõi không biết nghiệp vụ.
- `StorageScanService` (`POST /admin/storage/scan`, nền, một lượt một lúc): liệt kê kho (S3 `ListObjectsV2` theo trang / thư mục local), thêm tệp có từ trước khi có sổ (kích thước từ kho; công ty lấy từ khoá `documents/<id>/`, `company-<id>/` hoặc bảng `excel_history`), sửa kích thước lệch, đánh dấu tệp đã mất; loại do các `StorageCategoryResolver` (bean của module) nhận ra, không ai nhận = `OTHER`. KHÔNG xoá / sửa tệp nào trong kho. Chưa có job quét định kỳ.
- API: `GET /admin/storage/summary` (system admin: tổng + từng công ty + loại + trạng thái quét); phía công ty dùng màn Quản lý file (route `/api/v1/storage/**` thuộc tính năng `FILE_STORAGE`; KHÔNG còn thẻ "Lưu trữ" ở Cài đặt công ty / `GET /storage/usage` — chủ dự án bỏ 17/11/2026, tổng dung lượng hiện ở đầu màn Quản lý file, cộng từ cây thư mục nên đúng phạm vi người xem được). FE: tab "Lưu trữ" ở /admin (`screens/admin/storage_tab.dart`), `core/utils/storage_utils.dart` (nhãn loại, "12,3 MB · 4 tệp"), `formatFileSize` ở `text_utils`. Test: `StorageFilesTest` (cần Docker → CI). - **Màn Quản lý file (menu "Quản lý dữ liệu" (đổi tên từ "Quản lý file" 17/11/2026; cả nhóm quyền `STORAGE` ở màn Phân quyền) nhóm Hệ thống, route `/storage-files`, 16/11/2026):** cây thư mục loại → tháng tạo, tìm theo tên, tải bằng link ký 5 phút (`GET /api/v1/storage/tree|files|files/{id}/link`, `StorageFileService`, FE `screens/storage/storage_files_screen.dart`). **Quyền theo TỪNG LOẠI tệp, không có đường vòng:** `StorageAccessPolicy` (điểm mở rộng, bean của module; nhân sự: `HrmStorageAccessPolicy` — tài liệu / KPI / quy trình cần quyền XEM của nghiệp vụ đó VÀ được xem cả công ty, người bị giới hạn phòng ban dùng màn riêng), lịch sử Excel xét TỪNG TỆP bằng `ExcelHistoryAccess.canDownload` (cùng MỘT quy tắc với màn Xuất / Nhập Excel: người tạo, hoặc người đủ quyền xuất mọi loại trong tệp + xem cả công ty + quyền dữ liệu nhạy cảm; không có chuyện mọi người thấy hết), nhưng chỉ người tạo xoá được; loại khác cần `COMPANY_SETTING_MANAGE`. Mỗi lần tải ghi nhật ký `STORAGE_FILE_DOWNLOAD`. **Chọn nhiều:** `POST /api/v1/storage/files/zip {ids}` (tối đa 100 tệp, tổng ≤ 50 MB tính từ `size_bytes` trong sổ TRƯỚC khi đọc kho; một tệp không được xem → 403 cả lượt) và `POST /api/v1/storage/files/delete {ids}` (tối đa 200; tệp không được phép bị bỏ qua + báo `skipped`, mỗi tệp một giao dịch). **Xoá HẲN khỏi kho, không hoàn tác** (nhật ký `STORAGE_FILE_DELETE`): ai xoá được do `StorageAccessPolicy.canDelete` + `beforeDelete` (dọn tham chiếu cùng giao dịch) — tài liệu nhân sự cần `EMPLOYEE_DOCUMENT_EDIT` xem cả công ty và bản ghi tài liệu được đánh dấu xoá theo; lịch sử Excel chỉ tệp của mình (dòng lịch sử giữ, bỏ liên kết tệp); loại "khác" cần `COMPANY_SETTING_MANAGE`; **KPI, quy trình (chứng từ) và ảnh / tệp tải lên (đang được dữ liệu tham chiếu bằng địa chỉ) KHÔNG xoá được ở đây**. Item trả `deletable`. Thêm loại tệp mới = khai báo mã + quyền ở module (không sửa màn). `link()` KHÔNG để `@Transactional(readOnly)` vì ghi nhật ký.
- **Thư mục tự tạo + tải lên (V87, 17/11/2026):** khu vực "File của công ty" trong màn Quản lý file; các thư mục theo loại (gốc) CỐ ĐỊNH, không đổi tên / không tải lên được. Bảng `storage_folders` (lồng nhiều cấp, tối đa 5 cấp, 500 thư mục / công ty, tên 1–100 ký tự không chứa `/ \\`, không trùng tên cùng cấp không phân biệt hoa thường) + `storage_files.folder_id`; tệp tải lên là loại `FOLDER` (vào sổ tệp như mọi tệp nên tính vào dung lượng, tải / xoá / tìm như các tệp khác, KHÔNG nằm trong cây loại cố định). API `GET|POST /storage/folders`, `PATCH|DELETE /storage/folders/{id}` (chỉ xoá thư mục TRỐNG: còn tệp hoặc thư mục con → 409 `folder_not_empty`); tệp đã xoá còn dòng trong sổ được gỡ liên kết thư mục (`detachDeletedFiles`) trước khi xoá thư mục, nếu không khoá ngoại `fk_storage_file_folder` chặn, `POST /storage/folders/{id}/upload` (field `files`, ≤ 20 tệp / lần, mỗi tệp ≤ 20 MB, chỉ PDF / ảnh / Word / Excel — kiểm cả kiểu nội dung lẫn đuôi; tệp không hợp lệ bị bỏ qua và báo `skipped`). **Quyền riêng (V88, 17/11/2026, nhóm `STORAGE`):** `STORAGE_VIEW` (xem / tải khu vực File của công ty), `STORAGE_UPLOAD` (tạo thư mục, tải lên) và `STORAGE_MANAGE` (đổi tên, xoá tệp / thư mục) — hai quyền sau cần có Xem; V88 cấp cả ba cho vai trò / tài khoản đang có `COMPANY_SETTING_MANAGE`; mã quyền `STORAGE_*` thuộc tính năng `FILE_STORAGE` (`HrmFeatureModule`); loại tệp "khác" (`OTHER`) vẫn cần `COMPANY_SETTING_MANAGE`, loại của module khác theo quyền module đó. Menu hiện khi có một trong `STORAGE_VIEW`, `COMPANY_SETTING_MANAGE`, `EMPLOYEE_DOCUMENT_VIEW`, `KPI_VIEW`, `WORKFLOW_VIEW`. Test `StorageFilesTest.storagePermissions`. Nhật ký `STORAGE_FOLDER_CREATE|RENAME|DELETE`, `STORAGE_FILE_UPLOAD`. Chưa quét virus. **Đổi tên tệp (17/11/2026):** `PATCH /api/v1/storage/files/{id}` {name} — chỉ tệp loại `FOLDER` + `COMPANY_SETTING_MANAGE` (item trả `renamable`), đổi tên hiển thị `file_name` (khoá trong kho giữ nguyên), phải giữ nguyên đuôi (`error.storage.rename_ext`), nhật ký `STORAGE_FILE_RENAME`; FE: nút ⋮ mỗi dòng tệp (Tải về / Đổi tên / Xoá). **Sắp xếp:** `GET /storage/files?sort=date|name|size&dir=asc|desc` (mặc định mới nhất; khoá lạ → ngày giảm dần; sắp theo máy chủ để phân trang đúng), FE nút "Sắp xếp" cạnh "Chọn nhiều"; thư mục con hiện đầu danh sách khi vào thư mục (ẩn khi đang tìm kiếm). Test: `StorageFilesTest.userFolders`.
- Chưa làm: chuyển tệp giữa thư mục, hạn mức dung lượng, xoá / dọn tệp mồ côi, quét định kỳ, ghi sổ cho ảnh dùng URL công khai ngoài `UploadController`.

## Log máy chủ & tra lỗi (30/10/2026 — đã lên `main`)
- Prod ghi log ra `/data/logs/bosskin.log` (`LOG_FILE`; Vibe Host chỉ giữ ~111 dòng cuối). Xoay vòng 10 MB / ngày, không tự xoá; `service/LogArchiveService` đưa tệp đã xoay vòng lên S3 `system-logs/<ALERT_ENV_LABEL>/` (30 phút / lần). Đọc: tab **Nhật ký máy chủ** ở /admin (`screens/admin/server_logs_tab.dart`) hoặc `/admin/logs`, `/admin/logs/files`, `/admin/logs/download` (`AdminLogController`, `LogTailService`; chỉ SYSTEM_ADMIN, tên tệp lấy từ danh sách nên không đi ra ngoài thư mục log). Lỗi 500 ghi thêm dòng `LOI500 rid=…` (`ApiExceptionHandler`). Test: `LogTailServiceTest`. Chi tiết: `docs/runbook.md` mục 6.
- Client đóng kết nối giữa chừng (bản đồ kéo / thu phóng huỷ các ô `/map-tiles/**` đang tải → `AsyncRequestNotUsableException`, `ClientAbortException`, "Broken pipe" / "Connection reset") **không phải lỗi 500**: `ApiExceptionHandler.isClientAbort` bỏ qua, không ghi `LOI500`, không báo cảnh báo `system-error` (02/11/2026). Test: `ApiExceptionHandlerClientAbortTest`.
- **System admin đăng nhập thay công ty (`SysAdminImpersonateUser`) có `getId() == null`** — mọi chỗ so sánh / truy vấn theo `user.getId()` phải chịu được null (đã sửa `/profile`, cài đặt thông báo, bản ghi KPI, tải lại file Excel). Quét lỗi này: gọi các API bằng token đăng nhập thay và tìm 5xx.
- Tải lại file Excel đã xuất (`UniversalExcelController.canDownloadHistory`): người tạo, hoặc người cùng công ty có `excel.export` + quyền xuất của MỌI loại trong file + xem cả công ty (không giới hạn phòng ban) ở từng loại; loại `employee` cần thêm `EMPLOYEE_SENSITIVE_VIEW`. File nhập / báo cáo chỉ người tạo. Lịch sử (`getHistoryPaged`) quét theo lô 200 dòng (tối đa 5000) để hiện đủ file của người khác. Test: `ExcelHistoryDownloadTest` (cần Docker).
- Số liệu truy cập: từ 03/11/2026 trang công khai không còn nhúng công cụ thống kê nào (đã gỡ Ahrefs; không cookie theo dõi, không cần biểu ngữ cookie; xem `docs/runbook.md` mục 6). Thêm công cụ thống kê mới thì phải xin đồng ý trước khi nạp và sửa CSP ở `landing/hrm/nginx.conf`.

## Tự xoá dữ liệu theo thời hạn lưu (V73, 03/11/2026 — nhánh `dev`; MẶC ĐỊNH TẮT)
- Thực hiện đúng thời hạn đã công bố ở Chính sách bảo vệ dữ liệu / Điều khoản dịch vụ. `service/RetentionService` (`@Scheduled` 03:40 giờ VN, `app.retention.*` / env `RETENTION_*`, xem `docs/runbook.md`): xoá công ty dùng thử hết hạn quá 90 ngày, công ty bị vô hiệu hoá quá 6 tháng (`companies.deactivated_at`), yêu cầu dùng thử không thành khách quá 6 tháng. Mã trong `RETENTION_PROTECT_CODES` không bao giờ bị xoá. Nhật ký thao tác / đăng nhập chỉ cam kết giữ TỐI THIỂU 12 tháng nên không bị xoá riêng (chỉ đi theo công ty khi công ty bị xoá).
- **Xoá cứng, không hoàn tác** nên `RETENTION_ENABLED=false` mặc định; bật thì mặc định `RETENTION_DRY_RUN=true` (chỉ ghi log danh sách). Trước lần xoá thật đầu tiên: sao lưu DB + xem `GET /admin/retention/preview` (system admin). Chạy tay: `POST /admin/retention/run {"dryRun":false}` (cũng cần `RETENTION_ENABLED=true`, nếu không 409 `error.retention.disabled`). Mỗi lượt tối đa `RETENTION_MAX_COMPANIES_PER_RUN` (3) công ty. Mỗi lần xoá ghi `RETENTION_PURGE` (nhật ký, chỉ mã công ty + số dòng) và báo đội qua kênh thông báo quản trị (chủ đề `retention`).
- `service/CompanyPurgeService`: **không liệt kê bảng bằng tay** — đọc đồ thị khoá ngoại từ `information_schema` lúc chạy (bảng thuộc công ty = có cột `company_id`, hoặc có khoá ngoại tới bảng thuộc công ty, đi từng tầng; xoá tầng sâu trước), một giao dịch, tắt kiểm tra khoá ngoại trong phiên đó, lỗi giữa chừng huỷ hết. Thêm bảng mới chứa dữ liệu công ty: có `company_id` hoặc khoá ngoại tới bảng đã thuộc công ty là tự được xoá; bảng KHÔNG có cả hai thì phải thêm xử lý ở đây. Dòng `companies` còn lại chỉ giữ mã + đuôi email, thông tin liên hệ bị xoá, `purged_at` ghi (công ty đã xoá không xử lý lại, không bật lại được `error.company.purged`); `trial_signups` của công ty bị xoá (email có thể đăng ký dùng thử lại). Tệp: `DocumentStorageService.deleteCompanyFiles` (`documents/<id>/` và `company-<id>/`). Test: `RetentionTest` (cần Docker → CI); đã thử thật trên DB thử: công ty mẫu 4.388 dòng / 28 bảng / 3 tệp bị xoá, công ty khác nguyên vẹn, chạy lại không xử lý lại.
- Chưa làm: báo trước cho khách (email) trước khi xoá, xoá nhật ký đăng nhập / thao tác quá hạn riêng, chức năng xoá dữ liệu một người theo yêu cầu (xử lý tay qua email).

## Gói cho AI (30/10/2026 — giai đoạn 1; thiết kế: `docs/thiet-ke/goi-ai.md`)
- Tính năng `AI_PACK` (nhóm Báo cáo, cần `DATA_EXCEL`; `FeatureRoutes` `/api/v1/ai-pack/**`), quyền = `excel.import`. Không có migration. Backend `com.bosskin.aipack`: `AiPackSection` (SPI) + `DescriptorSection` (tự sinh cho mọi loại Excel trong `AiPackRegistry.PACK_TYPES`) + `FormulaCatalogSection` (biến + hàm, kèm biến khung giờ / KPI / sản phẩm của công ty); `AiPackService.build` (khung prompt `resources/aipack/prompt_vi|en.md`, chữ `aipack.*` ở `messages_*.properties`); `AiPackImportService` (JSON → dòng → ĐÚNG đường nhập Excel `UniversalExcelService.workbookFromMultiRows` + `previewImport` + `importAll`; chỉ MERGE, không xoá; nhập thật bị từ chối khi xem trước còn lỗi; không bọc giao dịch ngoài; ngày hiệu lực công thức không được trước hôm nay `error.aipack.effective_date_past`). Dữ liệu thật trong gói cần thêm quyền `excel.export`; tên bộ KPI / sản phẩm / khung giờ của công ty nằm trong khối ```text```.
- **Cột và dữ liệu của gói lấy qua `UniversalExcelService.exportTable`** (cùng `selectColumns` với file Excel xuất) — đổi cột Excel thì gói tự theo; không viết đường đọc dữ liệu riêng. Loại theo người (`employee`, `leave_grant`, `shift_assignment`, `attendance`, `payroll`) chỉ kèm dữ liệu thật khi tích "Kèm dữ liệu cá nhân" (mặc định tắt; chọn loại đó ở phần Xuất thì FE tự tích); phân ca / chấm công / bảng lương chỉ tháng hiện tại, tối đa 200 dòng / loại, gói tối đa 400.000 ký tự. `payroll` chỉ để tham khảo (không nhập lại).
- API: `GET /sections`, `POST /build {mode, scope[], need, includeMoney, includePersonal}`, `POST /preview|/apply {json, formulaEffectiveDate}`; file `.json` tải lên `/excel/preview-import` / `/excel/import` cũng đi qua gói AI (`AiPackImportService.looksLikeJson`). Ngày hiệu lực công thức do người dùng chọn ở bước xem trước (ghi đè ngày AI trả). Nhật ký `AI_PACK_EXPORT` (không lưu nội dung gói) / `AI_PACK_IMPORT`. Chọn công thức / biến thì gói tự kèm danh mục biến và hàm.
- FE: `widgets/ai_pack_dialog.dart` (hộp tạo gói + `AiRiskNotice`), `widgets/ai_json_import_dialog.dart` (dán JSON / file `.json`, bọc `UniversalImportPreviewDialog` thêm `header` + `confirmEnabled`), `data/repositories/ai_pack_repository.dart`; nút ở màn Import / Export (cạnh Chọn & Xuất / Tải file mẫu) và Thiết lập nhanh (chế độ File Excel). Test: `AiPackTest` (9 ca).
- **Loại dữ liệu trong Excel chung + gói AI (30/10/2026, đợt 1)**: ngoài 13 loại gốc còn `company_setting`, `document_type`, `work_calendar`, `shift_rotation`, `leave_accrual_rule`, `time_band`, `salary_grade_band_rate`, `timeclock_device` (mỗi loại một descriptor; danh mục nhỏ kế thừa `service/descriptor/CatalogDescriptor` — vòng nhập chung: bỏ dòng không lệnh, kiểm tính năng bật, DELETE (`checkRemove` chạy cả khi xem trước), xem trước không ghi, "không đổi"). Thêm loại mới = descriptor + `ExcelModulePermissions.RULES` + `AiPackRegistry.PACK_TYPES` + `DescriptorSection.featureOfType` + khoá `excel.sheet/col/example/note.*` vi + en + chip ở `excel_import_export_screen._buildTypes` + `_typeLabel` ở `universal_import_preview_dialog` + nhãn `excelModule*` + test vòng xuất → sửa → nhập ở `ExcelRoundTripTest`. **Lỗi từ service ném qua ranh giới giao dịch tham gia sẽ đánh dấu cả lượt nhập là rollback-only** (500 `UnexpectedRollbackException`): kiểm trước ở bước xem trước bằng hàm không `@Transactional` (vd. `TimeBandService.validateNewCode`).
- **Rà soát phần xuất (01/11/2026)**: loại nghỉ phép có thêm cột `leaveType.requiresBalance` (Trừ quỹ phép; để trống = tạo mới theo cột Có lương như màn hình, sửa giữ nguyên) — trước đó nhập từ Excel / AI tạo loại không lương vẫn bị "trừ quỹ" (mặc định true) nên đơn nghỉ đòi số dư; `ExcelModulePermissions.featureOf("salary_grade")` = `PAY_BASIC` (khớp `FeatureRoutes`). Cài đặt chấm công theo phòng ban (01/11/2026): hộp sửa phòng ban có mục "Chấm công của phòng ban" (dung sai vào / ra, làm tròn vào / ra / giờ ngày-đêm-OT; trống = lấy của phòng cha → công ty như `AttendanceCalculationService.resolvePolicy`); `DepartmentDTO.CreateRequest.attendanceSettingsSet=true` ghi đè cả 5 giá trị kể cả null (thiếu cờ = giữ như app cũ); 5 cột tương ứng ở Excel / gói AI loại `department` (cả `DepartmentDescriptor` và `DepartmentController`; ô trống = giữ, `-` = bỏ về công ty; sai giá trị → `error.department.rounding_invalid|tolerance_invalid`). Chưa làm: quản lý phòng (`managerId`) — màn hình phòng ban cũng chưa có ô chọn (PUT không gửi `managerId` thì bị bỏ). Test: `ExcelRoundTripTest.departmentAttendanceColumns|departmentAttendanceFlag`. File mẫu `tools/onboarding/mau` chưa tạo lại cho cột mới (cột tuỳ chọn, mẫu cũ vẫn nhập được). Test: `AiPackTest.leaveTypeRequiresBalance`.
- **Hướng dẫn riêng cho AI theo loại (01/11/2026)**: `DescriptorSection.GUIDE_TYPES` + khoá `aipack.guide.<loại>` ở `messages_vi|en.properties`, in ngay sau bảng cột của loại đó. Hiện có `shift_rotation`: mẫu xoay ca CHỈ là chu kỳ (mã ca từng ngày, `0` = nghỉ); "Bỏ qua ngày lễ" / "Bỏ qua ngày nghỉ theo lịch làm việc" (chu kỳ dừng ở ngày nghỉ, tiếp tục đúng vị trí ở ngày làm kế tiếp; ngày nghỉ do lịch làm việc của công ty quyết định, không mặc định T7 / CN, gói dặn AI không tự đoán) là lựa chọn lúc **Áp dụng mẫu** (`ShiftRotationDTO.GenerateRequest.skipHolidays/skipRestDays`), không lưu ở mẫu nên không có cột / trường trong gói; gói dặn AI cách viết chu kỳ (theo ngày làm việc thì chỉ gồm ngày làm, ví dụ `CA1,CA2`, và bảo người dùng bật tuỳ chọn). Muốn đưa hai cờ vào mẫu cần migration + cột Excel + ô trên màn mẫu. Test: `AiPackTest.rotationGuide`.
- **Cài đặt công ty** (`CompanySettingKeys`: MỘT danh mục khoá `nhóm.tên`, kiểu, quyền riêng, `aiWritable`): xuất = cấu hình hiện tại; nhập CHỈ chồng các dòng có giá trị lên `CompanySettingKeys.toUpsert(cấu hình hiện tại)` rồi `CompanySettingService.update` một lần (`update` là thay toàn bộ — không bao giờ gửi bản thiếu); ô trống = giữ, `-` = bỏ (khoá `nullable`); khoá có quyền riêng (`KPI_MANAGE`, `PIECE_MANAGE`, `TIME_BAND_MANAGE`, tỷ lệ BH công ty đóng cần `PAYROLL_VIEW`) kiểm theo người nhập; nhật ký `COMPANY_SETTING_IMPORT` (cũ → mới). Khoá nhạy cảm (`aiWritable=false`: lương, bảo hiểm, múi giờ / tiền tệ, chế độ duyệt, công tắc KPI / sản phẩm / khung giờ) chỉ nhập bằng Excel — gói AI trả `error.aipack.setting_not_ai_writable|khoá`. Thêm cài đặt mới ở `CompanySettingDTO` → thêm một dòng ở `CompanySettingKeys` + `setting.<khoá>` (+ `setting.hint.<khoá>`) ở `messages_*.properties`.
- **Máy chấm công qua Excel / AI** (`TimeclockDeviceDescriptor`, 31/10/2026 — mở rộng cho máy **CUSTOM**; thiết kế: `docs/thiet-ke/may-cham-cong.md` mục "Cấu hình qua gói AI"): "CUSTOM" không phải loại máy mới = loại chung `GENERIC` (máy đẩy lên, `tcDevice.mode=PUSH`) hoặc `HTTP_PULL` (server gọi vào máy, `PULL`) với `mapping` / `pull` công ty tự khai báo. Cột mới: `tcDevice.id` (có mã = sửa đúng máy, đổi tên không tạo máy trùng), `mode`, ba ô JSON `tcDevice.mapping` / `pull` / `driverConfig` (trong gói AI là ĐỐI TƯỢNG JSON lồng nhau — `AiPackRegistry.JSON_COLUMNS`; Excel là chuỗi JSON), `secretStatus` (chỉ xem). Logic ở `service/TimeclockConfigIo` (hàm thuần): **xuất** không bao giờ có mật khẩu / token / mã nhận dữ liệu; giá trị header / tham số URL / thân yêu cầu có dạng bí mật viết thẳng bị che bằng `********` (biến `{password}` / `{token}` giữ nguyên); cấu hình chỉ cho người có `TIMECLOCK_MANAGE`. **Nhập**: khoá bí mật (`password`, `token`, `secrets`…) và giá trị bí mật viết thẳng bị từ chối (`error.timeclock.import_secret_not_allowed`), khoá lạ báo lỗi (`import_unknown_key`; bộ khoá khớp DTO — test `TimeclockConfigIoTest.keySetsMatchDtos`), **sửa = gộp từng phần** (khoá không gửi giữ nguyên cả cấu hình lẫn bí mật đã lưu; `null` bỏ khoá; header gộp theo tên; `********` = giữ giá trị cũ), so sánh bằng cây JSON đã chuẩn hoá nên nhập lại nguyên bản xuất = "không đổi" (không tăng `config_version`). Tạo mới: ZK_ADMS / GENERIC / HTTP_PULL / `CUSTOM`+`mode` / ZK_TCP / WebSocket / MQTT (hai loại sau cần `mapping`; `driverConfig` chỉ nhận khoá của từng driver — `TimeclockDeviceDescriptor.DRIVER_KEYS`, bí mật bị từ chối), luôn TẮT, **không phát mã nhận dữ liệu** (người quản lý bấm "Tạo lại mã"), cho phép chưa có mật khẩu gọi vào máy (`TimeclockService.createImportedDevice` / `updateImportedDevice`, `TimeclockPullService.apply(..., allowMissingSecret)`). Trạng thái "chờ bí mật" **suy ra từ dữ liệu** (không có cột): `TimeclockService.isPendingSecret` (HTTP_PULL có `authType` ≠ NONE mà chưa có mật khẩu, GENERIC chưa có mã, máy driver mà `driver.normalize` với bí mật đã lưu báo thiếu — vd. WebSocket `BEARER` chưa có token; máy driver TẮT được giữ cấu hình chưa đủ bí mật, kiểm nghiêm khi bật; `applyDriver(..., lenient)` dùng bí mật giả để kiểm dạng cấu hình), trả ở `DeviceResponse.pendingSecret`; bật máy khi còn thiếu → 409 `error.timeclock.secret_missing` (cả khi sửa từ gói AI / Excel); đổi địa chỉ / địa chỉ đăng nhập / tên đăng nhập thì mật khẩu cũ không đi theo (như màn hình). Xem trước tóm tắt theo dạng `đường.dẫn:cũ→mới` (CREATE: `preview.create:…`). Mô tả cho AI: `aipack/TimeclockSchemaSection` (JSON Schema + quy tắc + ví dụ PUSH / PULL / sửa từng phần ở `resources/aipack/timeclock_vi|en.md`, tự đi kèm khi chọn phần Máy chấm công; giới hạn trong đó phải khớp `TimeclockMappingParser` / `TimeclockPullService`). Test: `TimeclockAiPackTest` (vòng xuất → AI → xem trước → lưu → đọc lại, bí mật, tương thích), `TimeclockConfigIoTest`, `ExcelRoundTripTest.timeclockDevices`.
- **Khoá (bảo vệ) header / tham số URL của máy gọi vào (31/10/2026)**: thay cách đoán bí mật theo tên. `TimeclockPull.lockedHeaders` / `lockedParams` = danh sách tên được bảo vệ (biểu tượng khoá ở `KeyValueRowsField`): giá trị bị che `********` ở bản xuất gói AI / Excel VÀ ở dữ liệu trả cho màn hình (`TimeclockConfigIo.screenView`, dùng trong `TimeclockService.toResponse`); lưu / nhập với `********` = giữ giá trị đã lưu (`TimeclockPullService.restoreScreenMarks`; đường nhập là `resolveMarks`). Chưa có danh sách (máy cũ / màn hình cũ không gửi) thì dòng đã có giữ trạng thái đã lưu, dòng mới theo mặc định: **tên không nằm trong danh sách tên an toàn thì khoá** (`SAFE_HEADERS` Accept, Content-Type, User-Agent…; `SAFE_PARAMS` from, to, page, limit, offset…; tên so không phân biệt hoa thường, bỏ `-_.`). Giá trị chỉ gồm biến (`{from}`, `Bearer {token}`) không bao giờ bị che. **Nhập AI / Excel không đụng dòng đã có và đang khoá** (giữ giá trị + trạng thái khoá đang lưu, không báo lỗi: `TimeclockConfigIo.keepProtected`); dòng mới thêm nhập bình thường, tên lạ mặc định khoá (`importLocked` / `settleLocks`), trừ khi gói liệt kê danh sách khoá không có tên đó. Mở khoá chỉ ở màn hình (người có `TIMECLOCK_MANAGE`). Vẫn đoán theo tên cho **địa chỉ (`?k=v`) và thân yêu cầu** (không có danh sách tên — giới hạn còn lại). Test: `TimeclockConfigIoTest`, `TimeclockPullTest.lockedHeadersProtectedOnScreen`, `TimeclockAiPackTest.lockedHeadersCannotBeUnlockedByPack`.
- **Cách đọc dữ liệu mở rộng (31/10/2026)** — dùng chung cho máy đẩy / gọi vào máy / WebSocket / MQTT / nhập file / ô thử (`TimeclockMappingParser`): `filters` (≤ 5 điều kiện `EQ | NE | IN | NOT_IN | EXISTS | NOT_EXISTS`; bản ghi không thoả bị bỏ qua, KHÔNG tính là lỗi), `codeFallbackFields` (≤ 3 trường mã dự phòng), `codeStripLeadingZeros`, `codePrefix` / `codeSuffix` (≤ 8 ký tự `[A-Za-z0-9._-]`, đưa mã trên máy về "Mã chấm công" của nhân viên). **Máy đẩy lên đọc header của yêu cầu**: trường dạng `header:<Tên>` (mã, giờ, ngày, bộ lọc, mã dự phòng) lấy giá trị từ header HTTP (`TimeclockMappingParser.parse(..., headers, ...)`, `TimeclockPushController.headers` bỏ `Authorization` / `Cookie` / `X-Timeclock-Token`; ô thử `POST /timeclock/mapping/test` nhận `headers` giả định); mã nhận dữ liệu của máy đẩy lên vẫn gửi được bằng header `X-Timeclock-Token` hoặc `Authorization: Bearer` (không bắt buộc nằm trong địa chỉ). Không dùng biểu thức chính quy (cổng nhận dữ liệu công khai). Thêm trường mới vào `TimeclockMapping` → chép ở `normalizeExtras` (không thì bị rơi khi lưu) + `TimeclockConfigIo.MAPPING_KEYS` + schema `timeclock_*.md`. Test: `TimeclockMappingExtrasTest`.
- **Nhập kết quả AI báo lỗi cụ thể (31/10/2026)**: `AiPackImportService.parse` phân biệt `json_invalid` (sai cú pháp / bị cắt), `json_no_data` (thiếu khối ngoài cùng), `version_missing`, `fingerprint_missing`, `data_empty`, `row_empty` (dòng không khớp khoá nào, kèm các khoá lạ) thay cho lỗi chung "File trống".
- **Đợt 2 (30/10/2026, nhánh `dev`)**: thêm `dependent` (người phụ thuộc, khoá mã NV + họ tên; ghi qua `DependentService`, MST / CCCD che như dữ liệu nhạy cảm), `job_history` (quá trình công tác, khoá mã NV + ngày hiệu lực; CHỈ thêm mốc mới / xoá mốc chưa tới ngày, mốc có sẵn đổi nội dung → `error.job_history.exists`), `labor_contract` + `contract_allowance` (hợp đồng + phụ cấp gốc; ghi qua `ContractService.processRow` / `processAllowances` — bắt lỗi theo dòng TRONG service nên không làm lượt nhập rollback-only; `validateParsed` kiểm hợp đồng TRƯỚC khi gán lên entity nên dòng lỗi không để lại dữ liệu sai; phụ cấp theo kiểu GỘP: dòng = thêm / sửa đúng mã đó, ô trống giữ giá trị cũ, DELETE bỏ mã đó, phụ cấp không nhắc tới giữ nguyên; không xoá / chấm dứt / phụ lục qua Excel), `holiday` (ngày lễ qua `HolidayService.processRow`), `piece_product` + `piece_price` (lương sản phẩm; sản phẩm đã có sản lượng không xoá; đổi giá = xoá mốc + thêm lại). Các loại theo người đều vào `PERSONAL_TYPES` của gói AI; tham chiếu mã do sheet trước cùng file tạo được `PENDING_REFS` bỏ qua lỗi. `CatalogDescriptor.currentUserId()` cho lớp con cần gọi service theo quyền người nhập. Test: `ExcelRoundTripTest` (dependents, jobHistories, contracts, holidaysCommon, pieceProductsAndPrices).
- **Đợt 3 (30/10/2026, nhánh `dev`)**: `piece_entry` (sản lượng: chỉ tạo bản ghi CHỜ DUYỆT / sửa số lượng + ghi chú / xoá, không duyệt qua file; `PieceService.importEntry`), `kpi_set` (cấu hình trong MỘT ô JSON; vai trò xem / ghi không đổi qua Excel; cấu hình giống bản đang có = không đổi, không tăng phiên bản), `kpi_assignment`, `kpi_target` (một dòng = một chỉ tiêu), `workflow_template` (ô + bước JSON, người duyệt bằng `roleName` / `userEmail` thay id), `role` + `user_role` (CHỈ Excel, không trong `PACK_TYPES` nên gói AI không nhận / không gửi; `AccessImportService` dùng đúng `GrantGuard` / `AccountGuard` của màn hình, bảo vệ chỉ áp khi thật sự có thay đổi nên nhập lại nguyên file xuất vẫn "không đổi"; không xoá vai trò / tài khoản qua file; phạm vi phòng ban theo quyền giữ nguyên). Mẫu chung: mỗi service có hàm `import…`/`processRow` bắt `ResponseStatusException` TRONG lớp (gọi hàm cùng lớp) để lỗi theo dòng không làm cả lượt nhập rollback-only. Chặn thêm: gói AI tối đa 500 dòng mỗi loại (`error.aipack.too_many_rows`); đổi `payroll.payrollCutoffDay` qua Excel / AI khi còn phiếu lương nháp → `error.company_setting.cutoff_has_drafts`. Test: `ExcelRoundTripTest` (pieceEntries, kpiSetsAssignmentsTargets, workflowTemplates, rolesAndUserRoles), `AiPackTest.rowCapAndNoAccessTypes`.
- Bổ sung 30/10/2026 (sau advisor review): `kpi_entry` (cột Mã bản ghi: có = sửa / xoá, trống = tạo; giá trị trong ô JSON), `shift_registration_round` (đợt, phòng ban theo mã, DRAFT / OPEN / CLOSED; đăng ký + duyệt vẫn ở màn hình). Ô trống = GIỮ NGUYÊN ở mục tiêu KPI (xoá: lệnh DELETE hoặc `-`), `active` / `selfEntry` / mô tả bộ KPI và mẫu đơn. Sản lượng: khớp không duy nhất (nhiều lô cùng ngày cùng sản phẩm) → `error.piece.import_ambiguous`, lệnh CREATE luôn thêm bản ghi mới; số lượng thập phân bị từ chối. Gói AI luôn che CCCD / MST / số tài khoản / sổ BHXH (giữ 4 số cuối; gửi lại bản che = giữ nguyên) kể cả khi người xuất có quyền xem dữ liệu nhạy cảm (`DescriptorSection.SENSITIVE_KEYS`).
- `timeclock_code` (30/10/2026): mã máy chấm công của nhân viên qua Excel / gói AI (`EmployeeService.importTimeclockCode`; cần EMPLOYEE_UPDATE + phạm vi; ô trống giữ, `-` xoá; trùng mã trong cùng file bị từ chối). Test `ExcelRoundTripTest.timeclockCodes`.
- Chưa làm: vị trí chấm công riêng của từng nhân viên (`employee_locations`), phạm vi phòng ban theo từng quyền của vai trò, quyền gắn riêng cho tài khoản, phụ lục + chấm dứt hợp đồng qua Excel, duyệt sản lượng qua file (cố ý không làm), so băm JSON giữa xem trước và nhập (nhập luôn kiểm lại toàn bộ nên chưa cần), mẫu đơn quy trình, đợt đăng ký lịch, vai trò + người dùng (chỉ Excel nếu làm, AI không nhập; cần quyền `ROLE_MANAGE` / `USER_MANAGE`, không tự nâng quyền, vai trò hệ thống khoá), mẫu theo ngành, mẫu nhân viên ẩn danh, lọc theo phòng ban cho dữ liệu theo người, tính thử công thức, so băm JSON giữa xem trước và nhập, trần số dòng tạo mới mỗi loại.

## Kênh thông báo cho quản trị (26/10/2026 — nhánh `dev`)
- Khung dùng chung `service/notify/`: `NotifyService.publish(NotifyMessage)` (hoặc `publishAfterCommit` khi đang trong giao dịch) → chọn kênh theo chủ đề → gửi. Kênh = `NotifyChannel` (`id`, `available`, `send`), mỗi kênh một `@Component`, tự được nhận: `EmailNotifyChannel` (bọc `MailService`/SMTP, người nhận `NOTIFY_EMAIL_TO`), `DiscordNotifyChannel` (webhook `NOTIFY_DISCORD_WEBHOOK_URL`). **Thêm kênh mới (Telegram, Zalo, Slack…) = viết một lớp implement `NotifyChannel`; thêm thông báo mới = thêm hằng ở `NotifyTopics` + gọi `publish`** — không sửa chỗ khác. Dành cho thông báo gửi quản trị viên; thông báo cho người dùng cuối vẫn đi `PushService.notifyUser` (FCM + hộp thư).
- Định tuyến: `app.notify.routes.<chủ-đề>` (env `NOTIFY_ROUTES_<CHỦ_ĐỀ>`, vd `NOTIFY_ROUTES_TRIAL_REQUEST=discord`), không đặt thì `NOTIFY_DEFAULT_CHANNELS` (mặc định `email,discord`); kênh chưa cấu hình bị bỏ qua. Không bao giờ ném lỗi / chặn nơi gọi: gửi ở luồng riêng (hàng đợi 100), mỗi kênh một khối bắt lỗi, lỗi chỉ ghi log loại ngoại lệ (không ghi thông điệp lỗi vì có thể kèm địa chỉ webhook).
- An toàn (nội dung có thể do người ngoài nhập qua form công khai): `NotifyMessage` làm sạch (tiêu đề một dòng — chặn chèn tiêu đề thư, bỏ ký tự điều khiển, cắt độ dài); Discord gửi `allowed_mentions.parse=[]` (không gọi được `@everyone`), chỉ nhận máy chủ `discord.com` / `discordapp.com` qua https, theo giới hạn embed của Discord, thử lại 1 lần khi 429; địa chỉ webhook là bí mật (chỉ biến môi trường). Thông báo yêu cầu dùng thử chứa họ tên, SĐT, email người đăng ký → kênh Discord nên là kênh riêng của đội.
- **Webhook Discord riêng theo chủ đề**: `app.notify.discord.webhooks.<chủ-đề>` (env `NOTIFY_DISCORD_WEBHOOK_<CHỦ_ĐỀ>`), không có thì dùng webhook mặc định `NOTIFY_DISCORD_WEBHOOK_URL`; kênh đưa ra `available(topic)` để định tuyến theo chủ đề. Định tuyến mặc định chủ đề `trial-expiring` = `discord` (`NOTIFY_ROUTES_TRIAL_EXPIRING`).
- Chủ đề: `TRIAL_REQUEST` — `TrialRequestService.submit` báo sau commit khi lưu được yêu cầu (bot / gửi trùng thì không báo); chữ thông báo `notify.*` ở `messages_vi/en.properties`. Biến môi trường: `docs/runbook.md`. Test (không cần Docker): `DiscordNotifyChannelTest` (máy chủ giả), `EmailNotifyChannelTest`, `NotifyServiceTest`, `NotifyWiringTest`, `TrialRequestNotifyTest`.
- **Thư / thông báo khi có yêu cầu dùng thử: do backend gửi hết (từ 29/10/2026), Supabase không còn gửi gì.** Đội BossKin nhận qua `NOTIFY_EMAIL_TO` (một hoặc nhiều email) + `NOTIFY_DISCORD_WEBHOOK_URL` trên Vibe Host API; khách nhận thư cảm ơn `TrialSignupService.thank` (khi đăng ký tự động đang tắt; bật thì khách nhận thư xác nhận kích hoạt, không gửi thêm; khoá `mail.trial.thanks.*`, số hỗ trợ `TRIAL_CONTACT_PHONE`; cần SMTP). Trigger + hàm + edge function cũ `notify-trial-request` đã gỡ (`landing/hrm/supabase/005_drop_trial_requests_notify.sql`; cột `notified_at` giữ lại, không dùng).
- **Cảnh báo vận hành (29/10/2026, nhánh `dev`)**: chủ đề `system-error` (lỗi 500 chưa xử lý), `job-failed` (việc nền ném lỗi, `SchedulingAlertConfig`) → webhook `NOTIFY_DISCORD_WEBHOOK_SYSTEM` (kênh "Lỗi hệ thống"); `ops-health` (DB / ổ đĩa), `timeclock-offline` (máy chấm công) → `NOTIFY_DISCORD_WEBHOOK_OPS` (kênh "Lỗi vận hành"). `AlertService` + `AlertThrottle` (chống spam), `OpsWatchdog` 60 giây (chỉ báo khi đổi trạng thái). Không gửi thông điệp lỗi / dữ liệu khách, chỉ mã request. Đặt `ALERT_ENV_LABEL=prod` trên Vibe Host. Test: `AlertThrottleTest`, `AlertServiceTest`, `OpsWatchdogTest`. Chưa làm: báo đăng nhập đáng ngờ (`login-suspicious`), bảng lưu lỗi `app_error_logs`, job dọn `audit_logs` / `login_events`, giám sát ngoài khi app chết.
- Chưa làm: báo thêm các sự kiện khác (công ty dùng thử sắp hết hạn, lỗi hệ thống, máy chấm công mất kết nối), màn hình cấu hình kênh trong /admin (hiện cấu hình bằng biến môi trường), thử gửi từ /admin.

## Dữ liệu mẫu cho công ty (V75, 08/11/2026 — nhánh `dev`, giai đoạn 1; thiết kế: `docs/thiet-ke/du-lieu-mau.md`)
- Khung ở core, nội dung ở module: `core/DemoDataProvider` (bean do module cài; hrm: `demo/HrmDemoDataProvider`), `service/demo/DemoDataService`, `core/db/ForeignKeyGraph`, `DemoDataController` (`/api/v1/demo-data`: GET trạng thái, POST thêm — chạy nền 202, GET `/clear-preview`, DELETE xoá; cần `COMPANY_SETTING_MANAGE`). Bảng `demo_data_marks` đánh dấu dòng do bộ sinh tạo: `OWNER` (nhân viên; xoá thì đồ thị khoá ngoại kéo theo mọi dòng con) và `CATALOG` (danh mục: chỉ xoá khi chưa ai dùng và chưa bị sửa, không thì giữ + báo `kept`); `demo_data_runs` chống bấm hai lần.
- Quy tắc khi thêm dữ liệu mẫu: gọi service nghiệp vụ (không ghi thẳng repository), ngày theo hôm nay của công ty, mã danh mục tiền tố `M_` (mã đã có thì dùng lại), nhân viên mẫu có tài khoản BỊ KHOÁ + mã `<MÃ>M001…` không lấy từ bộ đếm, mỗi phần một giao dịch, ghi dấu ngay sau khi tạo dòng gốc. Tham chiếu không có khoá ngoại (vd. `users.employee_id`) khai báo ở `DemoDataProvider.extraRoots`. Test `DemoDataTest`. Đã sinh: danh mục nền, nhân viên, phân ca (từ đầu tháng trước), công (duyệt bằng `AttendanceController.approveBulk`), số dư phép, đơn nghỉ, hợp đồng + phụ cấp, người phụ thuộc, công thức + phiếu lương nháp tháng trước. Phần mở rộng `HrmDemoExtrasProvider`: địa điểm, khung giờ, KPI, lương sản phẩm, mẫu đơn quy trình, máy chấm công (TẮT); công ty MỚI tự bật công tắc các tính năng đó. Tạo công ty có `CreateCompanyRequest.sampleData` (dùng thử luôn true); system admin `/admin/companies/{id}/demo-data`. `DemoSeedContext.markChildren` đánh dấu dòng con `DERIVED` của danh mục. Giao diện: thẻ "Dữ liệu mẫu" ở Cài đặt công ty (`widgets/demo_data_panel.dart` trong gói chung, quyền `COMPANY_SETTING_MANAGE`), ô tích "Tạo dữ liệu mẫu" + nút trên thẻ công ty ở /admin; trợ giúp `help/src/20-cai-dat.md`. Tài khoản của nhân viên mẫu được đánh dấu `OWNER` riêng (không có khoá ngoại tới nhân viên). Phần chưa làm: xem tài liệu thiết kế.

## Kiểm tra IP mạng khi chấm công (V92, 19/11/2026 — nhánh `dev`; tính năng độc lập `ATT_IP`, tách khỏi GPS)
- Mặc định chỉ **gắn cờ**; công tắc `companies.ip_check_enforced` (V94, "Chặn chấm công khi sai IP", `HrmCompany.ipCheckEnforced`) bật thì tự chấm vào / ra từ IP ngoài danh sách bị 403 `error.attendance.out_of_network` (`IpCheckService.enforce`; không có danh sách hoặc không đọc được IP = cho qua; áp cho cả chấm vào lẫn ra). Nhân viên bị chặn gửi "Yêu cầu chấm công" để quản lý duyệt. Tính năng `ATT_IP` (system admin, nhóm Chấm công, cần `ATT_SELF`) + công tắc công ty `companies.ip_check_enabled` → `HrmCompany.ipCheckActive`. Danh sách IP / dải CIDR (IPv4, IPv6, tối đa 50 mục, `core/IpRules`) ở `companies.allowed_ips` và `departments.allowed_ips`; nhân viên lấy theo phòng ban → phòng cha → công ty (`IpCheckService.allowedList`), giống GPS. Từ V93 có thêm danh sách riêng của từng nhân viên (`employees.allowed_ips`, form nhân viên, `EmployeeDTO.allowedIps`: null = giữ, rỗng = xoá): thứ tự nhân viên → phòng ban → phòng cha → công ty.
- Mỗi lượt TỰ chấm vào / ra (`AttendanceController.selfCheckIn|Out`) ghi `check_in_ip` / `check_out_ip` (`ClientIp.current()`) và `*_ip_result` = MATCH | MISMATCH (NULL = chưa khai báo danh sách). Hiện ở popup chi tiết lượt chấm của quản lý (`punch_detail_lines.dart`). Máy chấm công không có IP.
- Cài đặt: Cài đặt công ty → Vị trí & thiết bị (công tắc + ô IP + nút "Thêm IP hiện tại" = `GET /attendances/my-ip`, cần `COMPANY_SETTING_MANAGE` hoặc `DEPARTMENT_MANAGE`), hộp sửa phòng ban, Excel / gói AI (`attendance.ipCheckEnabled`, `attendance.allowedIps`, cột `department.allowedIps`). Trình duyệt không đọc được SSID / BSSID nên chỉ kiểm theo IP; sau proxy / cân bằng tải IP đúng chỉ khi `TRUST_FORWARDED_FOR` / `forward-headers-strategy` đúng. Test: `IpRulesTest`; chưa có integration test.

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

- **Màn Xuất / Nhập Excel chia nhóm + 3 loại chỉ xuất mới (16/11/2026):** chip loại dữ liệu xếp theo 7 nhóm (Nhân sự & hệ thống, Chấm công, Ca & lịch, Nghỉ phép, Tính tiền lương, Hợp đồng & tài liệu, KPI & quy trình) bằng bảng `_typeGroup` ở `excel_import_export_screen.dart` — loại mới phải thêm vào bảng này (test `excel_type_groups_test.dart` bắt thiếu). Ba loại chỉ xuất `leave_request` (LEAVE_VIEW, LEAVE_BASIC), `attendance_request` (ATTENDANCE_VIEW, ATT_REQUEST), `timeclock_punch` (TIMECLOCK_VIEW, TIMECLOCK): descriptor lấy dữ liệu qua ĐÚNG hàm của màn hình (`LeaveService.searchRequests`, `AttendanceRequestService.searchRequests`, `TimeclockService.listPunches`) nên phạm vi phòng ban / quyền giống màn hình, tối đa 10.000 dòng, không vào gói AI, nhập lại trả `error.excel.import_not_supported`. Nút Xuất ở Chấm công / Hợp đồng / Ngày lễ bọc `PermissionGuard` theo quyền xem. Đã gỡ hàm `exportExcel` không ai gọi ở `EmployeeRepository` / `AttendanceRepository`; các endpoint cũ `/employees/export`, `/attendances/export`, `/departments/export`, `/shifts/export-list` CÒN (đang là nguồn file của test vòng xuất → nhập cho định dạng nhập cũ; xoá phải gỡ cả phần nhập cũ + test, làm riêng).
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

## Test (backend)

- Chạy: `cd backend && mvn verify` — cần Docker (Testcontainers dựng MySQL 8 thật, chạy toàn bộ migration).
- Integration test kế thừa `support/IntegrationTest`; dữ liệu mẫu lấy từ `Fixture`:
  - `fixture.standardCompany()` — 3 phòng ban, 10 NV, ca HC/DEM/SANG/CHIEU, vai trò Nhân viên/Quản lý chấm công/Kế toán, phép PN/KL, bậc lương NGAY300.
  - `fixture.newCompany()` — công ty trống chỉ có admin.
  - Gọi API qua `api.get/post/put/...(token, url, body)`; mỗi test tự tạo công ty riêng, không cần dọn DB.
- Test gắn `@Tag("known-bug")` tái hiện lỗi đã biết (xem `docs/review-2026-10/danh-gia.html`), bị loại khỏi build mặc định.
  Chạy riêng: `mvn test -Pknown-bugs`. Sửa xong lỗi nào thì **bỏ tag** của test đó để nó thành test hồi quy.
- Sửa lỗi nghiệp vụ → viết/bật test tương ứng trong cùng commit.
- CI: workflow chỉ chạy khi push `main` + PR (nhánh làm việc không chạy riêng), commit mới huỷ lượt cũ; `test.yml` (Backend tests) đang tắt trên GitHub — bật lại ở tab Actions; `deploy.yml` (EB, chạy tay, đang tắt) chỉ deploy khi test xanh.

## Trang giới thiệu & video (10/2026)
- Chạy thử trên máy dev: `dev\start.cmd landing` → http://localhost:8099 (`dev/landing-server.ps1`, HttpListener có Range cho video).
- `landing/hrm/`: trang tĩnh `index.html` + `assets/` (ảnh webp, video). Cấu hình `landing/hrm/site-config.js` (`window.BOSSKIN`: appUrl, contactEmail,
  contactPhone, facebookUrl / tiktokUrl / youtubeUrl, nơi nhận form) dùng chung cho trang trợ giúp (`/help/` đọc `../site-config.js`).
- Video `landing/hrm/assets/bosskin-gioi-thieu.mp4` dựng lại bằng `landing/hrm/video/` (seed công ty hư cấu "Nội thất An Phát" trên DB thử,
  chụp màn hình bằng Playwright, giọng edge-tts `vi-VN-HoaiMyNeural`, dựng bằng `make_video.py`). Hướng dẫn: `landing/hrm/README.md`.
- Form dùng thử → `POST /api/v1/public/trial-requests` (công khai, `/api/v1/public/**` permitAll): ô bẫy bot `website`,
  trùng số điện thoại trong 10 phút bỏ qua, giới hạn `app.trial-request.max-per-ip-hour` (mặc định 5, bộ nhớ 1 instance),
  bắt buộc `consent`. System admin xử lý ở `/admin/trial-requests` (lọc, đổi trạng thái NEW/CONTACTED/TRIAL/REJECTED + ghi chú,
  `count-new`, xuất Excel); FE tab "Yêu cầu dùng thử" (`screens/admin/trial_requests_tab.dart`). Có yêu cầu mới → báo cho quản trị qua kênh thông báo (mục "Kênh thông báo cho quản trị" bên dưới: email + Discord).
- Yêu cầu dùng thử lưu ở **MySQL của BossKin** (bảng `trial_requests`, V12; từ 03/11/2026): form gửi vào API (`apiUrl`), backend ghi qua
  `service/trial/TrialRequestStore` — `JpaTrialRequestStore` mặc định; `SupabaseTrialRequestStore` chỉ khi đặt `TRIAL_REQUEST_STORE=supabase` + `SUPABASE_URL` + `SUPABASE_SECRET_KEY` (`TrialRequestStoreConfig`, test `TrialRequestStoreConfigTest`). Supabase `bosskin` (`apcppqwwnoyliwlhqtyx`) không còn dùng cho form.
- Host chính: Vibe Host `https://bosskin.io.vn` (`landing/hrm/Dockerfile`, trợ giúp ở `/help/`, ảnh mạng xã hội ở `/social/`; host duy nhất — Netlify đã gỡ 12/10/2026); app `https://app.bosskin.io.vn`, API `https://api.bosskin.io.vn` (`docs/he-thong/trien-khai.md`). Form dùng thử: gửi vào API BossKin (`apiUrl`; thiếu → form báo lỗi, không còn nhánh Supabase). Ô bẫy bot `website`. `appUrl` trống → ẩn nút Đăng nhập.
- Trang giới thiệu có 2 ngôn ngữ: `landing/hrm/index.html` (vi, nguồn) → `landing/hrm/en/index.html` **sinh** bởi `tools/landing/build_i18n.py` từ `landing/hrm/i18n/en.json` (CI `--check`);
  sửa chữ ở `index.html` thì thêm bản dịch vào `en.json` rồi chạy lại. Chi tiết: `landing/hrm/README.md`. JSON-LD (`Organization`, `SoftwareApplication`, `FAQPage` sinh từ mục Hỏi đáp) ở `<head>` cũng do script này đồng bộ / dịch. Các bài chuyên đề SEO (chỉ tiếng Việt: `cham-cong-bang-gps`, `cham-cong-ca-dem-ca-gay-ca-linh-hoat`, `chuyen-du-lieu-cham-cong-tu-excel`, `tinh-luong-bhxh-thue-tncn`, `quan-ly-nghi-phep-va-duyet-don`) dựng bởi `tools/landing/build_topics.py` từ `tools/landing/topics/*.html` (bản tiếng Anh viết tay ở `topics-en/`, slug + tiêu đề ở dict `EN` → `/en/<slug-en>/`, hreflang hai chiều, cả hai ngôn ngữ vào sitemap) (CI `--check`; thêm bài → thêm vào `TOPICS`, chạy `build_help.py` để vào sitemap); app `app.bosskin.io.vn` có `noindex`.
- SEO kỹ thuật (29/10/2026, báo cáo kiểm `bosskin.io.vn-audit/`): font dự phòng `Be Vietnam Pro Fallback` (size-adjust / ascent-override) trong `landing/hrm/index.html` + `help/tools/help.css` để chữ không nhảy khi font web nạp (CLS); `landing/hrm/nginx.conf` có HSTS ở mọi location, `/favicon.ico` (dùng logo), `/.well-known/security.txt` (hết hạn 29/10/2027 — gia hạn trước đó), CSP **chặn** (`Content-Security-Policy`, quét 62 trang 0 vi phạm; thêm nguồn ngoài mới → sửa `connect-src`/`img-src`… ở `nginx.conf`). Font Be Vietnam Pro **tự host** ở `landing/hrm/assets/fonts/` (`fonts.css` + woff2, giấy phép OFL; không còn gọi Google Fonts), video đầu trang `preload="none"`. Độ dài title 25–60 / description 70–160 cho mọi trang (kiểm bằng quét sitemap).
- **Trang Chính sách bảo vệ dữ liệu cá nhân + Điều khoản dịch vụ** (03/11/2026): `landing/hrm/chinh-sach-bao-ve-du-lieu/` + `landing/hrm/en/privacy-policy/`, `landing/hrm/dieu-khoan-dich-vu/` + `landing/hrm/en/terms-of-service/` (điều khoản: nguồn `tools/landing/policy/terms-{vi,en}.html`, `TERMS_VERSION`, ô đồng ý ở `landing/hrm/kich-hoat.html`), dựng bởi `tools/landing/build_policy.py` từ `tools/landing/policy/{vi,en}.html` (CI `--check`); link ở chân trang và ô đồng ý của biểu mẫu dùng thử. Còn chữ `[ĐIỀN…]` / `[KIỂM TRA…]` thì trang `noindex` + không vào sitemap, hết thì tự vào sitemap. `POLICY_VERSION` (build_policy.py) khớp `TRIAL_POLICY_VERSION` của API (V71); đổi nội dung chính sách → tăng cả hai. Bản nháp + căn cứ: `docs/phap-ly/` (chính sách, điều khoản dịch vụ, quy trình sự cố 72 giờ) — chỉ nằm ở `dev`, không đưa lên `main` khi chưa được chủ dự án cho phép.
- Đổi tính năng/giao diện chính → cập nhật nội dung trang (và chụp lại ảnh/video nếu màn hình đổi nhiều).
- Công ty dùng thử trên prod: `tools/demo/seed_test_company.py [API]` — "Công ty test", mã `TEST`, đuôi `@test.com`, 24 NV (gộp dữ liệu chụp ảnh
  seed_demo + seed_help_extra), tắt kiểm tra vị trí / gắn thiết bị. Hỏi email + mật khẩu + mã 2FA system admin và mật khẩu chung tài khoản dùng thử;
  chỉ thêm công ty mới, đã có mã TEST / đuôi test.com thì dừng. Đổi API mà script hỏng → sửa cùng seed_demo (quy tắc 2).
  Xoá hẳn công ty TEST để tạo lại: `tools/demo/clear_test_company.sql` (chủ dự án tự chạy, sao lưu trước; khoá ngoại bật, một transaction,
  chỉ dữ liệu company TEST; không xoá file tài liệu trong kho). Thêm bảng mới có company_id / employee_id / user_id → thêm vào script này.
- Tài liệu in đi sale `docs/in-an/` (poster A3, tờ giới thiệu A4 2 mặt, phiếu đăng ký A4, phiếu thu / biên lai thanh toán A4 + hoá đơn thanh toán gửi khách A4 (+ .docx, ô tích bấm được), kịch bản bán hàng `kich-ban-ban-hang.md` → PDF + docx): HTML + `build.py` (Playwright) → `pdf/*.pdf`
  (commit PDF), ảnh từ `landing/hrm/assets/`, font Be Vietnam Pro nhúng sẵn. Đổi liên hệ / tính năng chính → sửa cả ở đây (README trong thư mục).

## Thiết lập nhanh (22/10/2026)
- Màn `/quick-setup` (menu *Hệ thống*, quyền `EXCEL_IMPORT`, tính năng `DATA_EXCEL`): 5 bước công ty → phòng ban → chức vụ → bậc lương + ca → nhân viên, mỗi bước nhập bảng / file Excel / mở màn quản lý. Không thêm nghiệp vụ mới: bảng nhập gửi
  `{type, rows}` tới `POST /excel/rows/preview|import` (`UniversalExcelService.workbookFromRows` dựng file trong bộ nhớ) nên dùng đúng kiểm tra của nhập Excel; tiến độ `GET /setup/progress` (kèm `counts` đã có theo loại) tính từ dữ liệu thật (`SetupController`, không có bảng); cột + nhãn bảng nhập lấy ở `GET /setup/columns` (không lọc theo quyền xuất từng loại).
  Thêm module vào thiết lập nhanh = thêm `_TableDef` ở `quick_setup_screen.dart` (khoá cột lấy từ `GET /setup/columns`). Bảng nhập dùng chung `widgets/editable_rows_grid.dart`; thẻ tiến độ `widgets/setup_progress_card.dart` ở Tổng quan. Test: `QuickSetupTest`.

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

## Nền tảng kết nối máy chấm công đa giao thức (V62, 27/10/2026 — nhánh `dev`)
- Thiết kế + giới hạn: `docs/thiet-ke/may-cham-cong.md` mục "Nền tảng kết nối đa giao thức". Khung ở `service/connector/`: `TimeclockDriver` (POLLING | STREAMING) + `DriverRegistry` (mọi `@Component` driver tự vào) + `ConnectorRuntime` / `ConnectorScheduler` (gọi theo chu kỳ) + `StreamManager` (giữ kết nối, giữ chỗ trong CSDL) + `NetGuard` (chính sách mạng duy nhất). **Thêm giao thức = thêm một driver**, không sửa phần ghép công; mọi lượt quẹt vẫn qua `TimeclockPunchService.ingest`.
- Loại máy: `HTTP_PULL`, `ZK_TCP` (TCP 4370, chỉ đọc), `WEBSOCKET`, `MQTT` (Paho, QoS 1, phiên bền) + `ZK_ADMS`, `GENERIC` cũ. API: `driverConfig` + `secrets` (bí mật mã hoá `SecretBox`, không trả ra, không ghi nhật ký), `POST /timeclock/devices/test-connection`. Mọi kết nối server mở phải qua `NetGuard`; **cổng 4370 không bao giờ mở ra Internet**. Chưa loại nào kiểm chứng trên máy thật.
- Test: `ZkTcpDriverTest`/`ZkProtocolTest` (máy ZK giả Java, `tools/timeclock-mock/zk_tcp_mock.py`), `TimeclockZkConnectorTest`, `TimeclockWsConnectorTest` (`support/FakeWsServer`), `TimeclockMqttConnectorTest` (broker Moquette nhúng, `support/EmbeddedMqttBroker`). Thêm phụ thuộc: `org.eclipse.paho.client.mqttv3` (compile), `io.moquette:moquette-broker` (test).
- Giao diện (đã duyệt ảnh 27/10/2026): ba mẫu mới `ZKTECO_TCP`, `WEBSOCKET_JSON`, `MQTT_JSON` trong "Server gọi vào máy" (`GET /templates` trả danh sách trường; app dựng `driverConfig` + `secrets` rồi gửi — `_driverPayload` ở `timeclock_device_dialog.dart`), nút "Thử kết nối", thẻ máy hiện lần gọi cuối / lần đồng bộ thành công. Ảnh tư liệu: `docs/hinh-anh/2026-10-27-may-cham-cong-driver/`.
- Nhật ký đồng bộ (V63, 28/10/2026): `TimeclockSyncLogService` (`recordPoll` ở `ConnectorRuntime.sync`, `recordStream` ở `StreamManager` chỉ khi đổi trạng thái, `purgeOld` 03:20 hằng ngày), entity `TimeclockSyncLog`, API `GET /timeclock/devices/{id}/logs`. Ghi log không được làm hỏng đồng bộ. Màn xem: chưa làm (chờ duyệt ảnh).
