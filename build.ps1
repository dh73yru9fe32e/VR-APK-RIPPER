$ErrorActionPreference = "Stop"

$project   = Split-Path -Parent $MyInvocation.MyCommand.Path
$sdk       = "C:\Users\kenzo\AppData\Local\Temp\opencode\android-build"
$build     = Join-Path $project "build"
$bt        = Join-Path $sdk "build-tools\34.0.0"
$androidJar= Join-Path $sdk "platforms\android-34\android.jar"
$jdk       = "C:\Users\kenzo\AppData\Local\Programs\Eclipse Adoptium\jdk-25.0.5.8-hotspot"

$env:JAVA_HOME = $jdk
$env:PATH = "$jdk\bin;$bt;$env:PATH"

Remove-Item -Recurse -Force $build -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path "$build\gen","$build\classes","$build\dex" | Out-Null

& "$bt\aapt2.exe" link -o "$build\base.apk" -I $androidJar --manifest (Join-Path $project "AndroidManifest.xml") --java "$build\gen" --min-sdk-version 26 --target-sdk-version 34 --version-code 1 --version-name 1.0
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

$sources = @()
$sources += Get-ChildItem -Recurse "$build\gen" -Filter *.java | ForEach-Object { $_.FullName }
$sources += Get-ChildItem -Recurse (Join-Path $project "src") -Filter *.java | ForEach-Object { $_.FullName }

& "$jdk\bin\javac.exe" -source 8 -target 8 -Xlint:-options -encoding UTF-8 -classpath $androidJar -d "$build\classes" $sources
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

$classes = Get-ChildItem -Recurse "$build\classes" -Filter *.class | ForEach-Object { $_.FullName }
& "$bt\d8.bat" --lib $androidJar --min-api 26 --output "$build\dex" $classes
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Copy-Item "$build\base.apk" "$build\unsigned.apk" -Force
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open("$build\unsigned.apk", [System.IO.Compression.ZipArchiveMode]::Update)
$entry = $zip.CreateEntry("classes.dex", [System.IO.Compression.CompressionLevel]::Optimal)
$stream = $entry.Open()
$bytes = [System.IO.File]::ReadAllBytes((Join-Path $build "dex\classes.dex"))
$stream.Write($bytes, 0, $bytes.Length)
$stream.Dispose()
$zip.Dispose()

& "$bt\zipalign.exe" -p -f 4 "$build\unsigned.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

$oldPref = $ErrorActionPreference
$ErrorActionPreference = "Continue"
& "$jdk\bin\keytool.exe" -genkeypair -keystore "$build\ofx.jks" -storepass ofx1234 -keypass ofx1234 -alias ofx -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=ofx, OU=bench, O=ofx, L=fridge, ST=fridge, C=US" 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) { throw "keytool failed" }

& "$bt\apksigner.bat" sign --ks "$build\ofx.jks" --ks-pass pass:ofx1234 --key-pass pass:ofx1234 --v1-signing-enabled true --v2-signing-enabled true --out (Join-Path $project "QuestApkDumper.apk") "$build\aligned.apk" 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

& "$bt\apksigner.bat" verify --print-certs (Join-Path $project "QuestApkDumper.apk") 2>&1
$ErrorActionPreference = $oldPref
"APK: $(Join-Path $project 'QuestApkDumper.apk')"
