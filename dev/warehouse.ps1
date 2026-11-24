<#
  Chạy nhanh module Kho (warehouse) trên máy dev — DB riêng `bosskin_warehouse`, KHÔNG đụng DB `bosskin`.
    .\dev\warehouse.ps1            # = up: dựng jar nếu chưa có, bật backend nhân sự (8080, tạo bảng lõi) + backend Kho (8081), tạo công ty mẫu + dữ liệu mẫu, bật app web (http://localhost:3100)
    .\dev\warehouse.ps1 down       # dừng tất cả (dữ liệu giữ nguyên)
    .\dev\warehouse.ps1 status
  Tài khoản: admin@whdemo.local / WhDemo2026x. Cần MySQL ở localhost:3306 (tài khoản root hoặc đã có user bosskin/bosskin123), Java 17+, Maven, Flutter, Python 3.
  Biến tuỳ chọn: $env:MYSQL_ROOT_PASSWORD (để tự tạo DB + user; không đặt thì tự tạo bằng root không mật khẩu, lỗi thì báo lệnh SQL để chạy tay).
#>
param([ValidateSet('up','down','status')][string]$Action = 'up')
. "$PSScriptRoot\_common.ps1"
$WhDb = 'bosskin_warehouse'
$Ports = @{ hrm = 8080; wh = 8081; web = 3100 }
$py = if (Get-Command python -ErrorAction SilentlyContinue) { 'python' } elseif (Get-Command py -ErrorAction SilentlyContinue) { 'py' } else { $null }

function Ensure-Db {
  $sql = "CREATE DATABASE IF NOT EXISTS $WhDb CHARACTER SET utf8mb4; CREATE USER IF NOT EXISTS 'bosskin'@'%' IDENTIFIED BY 'bosskin123'; GRANT ALL ON $WhDb.* TO 'bosskin'@'%';"
  if (-not (Get-Command mysql -ErrorAction SilentlyContinue)) { Write-Warning "Không có lệnh mysql trong PATH. Chạy tay trong MySQL:`n$sql"; return }
  $pw = if ($env:MYSQL_ROOT_PASSWORD) { "-p$($env:MYSQL_ROOT_PASSWORD)" } else { '' }
  & mysql -uroot $pw -e $sql 2>&1 | Out-Null
  if ($LASTEXITCODE -ne 0) { Write-Warning "Không tạo được DB tự động. Chạy tay trong MySQL:`n$sql" }
}

function Start-Jar($name, $jar, $port, $extraEnv, $wait) {
  if (Get-ServicePid $name) { Write-Host "${name}: đang chạy rồi"; return }
  if (Get-PortOwner $port) { throw "Cổng $port đang bị tiến trình $(Get-PortOwner $port) chiếm. Chạy .\dev\warehouse.ps1 down hoặc dừng nó." }
  $backend = Join-Path $Root 'backend'
  $env:DB_URL = "jdbc:mysql://localhost:3306/${WhDb}?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true"
  $env:DB_USERNAME = 'bosskin'; $env:DB_PASSWORD = 'bosskin123'; $env:SPRING_JPA_HIBERNATE_DDL_AUTO = 'none'; $env:APP_DOCUMENTS_STORAGE = 'local'
  if (-not $env:JWT_SECRET) { $env:JWT_SECRET = 'dev-secret-for-warehouse-local-0123456789abcdefghijklmnop' }
  foreach ($k in $extraEnv.Keys) { Set-Item "Env:$k" $extraEnv[$k] }
  $log = Join-Path $LogDir "$name.log"; $err = Join-Path $LogDir "$name.err.log"
  $p = Start-Detached "java -jar $jar" $backend $log $err
  Set-Content (Get-PidFile $name) $p.Id
  Write-Host "${name}: đang khởi động (PID $($p.Id)), log: dev\logs\$name.log"
  if (-not (Wait-Port $port $wait $p.Id)) { Write-Warning "${name}: KHÔNG lên được"; Show-LogTail $name; throw "$name lỗi" }
}

function Up {
  if (-not $py) { throw 'Cần Python 3 (lệnh python hoặc py) để tạo công ty mẫu + dữ liệu mẫu' }
  Ensure-Db
  $backend = Join-Path $Root 'backend'
  $hrmJar = 'app\target\bosskin-1.0.0.jar'; $whJar = 'warehouse\target\bosskin-warehouse.jar'
  if (-not ((Test-Path (Join-Path $backend $hrmJar)) -and (Test-Path (Join-Path $backend $whJar)))) {
    $mvn = if (Get-Command mvn -ErrorAction SilentlyContinue) { 'mvn' } else { '.\mvnw.cmd' }
    Write-Host 'Đang dựng jar (mvn package)...'
    Push-Location $backend; & $mvn -q -DskipTests package; $rc = $LASTEXITCODE; Pop-Location
    if ($rc -ne 0) { throw 'Dựng jar lỗi' }
  }
  Start-Jar 'wh-hrm' $hrmJar $Ports.hrm @{ REQUIRE_SYSADMIN_2FA = 'false'; BOOTSTRAP_SYSADMIN_EMAIL = 'sys@bosskin.local'; BOOTSTRAP_SYSADMIN_PASSWORD = 'SysAudit2026x' } 240
  Start-Jar 'wh-api' $whJar $Ports.wh @{ PORT = '8081' } 180
  & $py (Join-Path $Root 'tools\warehouse\bootstrap_company.py'); if ($LASTEXITCODE -ne 0) { throw 'bootstrap_company lỗi' }
  & $py (Join-Path $Root 'tools\warehouse\seed.py'); if ($LASTEXITCODE -ne 0) { throw 'seed lỗi' }
  if (-not (Get-ServicePid 'wh-web')) {
    if (Get-PortOwner $Ports.web) { throw "Cổng $($Ports.web) đang bị chiếm" }
    $log = Join-Path $LogDir 'wh-web.log'; $err = Join-Path $LogDir 'wh-web.err.log'
    $fa = "run -d web-server --release --web-port=$($Ports.web) --web-hostname=localhost --dart-define=API_HOST=http://localhost:8081"
    $p = Start-Detached "flutter $fa" (Join-Path $Root 'apps\warehouse') $log $err
    Set-Content (Get-PidFile 'wh-web') $p.Id
    Write-Host 'wh-web: đang biên dịch bản release (lần đầu 3–6 phút), log: dev\logs\wh-web.log'
    if (-not (Wait-Port $Ports.web 600 $p.Id)) { Show-LogTail 'wh-web'; throw 'wh-web lỗi' }
  }
  Write-Host 'Kho SẴN SÀNG  http://localhost:3100   (admin@whdemo.local / WhDemo2026x)'
}

function Down {
  foreach ($n in 'wh-web', 'wh-api', 'wh-hrm') { $id = Get-ServicePid $n; if ($id) { Stop-Tree $id; Remove-Item (Get-PidFile $n) -Force -ErrorAction SilentlyContinue; Write-Host "${n}: đã dừng" } }
}

function Status {
  foreach ($e in @(@('wh-hrm', $Ports.hrm), @('wh-api', $Ports.wh), @('wh-web', $Ports.web))) { Write-Host ("{0,-7} cổng {1}: {2}" -f $e[0], $e[1], $(if (Test-Port $e[1]) { 'đang chạy' } else { 'tắt' })) }
}

switch ($Action) { 'up' { Up } 'down' { Down } 'status' { Status } }
