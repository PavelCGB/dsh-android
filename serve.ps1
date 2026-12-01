# Serves DSH on your home Wi-Fi so the phone can open it.
# Prints the exact URL to paste into the app and copies it to the clipboard.
#   powershell -ExecutionPolicy Bypass -File .\serve.ps1
#
# Keep this window open while you use the app. Ctrl+C stops the server.

$install = 'C:\Users\Admin\AppData\Local\Programs\DeepSeek Harness'
$exe = Join-Path $install 'DeepSeek Harness.exe'
$bin = Join-Path $install 'resources\app.asar\dsh\node_modules\@deepseek-ai\dsh\lib\bin.js'
$port = 8080

if (-not (Test-Path $exe)) { throw "DeepSeek Harness not found: $exe" }

# DSH refuses a wildcard bind on purpose, so one concrete address is chosen.
$addresses = @()
try {
    $addresses = [System.Net.Dns]::GetHostAddresses([System.Net.Dns]::GetHostName()) |
        Where-Object { $_.AddressFamily -eq 'InterNetwork' } |
        ForEach-Object { $_.IPAddressToString }
} catch { }
if (-not $addresses) {
    $addresses = @(Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
        Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' } |
        ForEach-Object { $_.IPAddress })
}
$ip = $addresses | Where-Object { $_ -like '192.168.*' -or $_ -like '10.*' -or $_ -like '172.*' } | Select-Object -First 1
if (-not $ip) { throw "No LAN address found; run ipconfig and read the IPv4 address" }

# The host writes progress to stderr; that is not a failure.
$ErrorActionPreference = 'Continue'

$env:ELECTRON_RUN_AS_NODE = '1'
Write-Host "DSH listens on $ip`:$port. Allow it in the firewall when Windows asks." -ForegroundColor Cyan
Write-Host "The address for the app appears below as soon as the token is printed." -ForegroundColor Cyan

& $exe $bin web --host $ip --port $port --no-open 2>&1 | ForEach-Object {
    if ($_ -match 'token=([A-Za-z0-9_\-]+)') {
        $url = "http://${ip}:${port}/?token=$($matches[1])"
        Write-Output ""
        Write-Output "  App address (menu -> Address -> Paste):"
        Write-Output "  $url"
        Write-Output ""
        try { Set-Clipboard -Value $url } catch { }
    }
    "$_"
}

