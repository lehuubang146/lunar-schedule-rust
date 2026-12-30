$ErrorActionPreference = "Stop"

$SdkRoot = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "D:\Android\Sdk" }
$BuildTools = Join-Path $SdkRoot "build-tools\36.0.0"
$PlatformJar = Join-Path $SdkRoot "platforms\android-37.0\android.jar"

$Aapt2 = Join-Path $BuildTools "aapt2.exe"
$D8 = Join-Path $BuildTools "d8.bat"
$ZipAlign = Join-Path $BuildTools "zipalign.exe"
$ApkSigner = Join-Path $BuildTools "apksigner.bat"
$JavaBin = (Get-Command java).Source
$JavaHomeAuto = Split-Path (Split-Path $JavaBin)
$env:JAVA_HOME = $JavaHomeAuto
$Keytool = Join-Path (Split-Path $JavaBin) "keytool.exe"

$BuildDir = Join-Path $PSScriptRoot "build\apk"
$GenDir = Join-Path $BuildDir "gen"
$ClassesDir = Join-Path $BuildDir "classes"
$DexDir = Join-Path $BuildDir "dex"
$ResZip = Join-Path $BuildDir "res.zip"
$UnsignedApk = Join-Path $BuildDir "unsigned.apk"
$AlignedApk = Join-Path $BuildDir "aligned.apk"
$ManifestText = Get-Content -Raw -Encoding UTF8 (Join-Path $PSScriptRoot "AndroidManifest.xml")
$VersionName = if ($ManifestText -match 'android:versionName="([^"]+)"') { $Matches[1] } else { "1.0.0" }
$OutApk = Join-Path $PSScriptRoot "dist\am-lich-v$VersionName.apk"
$Keystore = Join-Path $PSScriptRoot "build\debug.keystore"

if (Test-Path $BuildDir) { Remove-Item -Recurse -Force $BuildDir }
New-Item -ItemType Directory -Force -Path $GenDir, $ClassesDir, $DexDir, (Split-Path $OutApk) | Out-Null

Write-Host "[1/6] Compiling resources with aapt2..."
& $Aapt2 compile --dir (Join-Path $PSScriptRoot "res") -o $ResZip
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Host "[2/6] Linking resources and manifest..."
& $Aapt2 link `
    -I $PlatformJar `
    --manifest (Join-Path $PSScriptRoot "AndroidManifest.xml") `
    --java $GenDir `
    --min-sdk-version 24 `
    --target-sdk-version 36 `
    -o $UnsignedApk `
    $ResZip
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Host "[3/6] Compiling Java sources (release 11, UTF-8)..."
$JavaFiles = @()
$JavaFiles += Get-ChildItem -Recurse (Join-Path $PSScriptRoot "src") -Filter "*.java" | ForEach-Object { $_.FullName }
$JavaFiles += Get-ChildItem -Recurse $GenDir -Filter "*.java" | ForEach-Object { $_.FullName }
& javac --release 11 -encoding UTF-8 -cp $PlatformJar -d $ClassesDir $JavaFiles
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Host "[4/6] Converting bytecode to DEX with d8..."
$ClassFiles = Get-ChildItem -Recurse $ClassesDir -Filter "*.class" | ForEach-Object { $_.FullName }
& $D8 --release --min-api 24 --lib $PlatformJar --output $DexDir $ClassFiles
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Host "[5/6] Packaging and aligning APK..."
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$Zip = [System.IO.Compression.ZipFile]::Open($UnsignedApk, [System.IO.Compression.ZipArchiveMode]::Update)
$DexFile = Join-Path $DexDir "classes.dex"
[System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($Zip, $DexFile, "classes.dex", [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
$Zip.Dispose()

& $ZipAlign -f -p 4 $UnsignedApk $AlignedApk
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

Write-Host "[6/6] Signing APK with apksigner..."
if (-not (Test-Path $Keystore)) {
    & $Keytool -genkeypair -v -keystore $Keystore -storepass android -alias amlichdebug `
        -keypass android -keyalg RSA -keysize 2048 -validity 10000 `
        -dname "CN=AmLich,O=Local,C=VN"
    if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
}
& $ApkSigner sign --ks $Keystore --ks-pass pass:android --key-pass pass:android `
    --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true `
    --out $OutApk $AlignedApk
if ($LASTEXITCODE -ne 0) { throw "apksigner sign failed" }

Write-Host "Verifying signature..."
& $ApkSigner verify --verbose --print-certs $OutApk
if ($LASTEXITCODE -ne 0) { throw "apksigner verify failed" }

$SizeBytes = (Get-Item $OutApk).Length
$SizeKb = [Math]::Round($SizeBytes / 1024.0, 2)
Write-Host "SUCCESS: $OutApk ($SizeBytes bytes / $SizeKb KB)"
