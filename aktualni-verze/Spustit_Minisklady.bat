@echo off
chcp 65001 >nul
title Minisklady - Google Chrome (localhost)
set "MS_BAT_FILE=%~f0"
set "MS_ROOT_DIR=%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$c = Get-Content -LiteralPath $env:MS_BAT_FILE -Raw -Encoding UTF8; $m = '###' + 'POWERSHELL_START' + '###'; $i = $c.LastIndexOf($m); if ($i -lt 0) { throw 'Chyba spousteciho skriptu.' }; Invoke-Expression $c.Substring($i + $m.Length)"
if errorlevel 1 (
    echo.
    echo Stisknete libovolnou klavesu pro zavreni...
    pause >nul
)
exit /b

###POWERSHELL_START###
$ErrorActionPreference = 'Stop'
$rootDir = [System.IO.Path]::GetFullPath($env:MS_ROOT_DIR)
$githubHtmlUrl = 'https://kont-premysl-sliva.github.io/mini-Sklady-2027/minisklady_pc.html'
$githubRawHtmlUrl = 'https://raw.githubusercontent.com/Kont-premysl-sliva/mini-Sklady-2027/main/minisklady_pc.html'

# Find the Minisklady HTML file in the same folder
$candidates = @('minisklady_pc.html', 'minisklady.html', 'index.html')
$entryFile = $null
foreach ($f in $candidates) {
    if (Test-Path -LiteralPath (Join-Path $rootDir $f)) {
        $entryFile = $f
        break
    }
}
if (-not $entryFile) {
    $anyHtml = Get-ChildItem -LiteralPath $rootDir -Filter '*minisklady*.html' -File | Select-Object -First 1
    if ($anyHtml) { $entryFile = $anyHtml.Name }
}
if (-not $entryFile) {
    $entryFile = 'minisklady_pc.html'
}

# Always pull the latest version from GitHub on startup (falls back to local file if offline)
$targetPath = Join-Path $rootDir $entryFile
Write-Host 'Kontroluji a stahuji nejnovejsi verzi Minisklady z GitHubu...' -ForegroundColor Cyan
$updatedFromGitHub = $false
$ts = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
foreach ($remoteUrl in @("$githubHtmlUrl`?t=$ts", "$githubRawHtmlUrl`?t=$ts")) {
    try {
        $resp = Invoke-WebRequest -Uri $remoteUrl -TimeoutSec 5 -UseBasicParsing -Headers @{ 'Cache-Control' = 'no-cache' } -ErrorAction Stop
        if ($resp.Content -and $resp.Content.Contains('APP_VERSION') -and $resp.Content.Contains('MINISKLADY')) {
            [System.IO.File]::WriteAllText($targetPath, $resp.Content, [System.Text.UTF8Encoding]::new($false))
            $updatedFromGitHub = $true
            Write-Host "Nejnovejsi verze uspesne nactena z GitHubu ($entryFile)." -ForegroundColor Green
            break
        }
    } catch { }
}
if (-not $updatedFromGitHub) {
    if (-not (Test-Path -LiteralPath $targetPath)) {
        Write-Host ''
        Write-Host 'CHYBA: Nepodarilo se stahnout minisklady_pc.html z GitHubu a lokalni soubor neexistuje!' -ForegroundColor Red
        exit 1
    }
    Write-Host 'Offline nebo GitHub nedostupny - pouzivam lokalni kopii.' -ForegroundColor Yellow
}

function Open-InChrome([string]$url) {
    $roots = @($env:ProgramFiles, ${env:ProgramFiles(x86)}, $env:LocalAppData) | Where-Object { -not [string]::IsNullOrWhiteSpace($_) }
    $chromeExe = $null
    foreach ($r in $roots) {
        $candidate = Join-Path $r 'Google\Chrome\Application\chrome.exe'
        if (Test-Path -LiteralPath $candidate -PathType Leaf) {
            $chromeExe = $candidate
            break
        }
    }
    try {
        if ($chromeExe) {
            Start-Process -FilePath $chromeExe -ArgumentList @($url)
        } else {
            Start-Process $url
        }
    } catch {
        try {
            Start-Process $url
        } catch {
            Write-Host "Nepodarilo se automaticky otevrit Chrome. Otevrete rucne v prohlizeci: $url" -ForegroundColor Yellow
        }
    }
}

# Check if Minisklady local server is already running on ports 8765..8775
foreach ($p in 8765..8775) {
    try {
        $resp = Invoke-WebRequest -Uri "http://localhost:$p/__minisklady_ping" -TimeoutSec 1 -UseBasicParsing -ErrorAction Stop
        if ($resp.Content -and $resp.Content.Trim() -eq 'MINISKLADY_OK') {
            $url = "http://localhost:$p/$entryFile"
            Write-Host "Minisklady server jiz bezi na $url - oteviram Google Chrome..." -ForegroundColor Green
            Open-InChrome $url
            Start-Sleep -Seconds 1
            exit 0
        }
    } catch { }
}

# Bind a pure .NET TcpListener on 127.0.0.1 (requires no admin rights, no Python, no Node.js)
$listener = $null
$port = 8765
foreach ($p in 8765..8799) {
    try {
        $tryListener = New-Object System.Net.Sockets.TcpListener([System.Net.IPAddress]::Loopback, $p)
        $tryListener.Start()
        $listener = $tryListener
        $port = $p
        break
    } catch { }
}
if (-not $listener) {
    Write-Host 'CHYBA: Nepodarilo se otevrit zadny lokalni port (8765-8799).' -ForegroundColor Red
    exit 1
}

$mimeTypes = @{
    '.html'        = 'text/html; charset=utf-8'
    '.htm'         = 'text/html; charset=utf-8'
    '.js'          = 'application/javascript; charset=utf-8'
    '.mjs'         = 'application/javascript; charset=utf-8'
    '.css'         = 'text/css; charset=utf-8'
    '.json'        = 'application/json; charset=utf-8'
    '.webmanifest' = 'application/manifest+json; charset=utf-8'
    '.svg'         = 'image/svg+xml'
    '.png'         = 'image/png'
    '.jpg'         = 'image/jpeg'
    '.jpeg'        = 'image/jpeg'
    '.ico'         = 'image/x-icon'
    '.txt'         = 'text/plain; charset=utf-8'
}

$appUrl = "http://localhost:$port/$entryFile"
Write-Host '============================================================' -ForegroundColor Magenta
Write-Host '  MINISKLADY - Lokalni server pro Google Chrome + Firebase' -ForegroundColor White
Write-Host '============================================================' -ForegroundColor Magenta
Write-Host "  Adresa:  $appUrl" -ForegroundColor Green
Write-Host "  Slozka:  $rootDir"
Write-Host ''
Write-Host '  Toto okno nechte minimalizovane behem prace v aplikaci.' -ForegroundColor Yellow
Write-Host '  Prihlaseni pres Google ucet funguje bez blokovani.' -ForegroundColor Yellow
Write-Host '  Pro ukonceni serveru zavrete toto okno (nebo Ctrl+C).'
Write-Host '============================================================' -ForegroundColor Magenta

Open-InChrome $appUrl

function Send-HttpResponse($stream, [int]$code, [string]$statusText, [string]$contentType, [byte[]]$bodyBytes) {
    $header = "HTTP/1.1 $code $statusText`r`n" +
              "Content-Type: $contentType`r`n" +
              "Content-Length: $($bodyBytes.Length)`r`n" +
              "Cache-Control: no-store`r`n" +
              "Connection: close`r`n`r`n"
    $headerBytes = [System.Text.Encoding]::ASCII.GetBytes($header)
    $stream.Write($headerBytes, 0, $headerBytes.Length)
    if ($bodyBytes.Length -gt 0) {
        $stream.Write($bodyBytes, 0, $bodyBytes.Length)
    }
    $stream.Flush()
}

try {
    while ($true) {
        $client = $listener.AcceptTcpClient()
        try {
            $client.ReceiveTimeout = 3000
            $client.SendTimeout = 5000
            $stream = $client.GetStream()
            $reader = New-Object System.IO.StreamReader($stream, [System.Text.Encoding]::ASCII, $false, 4096, $true)
            $reqLine = $reader.ReadLine()
            if ([string]::IsNullOrWhiteSpace($reqLine)) { continue }
            while ($true) {
                $h = $reader.ReadLine()
                if ([string]::IsNullOrEmpty($h)) { break }
            }

            $parts = $reqLine.Split(' ')
            $rawTarget = if ($parts.Length -ge 2) { $parts[1] } else { '/' }
            $pathOnly = ($rawTarget -split '\?')[0]
            $decodedPath = [System.Uri]::UnescapeDataString($pathOnly)

            if ($decodedPath -eq '/__minisklady_ping') {
                Send-HttpResponse $stream 200 'OK' 'text/plain; charset=utf-8' ([System.Text.Encoding]::UTF8.GetBytes('MINISKLADY_OK'))
                continue
            }

            $rel = $decodedPath.TrimStart('/')
            if ([string]::IsNullOrWhiteSpace($rel)) { $rel = $entryFile }
            $rel = $rel.Replace('/', [System.IO.Path]::DirectorySeparatorChar)
            $fullPath = [System.IO.Path]::GetFullPath((Join-Path $rootDir $rel))

            if (-not $fullPath.StartsWith($rootDir, [System.StringComparison]::OrdinalIgnoreCase) -or -not (Test-Path -LiteralPath $fullPath -PathType Leaf)) {
                Send-HttpResponse $stream 404 'Not Found' 'text/plain; charset=utf-8' ([System.Text.Encoding]::UTF8.GetBytes('404 Not Found'))
                continue
            }

            $ext = [System.IO.Path]::GetExtension($fullPath).ToLowerInvariant()
            $ct = if ($mimeTypes.ContainsKey($ext)) { $mimeTypes[$ext] } else { 'application/octet-stream' }
            $bytes = [System.IO.File]::ReadAllBytes($fullPath)
            Send-HttpResponse $stream 200 'OK' $ct $bytes
        } catch {
            # Ignore transient browser socket closes
        } finally {
            try { $client.Close() } catch { }
        }
    }
} finally {
    try { $listener.Stop() } catch { }
}
