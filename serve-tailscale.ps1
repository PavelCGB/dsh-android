# Serves DSH to your phone from any network, not just your home Wi-Fi.
# Tailscale puts the PC and the phone in one private network, so the address
# works on mobile data or in a cafe. Nothing is exposed to the internet.
#
# One-time setup:
#   1. PC:    winget install --id Tailscale.Tailscale -e   (then sign in)
#   2. Phone: install Tailscale from Play Store, same account
#
# Then run this script and paste the printed URL into the app.
# Keep this window open; Ctrl+C stops the server.

$install = 'C:\Users\Admin\AppData\Local\Programs\DeepSeek Harness'
$exe = Join-Path $install 'DeepSeek Harness.exe'
$bin = Join-Path $install 'resources\app.asar\dsh\node_modules\@deepseek-ai\dsh\lib\bin.js'
$port = 8080

$tailscale = (Get-Command tailscale -ErrorAction SilentlyContinue).Source
if (-not $tailscale) {
    $tailscale = @("$env:ProgramFiles\Tailscale\tailscale.exe", "${env:ProgramFiles(x86)}\Tailscale\tailscale.exe") |
        Where-Object { Test-Path $_ } | Select-Object -First 1
}
if (-not $tailscale) { throw "Tailscale is not installed: winget install --id Tailscale.Tailscale -e" }

$ip = (& $tailscale ip -4 2>$null | Select-Object -First 1)
if (-not $ip -or $ip -notmatch '^\d+\.\d+\.\d+\.\d+$') {
    throw "Tailscale is not connected: open Tailscale and sign in."
}

# The host writes progress to stderr; that is not a failure.
$ErrorActionPreference = 'Continue'

$env:ELECTRON_RUN_AS_NODE = '1'
Write-Host "DSH listens on $ip`:$port (this PC's Tailscale address)." -ForegroundColor Cyan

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

