param([string]$KeystorePath = '')
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$jdk = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'D:\IDE\jdk-21.0.13.1+2' }
$keystore = if ($KeystorePath) { $KeystorePath } else { Join-Path $root 'keystore.jks' }
$keytool = Join-Path $jdk 'bin\keytool.exe'
$env:JAVA_HOME = $jdk
$env:ANDROID_HOME = $sdk
$env:ANDROID_SDK_ROOT = $sdk
$env:Path = "$jdk\bin;$sdk\platform-tools;$env:Path"

$src = Join-Path $root 'app\src\main'
$build = Join-Path $root 'build'
$dist = Join-Path $root 'dist'
$resZip = Join-Path $build 'res.zip'
$gen = Join-Path $build 'gen'
$classes = Join-Path $build 'classes'
$dexDir = Join-Path $build 'dex'
$baseApk = Join-Path $build 'base-unaligned.apk'
$alignedApk = Join-Path $build 'aligned.apk'
$outApk = Join-Path $dist 'DietTrainStar-v1.1.0.apk'

$androidJar = Join-Path $sdk 'platforms\android-35\android.jar'
$aapt2 = Join-Path $sdk 'build-tools\35.0.0\aapt2.exe'
$zipalign = Join-Path $sdk 'build-tools\35.0.0\zipalign.exe'
$d8 = Join-Path $sdk 'build-tools\35.0.0\d8.bat'
$apksigner = Join-Path $sdk 'build-tools\35.0.0\apksigner.bat'
$javac = Join-Path $jdk 'bin\javac.exe'
$jar = Join-Path $jdk 'bin\jar.exe'

if (Test-Path $build) { Remove-Item -Recurse -Force $build }
if (-not (Test-Path $dist)) { New-Item -ItemType Directory -Force -Path $dist | Out-Null }
New-Item -ItemType Directory -Force -Path $gen, $classes, $dexDir | Out-Null

Write-Host '[1/7] aapt2 compile resources'
& $aapt2 compile --dir (Join-Path $src 'res') -o $resZip
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile failed' }

Write-Host '[2/7] aapt2 link manifest'
& $aapt2 link -o $baseApk -I $androidJar --manifest (Join-Path $src 'AndroidManifest.xml') -R $resZip --java $gen --auto-add-overlay --min-sdk-version 26 --target-sdk-version 35 --version-code 2 --version-name '1.1.0'
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link failed' }

Write-Host '[3/7] javac'
$sources = @()
$sources += Get-ChildItem -Recurse -Path (Join-Path $src 'java') -Filter '*.java' | ForEach-Object { $_.FullName }
$sources += Get-ChildItem -Recurse -Path $gen -Filter '*.java' | ForEach-Object { $_.FullName }
$srcList = Join-Path $build 'sources.txt'
$sourceLines = [string[]]($sources | ForEach-Object { '"' + ($_ -replace '\\', '/') + '"' })
[System.IO.File]::WriteAllLines($srcList, $sourceLines, (New-Object System.Text.UTF8Encoding($false)))
$env:JAVA_TOOL_OPTIONS = '-Duser.language=en -Duser.country=US'
$javacLog = Join-Path $build 'javac.log'
$javacCmd = "`"$javac`" --release 11 -encoding UTF-8 -classpath `"$androidJar`" -d `"$classes`" @`"$srcList`" > `"$javacLog`" 2>&1"
& cmd /c $javacCmd
$javacCode = $LASTEXITCODE
if (Test-Path $javacLog) { Get-Content $javacLog | ForEach-Object { Write-Host $_ } }
Remove-Item Env:JAVA_TOOL_OPTIONS -ErrorAction SilentlyContinue
if ($javacCode -ne 0) { throw 'javac failed' }

Write-Host '[4/7] package classes.jar'
& $jar cf (Join-Path $build 'classes.jar') -C $classes .
if ($LASTEXITCODE -ne 0) { throw 'jar failed' }

Write-Host '[5/7] d8 dex'
Push-Location $build
& cmd /c "`"$d8`" --release --lib `"$androidJar`" --min-api 26 --output `"$dexDir`" `"$(Join-Path $build 'classes.jar')`"" 2>&1 | Out-Host
if ($LASTEXITCODE -ne 0) { Pop-Location; throw 'd8 failed' }
Pop-Location

Write-Host '[6/7] add dex + assets + zipalign'
Copy-Item $baseApk (Join-Path $build 'unsigned.apk') -Force
# aapt2 -A flattens subdirectories with backslashes on Windows, which AssetManager cannot open.
# Add all offline assets through jar using canonical assets/... forward-slash paths instead.
$assetStage = Join-Path $build 'asset_stage'
$assetOut = Join-Path $assetStage 'assets'
New-Item -ItemType Directory -Force -Path $assetOut | Out-Null
Copy-Item (Join-Path $src 'assets\*') $assetOut -Recurse -Force
& $jar uf (Join-Path $build 'unsigned.apk') -C $assetStage assets
if ($LASTEXITCODE -ne 0) { throw 'add assets failed' }
& $jar uf (Join-Path $build 'unsigned.apk') -C $dexDir classes.dex
if ($LASTEXITCODE -ne 0) { throw 'add dex failed' }
& $zipalign -f -p 4 (Join-Path $build 'unsigned.apk') $alignedApk
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

Write-Host '[7/7] sign + verify'
if (-not (Test-Path $keystore)) {
    Write-Host 'keystore not found, generating a local test keystore...'
    & cmd /c "`"$keytool`" -genkeypair -keystore `"$keystore`" -storepass diettrain2026 -keypass diettrain2026 -alias diettrain -keyalg RSA -keysize 2048 -validity 10000 -dname `"CN=Diet Train Star, OU=Local, O=DietTrainStar, L=Local, S=Local, C=CN`" > NUL 2>&1"
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $keystore)) { throw 'keytool failed to generate keystore' }
}
& cmd /c "`"$apksigner`" sign --v4-signing-enabled false --ks `"$keystore`" --ks-key-alias diettrain --ks-pass pass:diettrain2026 --key-pass pass:diettrain2026 --out `"$outApk`" `"$alignedApk`"" 2>&1 | Out-Host
if ($LASTEXITCODE -ne 0) { throw 'apksigner sign failed' }
$verifyLog = Join-Path $build 'verify.log'
& cmd /c "`"$apksigner`" verify --verbose --print-certs `"$outApk`" > `"$verifyLog`" 2>&1"
$verifyCode = $LASTEXITCODE
Get-Content $verifyLog | Select-Object -First 14 | ForEach-Object { Write-Host $_ }
if ($verifyCode -ne 0) { throw 'apksigner verify failed' }
$fi = Get-Item $outApk
Write-Host ("APK OK: {0} ({1:N2} MB)" -f $fi.FullName, ($fi.Length / 1MB))
