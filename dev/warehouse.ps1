<#
  Chạy nhanh module Kho (warehouse) trên máy dev — DB riêng `bosskin_warehouse`, KHÔNG đụng DB `bosskin`.
    .\dev\warehouse.ps1            # = up: dựng jar nếu chưa có, bật backend nhân sự (8080, tạo bảng lõi) + backend Kho (8081), tạo công ty mẫu + dữ liệu mẫu, bật app web (http://localhost:3100)
    .\dev\warehouse.ps1 dev        # như up nhưng web bản debug trong cửa sổ này; TỰ nạp lại khi sửa code (Dart → hot reload, backend Kho → dựng lại jar + chạy lại), Ctrl+C để thoát
    .\dev\warehouse.ps1 down       # dừng tất cả (dữ liệu giữ nguyên)
    .\dev\warehouse.ps1 status
  Tài khoản: admin@whdemo.local / WhDemo2026x. Cần MySQL ở localhost:3306 (tài khoản root hoặc đã có user bosskin/bosskin123), Java 17+, Maven, Flutter, Python 3.
  Tài khoản MySQL lấy từ backend\.env (DB_USERNAME / DB_PASSWORD / DB_URL, tên DB đổi thành bosskin_warehouse); thiếu thì bosskin / bosskin123.
  Tạo DB: thử tài khoản đó → root ($env:MYSQL_ROOT_PASSWORD hoặc không mật khẩu) → hỏi mật khẩu root; không được thì in lệnh SQL để chạy tay.
#>
param([ValidateSet('up','dev','down','status')][string]$Action = 'up')
. "$PSScriptRoot\_common.ps1"
$WhDb = 'bosskin_warehouse'
$Ports = @{ hrm = 8080; wh = 8081; web = 3100 }
$py = if (Get-Command python -ErrorAction SilentlyContinue) { 'python' } elseif (Get-Command py -ErrorAction SilentlyContinue) { 'py' } else { $null }

# Đọc backend\.env (KEY=VALUE, bỏ dòng chú thích) để dùng đúng tài khoản MySQL của máy này
function Read-DotEnv {
  $h = @{}
  $f = Join-Path $Root 'backend\.env'
  if (Test-Path $f) { foreach ($l in Get-Content $f -Encoding UTF8) { if ($l -match '^\s*([A-Za-z0-9_]+)\s*=\s*(.*)$') { $h[$Matches[1]] = $Matches[2].Trim() } } }
  return $h
}
$DotEnv = Read-DotEnv
$DbUser = if ($DotEnv.DB_USERNAME) { $DotEnv.DB_USERNAME } else { 'bosskin' }
$DbPass = if ($DotEnv.DB_PASSWORD) { $DotEnv.DB_PASSWORD } else { 'bosskin123' }
$DbUrl  = if ($DotEnv.DB_URL) { $DotEnv.DB_URL -replace '(jdbc:mysql://[^/]+/)[^?]+', "`${1}$WhDb" } else { "jdbc:mysql://localhost:3306/${WhDb}?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true" }

# Chạy mysql không để lỗi native làm script dừng; trả $true nếu thành công
function Invoke-MySql($user, $pass, $sql) {
  $old = $ErrorActionPreference; $ErrorActionPreference = 'Continue'
  try {
    $a = @("-u$user", '-e', $sql)
    if ($pass) { $a = @("-u$user", "-p$pass", '-e', $sql) }
    & mysql @a 2>$null | Out-Null
    return ($LASTEXITCODE -eq 0)
  } finally { $ErrorActionPreference = $old }
}

function Ensure-Db {
  $grant = "CREATE USER IF NOT EXISTS '$DbUser'@'%' IDENTIFIED BY '$DbPass'; GRANT ALL ON $WhDb.* TO '$DbUser'@'%';"
  $sql = "CREATE DATABASE IF NOT EXISTS $WhDb CHARACTER SET utf8mb4; $grant"
  if (-not (Get-Command mysql -ErrorAction SilentlyContinue)) { Write-Warning "Không có lệnh mysql trong PATH. Tạo DB tay trong MySQL (tài khoản root):`n$sql"; return }
  # 1) tài khoản của backend\.env (đủ quyền thì chỉ cần tạo DB), 2) root (mật khẩu từ MYSQL_ROOT_PASSWORD), 3) hỏi mật khẩu root
  if (Invoke-MySql $DbUser $DbPass "CREATE DATABASE IF NOT EXISTS $WhDb CHARACTER SET utf8mb4;") { Write-Host "DB ${WhDb}: sẵn sàng (tài khoản $DbUser)"; return }
  if ($env:MYSQL_ROOT_PASSWORD -and (Invoke-MySql 'root' $env:MYSQL_ROOT_PASSWORD $sql)) { Write-Host "DB ${WhDb}: đã tạo bằng root"; return }
  if (Invoke-MySql 'root' '' $sql) { Write-Host "DB ${WhDb}: đã tạo bằng root (không mật khẩu)"; return }
  $sec = Read-Host "Mật khẩu root MySQL để tạo DB $WhDb (Enter = bỏ qua)" -AsSecureString
  $plain = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec))
  if ($plain -and (Invoke-MySql 'root' $plain $sql)) { Write-Host "DB ${WhDb}: đã tạo bằng root"; return }
  Write-Warning "Chưa tạo được DB $WhDb. Chạy tay trong MySQL (tài khoản root) rồi chạy lại:`n$sql"
  throw "Thiếu DB $WhDb"
}

function Start-Jar($name, $jar, $port, $extraEnv, $wait) {
  if (Get-ServicePid $name) { Write-Host "${name}: đang chạy rồi"; return }
  if (Get-PortOwner $port) { throw "Cổng $port đang bị tiến trình $(Get-PortOwner $port) chiếm. Chạy .\dev\warehouse.ps1 down hoặc dừng nó." }
  $backend = Join-Path $Root 'backend'
  $env:DB_URL = $DbUrl
  $env:DB_USERNAME = $DbUser; $env:DB_PASSWORD = $DbPass; $env:SPRING_JPA_HIBERNATE_DDL_AUTO = 'none'; $env:APP_DOCUMENTS_STORAGE = 'local'
  if (-not $env:JWT_SECRET) { $env:JWT_SECRET = if ($DotEnv.JWT_SECRET) { $DotEnv.JWT_SECRET } else { 'dev-secret-for-warehouse-local-0123456789abcdefghijklmnop' } }
  foreach ($k in $extraEnv.Keys) { Set-Item "Env:$k" $extraEnv[$k] }
  $log = Join-Path $LogDir "$name.log"; $err = Join-Path $LogDir "$name.err.log"
  $p = Start-Detached "java -jar $jar" $backend $log $err
  Set-Content (Get-PidFile $name) $p.Id
  Write-Host "${name}: đang khởi động (PID $($p.Id)), log: dev\logs\$name.log"
  if (-not (Wait-Port $port $wait $p.Id)) { Write-Warning "${name}: KHÔNG lên được"; Show-LogTail $name; throw "$name lỗi" }
}

function Up([switch]$SkipWeb) {
  if (-not $py) { throw 'Cần Python 3 (lệnh python hoặc py) để tạo công ty mẫu + dữ liệu mẫu' }
  Ensure-Db
  $backend = Join-Path $Root 'backend'
  $hrmJar = 'app\target\bosskin-1.0.0.jar'; $whJar = 'warehouse\target\bosskin-warehouse.jar'
  # Dựng lại jar khi thiếu HOẶC cũ hơn mã nguồn (sau git pull) — nếu không backend chạy bản cũ, API mới / cột mới không có
  $srcDirs = @('core', 'hrm', 'warehouse', 'warehouse-contract') | ForEach-Object { Join-Path $backend "$_\src" }
  $srcStamp = Get-Stamp $srcDirs @('.java', '.sql', '.properties', '.yml', '.xml')
  $whJarPath = Join-Path $backend $whJar; $hrmJarPath = Join-Path $backend $hrmJar
  $stale = -not ((Test-Path $hrmJarPath) -and (Test-Path $whJarPath)) -or (Get-Item $whJarPath).LastWriteTime -lt $srcStamp -or (Get-Item $hrmJarPath).LastWriteTime -lt $srcStamp
  if ($stale) {
    foreach ($n in 'wh-api', 'wh-hrm') { $id = Get-ServicePid $n; if ($id) { Stop-Tree $id; Remove-Item (Get-PidFile $n) -Force -ErrorAction SilentlyContinue; Write-Host "${n}: đã dừng để dựng lại jar" } }
    $mvn = if (Get-Command mvn -ErrorAction SilentlyContinue) { 'mvn' } else { '.\mvnw.cmd' }
    Write-Host 'Mã nguồn mới hơn jar → đang dựng lại jar (mvn package)...'
    Remove-Item $hrmJarPath -Force -ErrorAction SilentlyContinue   # module app không có mã nguồn: jar cũ coi như còn mới nên phải xoá
    Push-Location $backend; & $mvn -q -DskipTests package -pl app,warehouse -am; $rc = $LASTEXITCODE; Pop-Location
    if ($rc -ne 0) { throw 'Dựng jar lỗi' }
  }
  Start-Jar 'wh-hrm' $hrmJar $Ports.hrm @{ REQUIRE_SYSADMIN_2FA = 'false'; BOOTSTRAP_SYSADMIN_EMAIL = 'sys@bosskin.local'; BOOTSTRAP_SYSADMIN_PASSWORD = 'SysAudit2026x' } 240
  Start-Jar 'wh-api' $whJar $Ports.wh @{ PORT = '8081' } 180
  & $py (Join-Path $Root 'tools\warehouse\bootstrap_company.py'); if ($LASTEXITCODE -ne 0) { throw 'bootstrap_company lỗi' }
  & $py (Join-Path $Root 'tools\warehouse\seed.py'); if ($LASTEXITCODE -ne 0) { throw 'seed lỗi' }
  if (-not $SkipWeb -and -not (Get-ServicePid 'wh-web')) {
    if (Get-PortOwner $Ports.web) { throw "Cổng $($Ports.web) đang bị chiếm" }
    $log = Join-Path $LogDir 'wh-web.log'; $err = Join-Path $LogDir 'wh-web.err.log'
    $fa = "run -d web-server --release --web-port=$($Ports.web) --web-hostname=localhost --dart-define=API_HOST=http://localhost:8081"
    $p = Start-Detached "flutter $fa" (Join-Path $Root 'apps\warehouse') $log $err
    Set-Content (Get-PidFile 'wh-web') $p.Id
    Write-Host 'wh-web: đang biên dịch bản release (lần đầu 3–6 phút), log: dev\logs\wh-web.log'
    if (-not (Wait-Port $Ports.web 600 $p.Id)) { Show-LogTail 'wh-web'; throw 'wh-web lỗi' }
    # Cổng mở ngay khi flutter khởi động, nhưng lúc đó máy chủ trả trang HTML cho MỌI đường dẫn (kể cả version.json) tới khi biên dịch xong
    # → mở trình duyệt sớm sẽ gặp "Unexpected token '<' ... is not valid JSON". Đợi tới khi version.json trả đúng JSON.
    $ready = $false; $deadline = (Get-Date).AddMinutes(15)
    while ((Get-Date) -lt $deadline -and (Get-Process -Id $p.Id -ErrorAction SilentlyContinue)) {
      try { $r = Invoke-WebRequest "http://localhost:$($Ports.web)/version.json" -UseBasicParsing -TimeoutSec 5; if ($r.Headers['Content-Type'] -notmatch 'html') { $ready = $true; break } } catch {}
      Start-Sleep -Seconds 5
    }
    if (-not $ready) { Show-LogTail 'wh-web'; throw 'wh-web chưa biên dịch xong' }
  }
  if (-not $SkipWeb) { Write-Host 'Kho SẴN SÀNG  http://localhost:3100   (admin@whdemo.local / WhDemo2026x)' }
}

# Chế độ phát triển: backend nền + web bản debug; TỰ nạp lại khi sửa code (không cần dừng / bật lại)
#   - Sửa .dart (apps\warehouse, packages\bosskin_core): tự gửi `r` (hot reload) cho flutter, trình duyệt cập nhật tại chỗ
#   - Sửa .java / .sql / .properties / .yml (backend\warehouse, warehouse-contract, core): tự dựng lại jar Kho (~30-90 giây) rồi chạy lại cổng 8081
#   Sửa backend\hrm hoặc cần restart web hẳn: dừng bằng q rồi chạy lại. Gõ R / q ngay trong cửa sổ này (chuyển cho flutter).
function Get-Stamp($dirs, $exts) {
  $m = [datetime]::MinValue
  foreach ($d in $dirs) {
    if (-not (Test-Path $d)) { continue }
    Get-ChildItem $d -Recurse -File -ErrorAction SilentlyContinue | Where-Object { $exts -contains $_.Extension -and $_.FullName -notmatch '\\(target|build|\.dart_tool)\\' } | ForEach-Object { if ($_.LastWriteTime -gt $m) { $m = $_.LastWriteTime } }
  }
  return $m
}

function Dev {
  # Lần chạy trước bị Ctrl+C có thể để lại bộ nhận sự kiện trong cửa sổ PowerShell này → huỷ trước khi đăng ký lại
  foreach ($sid in 'whOut', 'whErr') { Get-EventSubscriber -SourceIdentifier $sid -ErrorAction SilentlyContinue | Unregister-Event -Force -ErrorAction SilentlyContinue; Remove-Job -Name $sid -Force -ErrorAction SilentlyContinue }
  $id = Get-ServicePid 'wh-web'
  if ($id) { Stop-Tree $id; Remove-Item (Get-PidFile 'wh-web') -Force -ErrorAction SilentlyContinue; Write-Host 'wh-web: đã dừng bản release để chạy bản debug' }
  Up -SkipWeb
  if (Get-PortOwner $Ports.web) { throw "Cổng $($Ports.web) đang bị chiếm" }
  $feDirs = @((Join-Path $Root 'apps\warehouse\lib'), (Join-Path $Root 'packages\bosskin_core\lib'))
  $beDirs = @((Join-Path $Root 'backend\warehouse\src'), (Join-Path $Root 'backend\warehouse-contract\src'), (Join-Path $Root 'backend\core\src'))
  $psi = New-Object Diagnostics.ProcessStartInfo
  $psi.FileName = 'cmd.exe'
  $psi.Arguments = "/c flutter run -d web-server --web-port=$($Ports.web) --web-hostname=localhost --dart-define=API_HOST=http://localhost:8081"
  $psi.WorkingDirectory = Join-Path $Root 'apps\warehouse'
  $psi.UseShellExecute = $false; $psi.RedirectStandardInput = $true; $psi.RedirectStandardOutput = $true; $psi.RedirectStandardError = $true
  $fl = New-Object Diagnostics.Process; $fl.StartInfo = $psi
  $null = Register-ObjectEvent $fl OutputDataReceived -SourceIdentifier whOut -Action { if ($EventArgs.Data) { Write-Host $EventArgs.Data } }
  $null = Register-ObjectEvent $fl ErrorDataReceived -SourceIdentifier whErr -Action { if ($EventArgs.Data) { Write-Host $EventArgs.Data -ForegroundColor Yellow } }
  $null = $fl.Start(); $fl.BeginOutputReadLine(); $fl.BeginErrorReadLine()
  Write-Host 'Web debug: http://localhost:3100  (admin@whdemo.local / WhDemo2026x). Tự nạp lại khi sửa code; Ctrl+C để thoát (backend vẫn chạy nền, dừng bằng: .\dev\warehouse.ps1 down)'
  $feStamp = Get-Stamp $feDirs @('.dart'); $beStamp = Get-Stamp $beDirs @('.java', '.sql', '.properties', '.yml')
  try {
    while (-not $fl.HasExited) {
      Start-Sleep -Seconds 3
      $n = Get-Stamp $feDirs @('.dart')
      if ($n -gt $feStamp) { $feStamp = $n; Write-Host '[dev] Dart đổi → hot reload'; $fl.StandardInput.WriteLine('r') }
      $n = Get-Stamp $beDirs @('.java', '.sql', '.properties', '.yml')
      if ($n -gt $beStamp) {
        $beStamp = $n; Write-Host '[dev] Backend đổi → dựng lại jar Kho + chạy lại (8081)'
        $old = Get-ServicePid 'wh-api'; if ($old) { Stop-Tree $old; Remove-Item (Get-PidFile 'wh-api') -Force -ErrorAction SilentlyContinue }
        $mvn = if (Get-Command mvn -ErrorAction SilentlyContinue) { 'mvn' } else { '.\mvnw.cmd' }
        Push-Location (Join-Path $Root 'backend'); & $mvn -q -DskipTests package -pl warehouse -am; $rc = $LASTEXITCODE; Pop-Location
        if ($rc -ne 0) { Write-Warning '[dev] Dựng jar lỗi — sửa code rồi lưu lại, sẽ thử lại'; continue }
        try { Start-Jar 'wh-api' 'warehouse\target\bosskin-warehouse.jar' $Ports.wh @{ PORT = '8081' } 180 } catch { Write-Warning "[dev] $_" }
        $beStamp = Get-Stamp $beDirs @('.java', '.sql', '.properties', '.yml')
      }
    }
  } finally {
    if (-not $fl.HasExited) { Stop-Tree $fl.Id }
    Unregister-Event whOut -ErrorAction SilentlyContinue; Unregister-Event whErr -ErrorAction SilentlyContinue
  }
}

function Down {
  foreach ($n in 'wh-web', 'wh-api', 'wh-hrm') { $id = Get-ServicePid $n; if ($id) { Stop-Tree $id; Remove-Item (Get-PidFile $n) -Force -ErrorAction SilentlyContinue; Write-Host "${n}: đã dừng" } }
}

function Status {
  foreach ($e in @(@('wh-hrm', $Ports.hrm), @('wh-api', $Ports.wh), @('wh-web', $Ports.web))) { Write-Host ("{0,-7} cổng {1}: {2}" -f $e[0], $e[1], $(if (Test-Port $e[1]) { 'đang chạy' } else { 'tắt' })) }
}

switch ($Action) { 'up' { Up } 'dev' { Dev } 'down' { Down } 'status' { Status } }
