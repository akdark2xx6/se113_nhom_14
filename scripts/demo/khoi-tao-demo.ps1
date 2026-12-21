<#
.SYNOPSIS
    Dung va chay demo tren may Windows bang mot lenh: PostgreSQL, Flyway, du lieu demo, backend, frontend,
    va (neu co khoa payOS) duong ham + dang ky webhook payOS.

.DESCRIPTION
    Nguoi chay chi nhap khoa Supabase va payOS o lan dau. Moi thu khac script tu lo:
      - Tu tim JDK 21, kiem tra Git, Node 22, Docker.
      - Tu sinh 3 mat khau PostgreSQL va mat khau 5 tai khoan demo.
      - Luu mat khau va khoa vao %LOCALAPPDATA%\se214-demo\bi-mat.xml, ma hoa bang DPAPI:
        chi tai khoan Windows nay tren may nay doc duoc. Khong luu gi trong repo.
      - Lan chay sau chi khoi dong lai, khong hoi gi nua.

    Theo dung cac buoc trong README (1-8). Chi dung cho may ca nhan.

.PARAMETER NhapLaiKhoa
    Hoi lai khoa Supabase va payOS (vi du khi doi du an Supabase).

.PARAMETER KhongPayos
    Chay cong thanh toan mo phong du da luu khoa payOS.

.PARAMETER JavaHome
    Thu muc goc JDK 21 (chua bin\javac.exe) neu script khong tu tim thay.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\demo\khoi-tao-demo.ps1
#>
[CmdletBinding()]
param(
    [switch]$NhapLaiKhoa,
    [switch]$KhongPayos,
    [string]$JavaHome
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
[Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12

$Repo = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$Container = 'se214-pg'
$Volume = 'se214-data'
$Database = 'se214_demo'
$CongDb = 55432
$ThuMucCauHinh = Join-Path $env:LOCALAPPDATA 'se214-demo'
$TepBiMat = Join-Path $ThuMucCauHinh 'bi-mat.xml'
$TepLogDuongHam = Join-Path $ThuMucCauHinh 'cloudflared.log'

function Write-Buoc([string]$Text) { Write-Host ''; Write-Host "==> $Text" -ForegroundColor Cyan }
function Stop-Loi([string]$Text) { Write-Host ''; Write-Host "LOI: $Text" -ForegroundColor Red; exit 1 }

function New-MatKhauNgauNhien([int]$SoByte = 18) {
    $b = New-Object byte[] $SoByte
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
    return ([BitConverter]::ToString($b) -replace '-', '').ToLowerInvariant()
}
function ConvertTo-Ro([securestring]$S) { return [Net.NetworkCredential]::new('', $S).Password }
function ConvertTo-An([string]$S) { return (ConvertTo-SecureString $S -AsPlainText -Force) }

function Read-BiMat([string]$Prompt, [switch]$ChoPhepTrong) {
    while ($true) {
        $v = ConvertTo-Ro (Read-Host $Prompt -AsSecureString)
        $v = $v.Trim()
        if ($v -or $ChoPhepTrong) { return $v }
        Write-Host '  Khong duoc de trong.' -ForegroundColor Yellow
    }
}

function Test-Lenh([string]$Ten) { return [bool](Get-Command $Ten -ErrorAction SilentlyContinue) }

function Invoke-Docker([string[]]$Arguments, [switch]$KhongDung) {
    $ErrorActionPreference = 'Continue'
    $ket = & docker @Arguments 2>&1
    $ma = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    if ($ma -ne 0 -and -not $KhongDung) { Stop-Loi "docker $($Arguments -join ' ') that bai:`n$($ket | Out-String)" }
    return $ket
}

function Invoke-PsqlStdin([string]$User, [string]$Sql) {
    # Dua SQL qua stdin de mat khau khong nam tren dong lenh.
    $ErrorActionPreference = 'Continue'
    $ket = $Sql | & docker exec -i $Container psql -X -q -v ON_ERROR_STOP=1 -U $User -d $Database 2>&1
    $ma = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    if ($ma -ne 0) { Stop-Loi "psql ($User) that bai:`n$($ket | Out-String)" }
    return $ket
}

function Wait-Url([string]$Url, [int]$GiayToiDa, [string]$Ten) {
    $batDau = Get-Date
    Write-Host "  Cho $Ten tai $Url " -NoNewline
    while (((Get-Date) - $batDau).TotalSeconds -lt $GiayToiDa) {
        try {
            Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 5 | Out-Null
            Write-Host ' san sang.' -ForegroundColor Green
            return
        } catch { Write-Host '.' -NoNewline; Start-Sleep 5 }
    }
    Write-Host ''
    Stop-Loi "$Ten khong len sau $GiayToiDa giay. Xem loi trong cua so $Ten."
}

# ---------------------------------------------------------------- 1. Cong cu
Write-Buoc '1. Kiem tra cong cu'
if (-not (Test-Lenh git)) { Stop-Loi 'Chua co Git. Cai: winget install Git.Git, roi mo lai PowerShell.' }
if (-not (Test-Lenh node) -or -not (Test-Lenh npm.cmd)) { Stop-Loi 'Chua co Node.js. Cai: winget install OpenJS.NodeJS.LTS, roi mo lai PowerShell.' }
$nodeVer = [version]((& node -v).TrimStart('v'))
if ($nodeVer -lt [version]'22.22.0') { Stop-Loi "Node $nodeVer qua cu, can tu 22.22.0. Cai: winget install OpenJS.NodeJS.LTS" }
Write-Host "  Node $nodeVer"
if (-not (Test-Lenh docker)) { Stop-Loi 'Chua co Docker. Cai Docker Desktop: winget install Docker.DockerDesktop' }
Invoke-Docker @('info') -KhongDung | Out-Null
if ($LASTEXITCODE -ne 0) { Stop-Loi 'Docker Desktop chua chay. Mo Docker Desktop, doi bieu tuong chuyen xanh roi chay lai.' }
Write-Host '  Docker dang chay'

Write-Host '  Tim JDK 21...'
function Test-Jdk21([string]$Dir) {
    if ([string]::IsNullOrWhiteSpace($Dir) -or ($Dir -match '\\(jbr|jre)(\\|$)')) { return $false }
    if (-not (Test-Path -LiteralPath (Join-Path $Dir 'bin\javac.exe'))) { return $false }
    $rel = Join-Path $Dir 'release'
    if (Test-Path -LiteralPath $rel) { return [bool](Select-String -LiteralPath $rel -Pattern 'JAVA_VERSION="21' -Quiet) }
    $ErrorActionPreference = 'Continue'
    $v = & (Join-Path $Dir 'bin\javac.exe') -version 2>&1 | Out-String
    return ($v -match 'javac 21')
}
$daXet = New-Object 'System.Collections.Generic.HashSet[string]' ([StringComparer]::OrdinalIgnoreCase)
function Find-Jdk21 {
    # 1) Nguon nhanh: -JavaHome, JAVA_HOME, PATH, registry
    $nhanh = New-Object System.Collections.Generic.List[string]
    if ($JavaHome) { $nhanh.Add($JavaHome.Trim().Trim('"').TrimEnd('\')) }
    if ($env:JAVA_HOME) { $nhanh.Add($env:JAVA_HOME.TrimEnd('\')) }
    foreach ($lenh in 'javac', 'java') {
        foreach ($c in @(Get-Command $lenh -All -CommandType Application -ErrorAction SilentlyContinue)) {
            $nhanh.Add((Split-Path -Parent (Split-Path -Parent $c.Source)))
        }
    }
    foreach ($khoa in 'HKLM:\SOFTWARE\JavaSoft\JDK', 'HKLM:\SOFTWARE\Eclipse Adoptium', 'HKLM:\SOFTWARE\Eclipse Foundation',
        'HKLM:\SOFTWARE\Microsoft\JDK', 'HKLM:\SOFTWARE\Azul Systems\Zulu', 'HKLM:\SOFTWARE\Amazon Corretto') {
        foreach ($k in @(Get-ChildItem $khoa -Recurse -ErrorAction SilentlyContinue)) {
            foreach ($ten in 'JavaHome', 'Path', 'InstallationPath') {
                $g = $k.GetValue($ten); if ($g) { $nhanh.Add(([string]$g).TrimEnd('\')) }
            }
        }
    }
    foreach ($d in $nhanh) { if ($daXet.Add($d) -and (Test-Jdk21 $d)) { return $d } }

    # 2) Quet thu muc, chi vao cac thu muc co ten giong nha phat hanh JDK, toi da 3 cap
    $tenJdk = 'java|jdk|adoptium|eclipse|temurin|zulu|azul|corretto|amazon|microsoft|openjdk|bellsoft|liberica|semeru|graalvm|oracle|jbr21|\.jdks'
    $goc = @("$env:ProgramFiles", "${env:ProgramFiles(x86)}", "$env:LOCALAPPDATA\Programs", "$HOME\.jdks", "$HOME\scoop\apps", 'C:\Java', 'C:\jdk') |
        Where-Object { $_ -and (Test-Path -LiteralPath $_) }
    foreach ($g in $goc) {
        $cap1 = @(Get-ChildItem -LiteralPath $g -Directory -ErrorAction SilentlyContinue)
        if ($g -notmatch '\\\.jdks$|\\Java$|\\jdk$') { $cap1 = @($cap1 | Where-Object { $_.Name -match $tenJdk }) }
        foreach ($a in $cap1) {
            if ($daXet.Add($a.FullName) -and (Test-Jdk21 $a.FullName)) { return $a.FullName }
            foreach ($b in @(Get-ChildItem -LiteralPath $a.FullName -Directory -ErrorAction SilentlyContinue)) {
                if ($daXet.Add($b.FullName) -and (Test-Jdk21 $b.FullName)) { return $b.FullName }
                foreach ($c in @(Get-ChildItem -LiteralPath $b.FullName -Directory -ErrorAction SilentlyContinue)) {
                    if ($daXet.Add($c.FullName) -and (Test-Jdk21 $c.FullName)) { return $c.FullName }
                }
            }
        }
    }
    return $null
}
$jdkDir = Find-Jdk21
if (-not $jdkDir) {
    Stop-Loi ("Khong tim thay JDK 21 (can thu muc co bin\javac.exe ban 21).`n" +
        "  Cai: winget install EclipseAdoptium.Temurin.21.JDK  roi mo PowerShell moi va chay lai.`n" +
        "  Hoac neu da co JDK 21 o cho khac: them  -JavaHome 'C:\duong\dan\jdk-21'  vao cuoi lenh.")
}
$env:JAVA_HOME = $jdkDir
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
Write-Host "  JAVA_HOME = $env:JAVA_HOME"

# ---------------------------------------------------------------- 2. Mat khau va khoa
Write-Buoc '2. Mat khau va khoa'
New-Item -ItemType Directory -Force -Path $ThuMucCauHinh | Out-Null
$bm = @{}
if (Test-Path $TepBiMat) { $bm = Import-Clixml $TepBiMat }

foreach ($ten in 'PG_POSTGRES', 'PG_MIGRATOR', 'PG_RUNTIME') {
    if (-not $bm.ContainsKey($ten)) { $bm[$ten] = ConvertTo-An (New-MatKhauNgauNhien) }
}
if (-not $bm.ContainsKey('DEMO_PASSWORD')) { $bm['DEMO_PASSWORD'] = ConvertTo-An ('demo-' + (New-MatKhauNgauNhien 4)) }

if ($NhapLaiKhoa -or -not $bm.ContainsKey('SUPABASE_URL')) {
    Write-Host '  Lay o Supabase: Project Settings -> API (khoa dang eyJ..., neu khong thay thi mo Legacy API keys).'
    while ($true) {
        $u = (Read-Host '  Supabase Project URL (https://<ma>.supabase.co)').Trim().TrimEnd('/')
        if ($u -match '^https://[^\s/]+$') { break }
        Write-Host '  URL phai co dang https://<ma>.supabase.co' -ForegroundColor Yellow
    }
    $bm['SUPABASE_URL'] = ConvertTo-An $u
    $bm['SUPABASE_ANON_KEY'] = ConvertTo-An (Read-BiMat '  Supabase anon key')
    $bm['SUPABASE_SERVICE_ROLE_KEY'] = ConvertTo-An (Read-BiMat '  Supabase service_role key')

    Write-Host '  payOS (my.payos.vn -> kenh thanh toan). Bo trong ca ba = dung cong mo phong, khong mat tien that.'
    $p1 = Read-BiMat '  payOS Client ID (Enter de bo qua)' -ChoPhepTrong
    if ($p1) {
        $bm['PAYOS_CLIENT_ID'] = ConvertTo-An $p1
        $bm['PAYOS_API_KEY'] = ConvertTo-An (Read-BiMat '  payOS API Key')
        $bm['PAYOS_CHECKSUM_KEY'] = ConvertTo-An (Read-BiMat '  payOS Checksum Key')
    } else {
        foreach ($k in 'PAYOS_CLIENT_ID', 'PAYOS_API_KEY', 'PAYOS_CHECKSUM_KEY') { $bm.Remove($k) }
    }
}
$bm | Export-Clixml -Path $TepBiMat
Write-Host "  Da luu (ma hoa DPAPI) tai $TepBiMat"

$supabaseUrl = ConvertTo-Ro $bm['SUPABASE_URL']
$dungPayos = (-not $KhongPayos) -and $bm.ContainsKey('PAYOS_CLIENT_ID')

# Kiem tra khoa Supabase truoc khi dung gi them.
try {
    Invoke-RestMethod -Uri "$supabaseUrl/storage/v1/bucket" -TimeoutSec 15 -Headers @{
        apikey = (ConvertTo-Ro $bm['SUPABASE_SERVICE_ROLE_KEY'])
        Authorization = 'Bearer ' + (ConvertTo-Ro $bm['SUPABASE_SERVICE_ROLE_KEY'])
    } | Out-Null
    Write-Host '  Khoa service_role hop le.' -ForegroundColor Green
} catch {
    Stop-Loi "Supabase tu choi khoa service_role ($($_.Exception.Message)). Chay lai voi -NhapLaiKhoa."
}

# ---------------------------------------------------------------- 3. PostgreSQL
Write-Buoc '3. PostgreSQL 17'
$coSan = Invoke-Docker @('ps', '-a', '--filter', "name=^$Container$", '--format', '{{.Names}}')
$moiTao = $false
if (-not ($coSan -match $Container)) {
    $coImage = Invoke-Docker @('images', '-q', 'postgres:17')
    if (-not $coImage) {
        Write-Host '  Tai image postgres:17 lan dau (khoang 150 MB)...'
        & docker pull postgres:17
        if ($LASTEXITCODE -ne 0) { Stop-Loi 'Khong tai duoc image postgres:17. Kiem tra mang va Docker Desktop.' }
    }
    $env:POSTGRES_PASSWORD = ConvertTo-Ro $bm['PG_POSTGRES']
    Invoke-Docker @('run', '-d', '--name', $Container, '-p', "127.0.0.1:${CongDb}:5432", '-v', "${Volume}:/var/lib/postgresql/data",
        '-e', "POSTGRES_DB=$Database", '-e', 'POSTGRES_PASSWORD', 'postgres:17') | Out-Null
    Remove-Item Env:POSTGRES_PASSWORD
    $moiTao = $true
    Write-Host "  Da tao container $Container (cong $CongDb, volume $Volume)."
} else {
    Invoke-Docker @('start', $Container) | Out-Null
    Write-Host "  Da khoi dong container $Container co san (tao tu truoc)."
    Write-Host '  Dang cho PostgreSQL san sang (toi da 2 phut)...'
}
$i = 0
do {
    Start-Sleep 2; $i++
    $ok = Invoke-Docker @('exec', $Container, 'pg_isready', '-h', '127.0.0.1', '-U', 'postgres', '-d', $Database) -KhongDung
} until (($ok -match 'accepting') -or $i -ge 60)
if (-not ($ok -match 'accepting')) {
    $nhatKy = Invoke-Docker @('logs', '--tail', '20', $Container) -KhongDung | Out-String
    Stop-Loi "PostgreSQL khong san sang sau 2 phut. 20 dong log cuoi cua ${Container}:`n$nhatKy"
}
Write-Host '  PostgreSQL san sang.'

$daCoRole = Invoke-PsqlStdin 'postgres' "SELECT count(*) FROM pg_roles WHERE rolname IN ('se214_migrator','se214_runtime');"
if ($moiTao -or -not ($daCoRole -match '\b2\b')) {
    Invoke-Docker @('cp', "$Repo/backend/scripts/database/bootstrap-roles.sql", "${Container}:/tmp/bootstrap-roles.sql") | Out-Null
    Invoke-Docker @('exec', $Container, 'psql', '-X', '-q', '-U', 'postgres', '-d', $Database, '-f', '/tmp/bootstrap-roles.sql') | Out-Null
    Write-Host '  Da tao role se214_migrator, se214_runtime.'
}
# Luon dat mat khau role theo ban da luu, ke ca khi container cu da duoc dung tay voi mat khau khac.
$mig = ConvertTo-Ro $bm['PG_MIGRATOR']; $run = ConvertTo-Ro $bm['PG_RUNTIME']
Invoke-PsqlStdin 'postgres' "ALTER ROLE se214_migrator LOGIN PASSWORD '$mig'; ALTER ROLE se214_runtime LOGIN PASSWORD '$run';" | Out-Null
Write-Host '  Da dong bo mat khau role se214_migrator, se214_runtime.'

# ---------------------------------------------------------------- 4. Flyway + cap quyen
Write-Buoc '4. Flyway migrate va cap quyen runtime'
$env:FLYWAY_DB_URL = "jdbc:postgresql://127.0.0.1:$CongDb/$Database"
$env:FLYWAY_DB_USERNAME = 'se214_migrator'
$env:FLYWAY_DB_PASSWORD = ConvertTo-Ro $bm['PG_MIGRATOR']
Push-Location (Join-Path $Repo 'backend')
try {
    Write-Host '  Lan dau Maven tai thu vien, co the mat 5-10 phut...'
    & .\mvnw.cmd -B -ntp flyway:migrate flyway:validate
    if ($LASTEXITCODE -ne 0) { Stop-Loi 'Flyway that bai, xem log ngay tren.' }
} finally { Pop-Location; Remove-Item Env:FLYWAY_DB_PASSWORD -ErrorAction SilentlyContinue }
Invoke-Docker @('cp', "$Repo/backend/scripts/database/cap-quyen-runtime.sql", "${Container}:/tmp/cap-quyen-runtime.sql") | Out-Null
Invoke-Docker @('exec', $Container, 'psql', '-X', '-q', '-v', 'ON_ERROR_STOP=1', '-U', 'se214_migrator', '-d', $Database, '-f', '/tmp/cap-quyen-runtime.sql') | Out-Null
Write-Host '  Schema da cap nhat, quyen runtime da cap.'

# ---------------------------------------------------------------- 5. Bien moi truong backend
$env:DB_URL = "jdbc:postgresql://127.0.0.1:$CongDb/$Database"
$env:DB_USERNAME = 'se214_runtime'
$env:DB_PASSWORD = ConvertTo-Ro $bm['PG_RUNTIME']
$env:APP_REPOSITORY_TYPE = 'postgres'
$env:FLYWAY_ENABLED = 'false'
$env:PORT = '8080'
$env:FRONTEND_ORIGIN = 'http://localhost:5173'
$env:COOKIE_SECURE = 'false'
$env:SESSION_COOKIE_NAME = 'se214_local_session'
$env:CSRF_COOKIE_NAME = 'se214_local_csrf'
$env:MAP_PROVIDER_MODE = 'sandbox'
$env:SUPABASE_URL = $supabaseUrl
$env:SUPABASE_ANON_KEY = ConvertTo-Ro $bm['SUPABASE_ANON_KEY']
$env:SUPABASE_SERVICE_ROLE_KEY = ConvertTo-Ro $bm['SUPABASE_SERVICE_ROLE_KEY']
if ($dungPayos) {
    $env:PAYMENT_GATEWAY_MODE = 'payos'
    $env:PAYOS_CLIENT_ID = ConvertTo-Ro $bm['PAYOS_CLIENT_ID']
    $env:PAYOS_API_KEY = ConvertTo-Ro $bm['PAYOS_API_KEY']
    $env:PAYOS_CHECKSUM_KEY = ConvertTo-Ro $bm['PAYOS_CHECKSUM_KEY']
    $env:PAYOS_RETURN_URL = 'http://localhost:5173/vi-tien'
    $env:PAYOS_CANCEL_URL = 'http://localhost:5173/vi-tien'
} else {
    $env:PAYMENT_GATEWAY_MODE = 'mo_phong'
}

# ---------------------------------------------------------------- 6. Du lieu demo
Write-Buoc '5. Du lieu demo (5 tai khoan, 25 tin, bao cao vi pham)'
& (Join-Path $PSScriptRoot 'nap-du-lieu-demo.ps1') -DockerContainer $Container -Database $Database -MatKhau $bm['DEMO_PASSWORD']

# ---------------------------------------------------------------- 7. Backend va frontend
$dangChay = Get-NetTCPConnection -State Listen -LocalPort 8080, 5173 -ErrorAction SilentlyContinue
if ($dangChay) {
    Stop-Loi "Cong 8080 hoac 5173 dang co chuong trinh khac dung (PID $(($dangChay.OwningProcess | Sort-Object -Unique) -join ', ')). Dong cua so backend/frontend cu roi chay lai."
}

Write-Buoc '6. Backend (cua so moi)'
$lenhBackend = "`$host.UI.RawUI.WindowTitle = 'SE214 backend'; Set-Location '$Repo\backend'; .\mvnw.cmd spring-boot:run"
Start-Process powershell -ArgumentList '-NoExit', '-ExecutionPolicy', 'Bypass', '-Command', $lenhBackend | Out-Null
Wait-Url 'http://localhost:8080/api/hello' 900 'backend'

Write-Buoc '7. Frontend (cua so moi)'
if (-not (Test-Path (Join-Path $Repo 'frontend\node_modules'))) {
    Push-Location (Join-Path $Repo 'frontend')
    try { & npm.cmd ci; if ($LASTEXITCODE -ne 0) { Stop-Loi 'npm ci that bai.' } } finally { Pop-Location }
}
$lenhFrontend = "`$host.UI.RawUI.WindowTitle = 'SE214 frontend'; Set-Location '$Repo\frontend'; npm.cmd run dev"
Start-Process powershell -ArgumentList '-NoExit', '-ExecutionPolicy', 'Bypass', '-Command', $lenhFrontend | Out-Null
Wait-Url 'http://localhost:5173/api/hello' 180 'frontend'

# ---------------------------------------------------------------- 8. payOS
$duongHam = $null
if ($dungPayos) {
    Write-Buoc '8. Duong ham va webhook payOS'
    if (-not (Test-Lenh cloudflared)) {
        Write-Host '  Chua co cloudflared, dang cai bang winget...'
        & winget install --id Cloudflare.cloudflared -e --accept-source-agreements --accept-package-agreements
        $env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User') + ";$env:JAVA_HOME\bin"
        if (-not (Test-Lenh cloudflared)) { Stop-Loi 'Cai cloudflared xong nhung chua thay lenh. Mo PowerShell moi va chay lai script.' }
    }
    Remove-Item $TepLogDuongHam -ErrorAction SilentlyContinue
    $cf = Start-Process cloudflared -ArgumentList 'tunnel', '--url', 'http://localhost:8080', '--logfile', $TepLogDuongHam -PassThru -WindowStyle Minimized
    for ($i = 0; $i -lt 45 -and -not $duongHam; $i++) {
        Start-Sleep 2
        $m = Select-String -Path $TepLogDuongHam -Pattern 'https://[a-z0-9-]+\.trycloudflare\.com' -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($m) { $duongHam = $m.Matches[0].Value }
    }
    if (-not $duongHam) {
        $duongHam = (Read-Host '  Khong tu doc duoc dia chi. Mo cua so cloudflared dang thu nho, chep dia chi https://...trycloudflare.com').Trim()
    }
    Write-Host "  Duong ham: $duongHam (PID $($cf.Id))"
    Start-Sleep 5
    & (Join-Path $Repo 'scripts\payos\dang-ky-webhook.ps1') -DiaChiCongKhai $duongHam
}

# ---------------------------------------------------------------- Xong
foreach ($k in 'DB_PASSWORD', 'SUPABASE_ANON_KEY', 'SUPABASE_SERVICE_ROLE_KEY', 'PAYOS_CLIENT_ID', 'PAYOS_API_KEY', 'PAYOS_CHECKSUM_KEY') {
    Remove-Item "Env:$k" -ErrorAction SilentlyContinue
}
$mkDemo = ConvertTo-Ro $bm['DEMO_PASSWORD']
Write-Host ''
Write-Host '================ DEMO DA CHAY ================' -ForegroundColor Green
Write-Host '  Mo:            http://localhost:5173'
Write-Host "  Mat khau demo: $mkDemo"
Write-Host '  demo.user@test.com   (chu tin, vi 500.000 d)  /dang-nhap'
Write-Host '  demo.user2@test.com  (chu tin thu hai)        /dang-nhap'
Write-Host '  demo.user3@test.com  (nguoi xem)              /dang-nhap'
Write-Host '  demo.mod@test.com    (kiem duyet vien)        /staff/login'
Write-Host '  demo.admin@test.com  (quan tri vien)          /staff/login'
if ($dungPayos) {
    Write-Host '  Nap vi: payOS THAT (toi thieu 10.000 d). Duong ham dang mo, tat khi xong:' -ForegroundColor Yellow
    Write-Host "    Stop-Process -Id $($cf.Id)"
} else {
    Write-Host '  Nap vi: cong mo phong, khong mat tien that.'
}
Write-Host '  Dung demo: dong 2 cua so "SE214 backend", "SE214 frontend", roi: docker stop se214-pg'
Write-Host '  Lan sau: chay lai dung lenh nay, khong phai nhap gi.'
Start-Process 'http://localhost:5173'
