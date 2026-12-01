# Serves the DSH web GUI on the LAN so the phone can open it.
# Prints one URL; open exactly that URL in the DSH Android app.
$ErrorActionPreference = 'Stop'

$install = 'C:\Users\Admin\AppData\Local\Programs\DeepSeek Harness'
$exe = Join-Path $install 'DeepSeek Harness.exe'
$bin = Join-Path $install 'resources\app.asar\dsh\node_modules\@deepseek-ai\dsh\lib\bin.js'
$port = 8080

if (-not (Test-Path $bin)) { throw "не найден DSH: $bin" }

$env:ELECTRON_RUN_AS_NODE = '1'
Write-Host "Запускаю DSH на 0.0.0.0:$port. Скопируй напечатанный URL в приложение." -ForegroundColor Cyan
& $exe $bin web --host 0.0.0.0 --port $port
