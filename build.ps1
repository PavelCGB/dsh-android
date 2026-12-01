# Builds dsh-android.apk with the Android SDK build-tools directly.
# No Gradle, no AGP: one activity, a theme and an icon.
# Locally: uses %LOCALAPPDATA%\Android\Sdk and Android Studio's JDK.
# In CI:   uses %ANDROID_HOME% and %JAVA_HOME% when they are set.
$ErrorActionPreference = 'Continue'

$root = $PSScriptRoot

function Newest-Dir($parent, $filter) {
    if (-not (Test-Path $parent)) { return $null }
    Get-ChildItem $parent -Directory -Filter $filter |
        Sort-Object { [int](($_.Name -split '\D+')[0]) } |
        Select-Object -Last 1 -ExpandProperty FullName
}

$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$bt = Newest-Dir "$sdk\build-tools" '*'
$platform = Newest-Dir "$sdk\platforms" 'android-*'
$jar = if ($platform) { Join-Path $platform 'android.jar' } else { $null }
$jdk = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'C:\Program Files\Android\Android Studio\jbr' }

foreach ($path in @($sdk, $bt, $jar, $jdk)) {
    if (-not $path -or -not (Test-Path $path)) { throw "missing: $path" }
}
$env:PATH = "$jdk\bin;$bt;$env:PATH"

# Version comes from the release tag in CI (v1.1 -> 1.1), or from the defaults.
$versionName = if ($env:VERSION_NAME) { $env:VERSION_NAME } else { '1.2' }
$versionCode = if ($env:VERSION_CODE) { [int]$env:VERSION_CODE } else { 3 }

$build = "$root\build"
$apk = "$root\dsh-android.apk"
Remove-Item $build -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Path "$build\classes", "$build\dex", "$build\gen" -Force | Out-Null

& "$bt\aapt2.exe" compile --dir "$root\res" -o "$build\res.zip"
if ($LASTEXITCODE) { throw "aapt2 compile failed" }

& "$bt\aapt2.exe" link `
    -o "$build\base.apk" `
    -I $jar `
    --manifest "$root\AndroidManifest.xml" `
    "$build\res.zip" `
    --java "$build\gen" `
    --min-sdk-version 29 `
    --target-sdk-version 36 `
    --version-code $versionCode `
    --version-name $versionName
if ($LASTEXITCODE) { throw "aapt2 link failed" }

$genSources = Get-ChildItem "$build\gen" -Recurse -Filter *.java -ErrorAction SilentlyContinue | ForEach-Object FullName
$sources = @(Get-ChildItem "$root\src" -Recurse -Filter *.java | ForEach-Object FullName) + $genSources
& "$jdk\bin\javac.exe" -source 17 -target 17 -nowarn -Xlint:-options -classpath $jar -d "$build\classes" $sources
if ($LASTEXITCODE) { throw "javac failed" }

$classes = Get-ChildItem "$build\classes" -Recurse -Filter *.class | ForEach-Object FullName
& "$bt\d8.bat" --release --lib $jar --min-api 29 --output "$build\dex" $classes
if ($LASTEXITCODE) { throw "d8 failed" }

Copy-Item "$build\base.apk" "$build\unsigned.apk" -Force
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open("$build\unsigned.apk", 'Update')
[System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$build\dex\classes.dex", "classes.dex") | Out-Null
$zip.Dispose()

& "$bt\zipalign.exe" -f -p 4 "$build\unsigned.apk" "$build\aligned.apk"
if ($LASTEXITCODE) { throw "zipalign failed" }

$keystore = "$root\debug.keystore"
if (-not (Test-Path $keystore)) {
    if (-not $env:KEYSTORE_BASE64) { throw "debug.keystore missing and KEYSTORE_BASE64 not set" }
    [IO.File]::WriteAllBytes($keystore, [Convert]::FromBase64String($env:KEYSTORE_BASE64))
}

$storePass = if ($env:KEYSTORE_PASSWORD) { $env:KEYSTORE_PASSWORD } else { 'android' }
& "$bt\apksigner.bat" sign --ks $keystore --ks-pass "pass:$storePass" --key-pass "pass:$storePass" `
    --min-sdk-version 29 --out $apk "$build\aligned.apk"
if ($LASTEXITCODE) { throw "apksigner sign failed" }

& "$bt\apksigner.bat" verify --print-certs $apk | Out-Null
if ($LASTEXITCODE) { throw "apksigner verify failed" }

& "$bt\aapt2.exe" dump badging $apk | Select-String 'package:|application-label'
Get-Item $apk | Select-Object Name, Length

