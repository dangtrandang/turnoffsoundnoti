$ErrorActionPreference = "Stop"

$SdkRoot = "$env:LOCALAPPDATA\Android\Sdk"
$BuildTools = "$SdkRoot\build-tools\34.0.0"
$AndroidJar = "$SdkRoot\platforms\android-33\android.jar"

$Root = $PSScriptRoot
$AppDir = "$Root\app"
$OutDir = "$Root\build"
$GenDir = "$OutDir\gen"
$ObjDir = "$OutDir\obj"
$ResFlatDir = "$OutDir\res_flat"
$DexDir = "$OutDir\dex"

if (Test-Path $OutDir) { Remove-Item -Recurse -Force $OutDir }
New-Item -ItemType Directory -Force -Path $GenDir, $ObjDir, $ResFlatDir, $DexDir | Out-Null

Write-Host "[1/6] Compiling resources with aapt2..."
& "$BuildTools\aapt2.exe" compile --dir "$AppDir\res" -o "$ResFlatDir\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Host "[2/6] Linking resources and generating R.java..."
& "$BuildTools\aapt2.exe" link `
    -I "$AndroidJar" `
    --manifest "$AppDir\AndroidManifest.xml" `
    --java "$GenDir" `
    -o "$OutDir\unsigned.apk" `
    "$ResFlatDir\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Host "[3/6] Compiling Java sources..."
$JavaFiles = @(
    Get-ChildItem -Recurse -Path "$AppDir\src" -Filter "*.java" | ForEach-Object { $_.FullName }
    Get-ChildItem -Recurse -Path "$GenDir" -Filter "*.java" | ForEach-Object { $_.FullName }
)
& javac --release 8 -encoding UTF-8 -classpath "$AndroidJar" -d "$ObjDir" $JavaFiles
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Host "[4/6] Converting bytecode to DEX with d8..."
$ClassFiles = Get-ChildItem -Recurse -Path "$ObjDir" -Filter "*.class" | ForEach-Object { $_.FullName }
& "$BuildTools\d8.bat" --lib "$AndroidJar" --min-api 26 --output "$DexDir" $ClassFiles
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Host "[5/6] Packaging classes.dex and aligning APK..."
Add-Type -AssemblyName System.IO.Compression.FileSystem
$Zip = [System.IO.Compression.ZipFile]::Open("$OutDir\unsigned.apk", "Update")
[System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($Zip, "$DexDir\classes.dex", "classes.dex", "Optimal") | Out-Null
$Zip.Dispose()

& "$BuildTools\zipalign.exe" -f -p 4 "$OutDir\unsigned.apk" "$OutDir\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

Write-Host "[6/6] Signing APK..."
$Keystore = "$Root\debug.keystore"
if (-not (Test-Path $Keystore)) {
    & keytool -genkeypair -v -keystore "$Keystore" -alias androiddebugkey `
        -keyalg RSA -keysize 2048 -validity 10000 `
        -storepass android -keypass android `
        -dname "CN=TurnOffSoundNoti,O=Local,C=VN" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
}

$FinalApk = "$OutDir\TurnOffSoundNoti.apk"
& "$BuildTools\apksigner.bat" sign `
    --ks "$Keystore" --ks-key-alias androiddebugkey `
    --ks-pass pass:android --key-pass pass:android `
    --out "$FinalApk" "$OutDir\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

Write-Host "BUILD SUCCESS: $FinalApk"
