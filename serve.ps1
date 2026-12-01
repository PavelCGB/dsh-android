# Serves the DSH web GUI on the LAN so the phone can open it.
# Prints one URL; open exactly that URL in the DSH Android app.
# Run it in PowerShell from this folder:
#   powershell -ExecutionPolicy Bypass -File .\serve.ps1
$ErrorActionPreference = 'Stop'

$install = 'C:\Users\Admin\AppData\Local\Programs\DeepSeek Harness'
$exe = Join-Path $install 'DeepSeek Harness.exe'
$bin = Join-Path $install 'resources\app.asar\dsh\node_modules\@deepseek-ai\dsh\lib\bin.js'
$port = 8080

# Test-Path cannot see inside app.asar, so only the executable is checked here.
if (-not (Test-Path $exe)) { throw "не найден DeepSeek Harness: $exe" }

$env:ELECTRON_RUN_AS_NODE = '1'
Write-Host "Запускаю DSH на 0.0.0.0:$port." -ForegroundColor Cyan
Write-Host "Ниже появится строка вида  http://<ip>:8080/?token=...  — скопируй её целиком" -ForegroundColor Cyan
Write-Host "и вставь в приложении: меню (⋮) → Адрес → Вставить." -ForegroundColor Cyan
& $exe $bin web --host 0.0.0.0 --port $port --no-open
