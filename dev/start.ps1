<#
  Khởi động môi trường dev (chạy nền, ghi log vào dev\logs).
    .\dev\start.ps1               # backend, frontend và trang giới thiệu
    .\dev\start.ps1 backend       # chỉ backend  (http://localhost:8080)
    .\dev\start.ps1 frontend      # chỉ frontend (http://localhost:3000)
    .\dev\start.ps1 landing       # chỉ trang giới thiệu (http://localhost:8099, landing\)
  Backend: đóng gói (mvn package -DskipTests) rồi chạy jar app\target\bosskin-1.0.0.jar từ backend\ (đọc backend\.env). Cần MySQL ở localhost:3306.
  Frontend: flutter run -d web-server --release (bản release: tải vài tệp nên mở nhanh; không hot reload, sửa Dart thì dừng + bật lại; dựng lần đầu 3–6 phút), API_HOST=http://localhost:8080.
#>
param([ValidateSet('all','backend','frontend','landing')][string]$Target = 'all',
      [switch]$ResetDb)   # -ResetDb: xoá sạch DB dev và migrate lại (dùng qua dev\reset-db.cmd)
. "$PSScriptRoot\_common.ps1"

function Start-Backend {
  if (Get-ServicePid 'backend') { Write-Host 'backend: đang chạy rồi'; return }
  $owner = Get-PortOwner 8080
  if ($owner) { throw "Cổng 8080 đang bị tiến trình $owner chiếm (không do script này chạy). Dừng nó hoặc chạy .\dev\stop.ps1 -Force" }
  if (-not (Test-Port $MySqlPort)) { Write-Warning "MySQL chưa nghe ở cổng $MySqlPort — backend sẽ lỗi kết nối DB." }
  if ($ResetDb) {
    Write-Warning 'backend: chạy với -ResetDb → XOÁ toàn bộ dữ liệu DB dev rồi tạo lại'
    $env:BOSSKIN_DEV_RESET_DB = 'true'; $env:SPRING_FLYWAY_CLEAN_DISABLED = 'false'
  }
  $mvn = if (Get-Command mvn -ErrorAction SilentlyContinue) { 'mvn' } else { '.\mvnw.cmd' }
  $log = Join-Path $LogDir 'backend.log'; $err = Join-Path $LogDir 'backend.err.log'
  # Backend là Maven nhiều module (core, hrm, warehouse, app): spring-boot:run ở thư mục gốc không có main class → đóng gói rồi chạy jar lắp ráp của module app
  # Xoá jar lắp ráp cũ trước khi đóng gói: module app không có mã nguồn nên Maven coi jar cũ là "còn mới" và KHÔNG dựng lại (md5 jar giữ nguyên dù core / hrm đã đổi) → backend chạy bản cũ, API mới trả 404 (16/11/2026)
  $p = Start-Detached "del /q app\target\bosskin-1.0.0.jar 2>nul & $mvn -q -DskipTests package && java -jar app\target\bosskin-1.0.0.jar" $Services.backend.Dir $log $err
  Remove-Item Env:BOSSKIN_DEV_RESET_DB, Env:SPRING_FLYWAY_CLEAN_DISABLED -ErrorAction SilentlyContinue
  Set-Content (Get-PidFile 'backend') $p.Id
  Write-Host "backend: đang khởi động (PID $($p.Id)), log: dev\logs\backend.log"
  if (Wait-Port 8080 240 $p.Id) { Write-Host 'backend: SẴN SÀNG  http://localhost:8080' }
  else { Write-Warning 'backend: KHÔNG khởi động được (thoát sớm hoặc quá 4 phút)'; Show-LogTail 'backend' }
}

function Start-Frontend {
  if (Get-ServicePid 'frontend') { Write-Host 'frontend: đang chạy rồi'; return }
  $owner = Get-PortOwner 3000
  if ($owner) { throw "Cổng 3000 đang bị tiến trình $owner chiếm. Dừng nó hoặc chạy .\dev\stop.ps1 -Force" }
  $log = Join-Path $LogDir 'frontend.log'; $err = Join-Path $LogDir 'frontend.err.log'
  $flutterArgs = 'run -d web-server --release --web-port=3000 --web-hostname=localhost --dart-define=API_HOST=http://localhost:8080'
  if (Get-Command flutter -ErrorAction SilentlyContinue) {
    $mode = 'windows'
    $p = Start-Detached "flutter $flutterArgs" $Services.frontend.Dir $log $err
  } elseif (Get-Command wsl.exe -ErrorAction SilentlyContinue) {
    # Flutter cài trong WSL2: chạy qua wsl, cổng 3000 tự chuyển về localhost của Windows
    $mode = 'wsl'
    $wslDir = (& wsl.exe wslpath -a ($Services.frontend.Dir -replace '\\','/')).Trim()
    $p = Start-Detached "wsl.exe -e bash -lc `"cd '$wslDir' && flutter $flutterArgs`"" $Services.frontend.Dir $log $err
  } else { throw 'Không tìm thấy flutter (Windows PATH hay WSL)' }
  Set-Content (Get-PidFile 'frontend') $p.Id
  Set-Content (Join-Path $RunDir 'frontend.mode') $mode
  Write-Host "frontend: đang biên dịch bản release (PID $($p.Id), lần đầu 3–6 phút), log: dev\logs\frontend.log"
  if (Wait-Port 3000 600 $p.Id) { Write-Host 'frontend: SẴN SÀNG  http://localhost:3000' }
  else { Write-Warning 'frontend: KHÔNG khởi động được (thoát sớm hoặc quá 10 phút)'; Show-LogTail 'frontend' }
}

function Start-Landing {
  if (Get-ServicePid 'landing') { Write-Host 'landing: đang chạy rồi'; return }
  if (Get-PortOwner 8099) { throw 'Cổng 8099 đang bị chiếm. Dừng nó hoặc chạy .\dev\stop.ps1 landing -Force' }
  $log = Join-Path $LogDir 'landing.log'; $err = Join-Path $LogDir 'landing.err.log'
  $srv = Join-Path $DevDir 'landing-server.ps1'
  $p = Start-Detached "powershell -NoProfile -ExecutionPolicy Bypass -File `"$srv`" -Port 8099" $Services.landing.Dir $log $err
  Set-Content (Get-PidFile 'landing') $p.Id
  if (Wait-Port 8099 30 $p.Id) { Write-Host 'landing: SẴN SÀNG  http://localhost:8099' }
  else { Write-Warning 'landing: KHÔNG khởi động được'; Show-LogTail 'landing' }
}

if ($Target -in 'all','backend')  { Start-Backend }
if ($Target -in 'all','frontend') { Start-Frontend }
if ($Target -in 'all','landing')  { Start-Landing }
