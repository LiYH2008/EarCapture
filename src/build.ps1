param([string]$Jdk,[string]$BuildTools,[string]$AndroidJar)
$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
function Invoke-Checked($exe){ & $exe @args; if ($LASTEXITCODE) {throw $exe} }
New-Item -Type Directory -Force ../capclasses,../capdex,../outputs | Out-Null
Invoke-Checked "$Jdk/bin/javac.exe" -encoding UTF-8 --release 8 -classpath $AndroidJar -d ../capclasses Main.java
$files = @(Get-ChildItem ../capclasses -Recurse -Filter *.class | Select-Object -ExpandProperty FullName)
Invoke-Checked "$Jdk/bin/java.exe" -cp "$BuildTools/lib/d8.jar" com.android.tools.r8.D8 --min-api 31 --lib $AndroidJar --output ../capdex @files
Invoke-Checked "$BuildTools/aapt2.exe" link -I $AndroidJar --manifest AndroidManifest.xml -o ../base.apk
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip=[IO.Compression.ZipFile]::Open((Resolve-Path ../base.apk).Path,'Update')
try{[IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip,(Resolve-Path ../capdex/classes.dex).Path,'classes.dex') | Out-Null}finally{$zip.Dispose()}
Invoke-Checked "$BuildTools/zipalign.exe" -f 4 ../base.apk ../aligned.apk
if (!(Test-Path ../debug.p12)){Invoke-Checked "$Jdk/bin/keytool.exe" -genkeypair -keystore ../debug.p12 -storepass android -alias test -keyalg RSA -validity 10000 -dname CN=EarCapture}
$out="../outputs/EarCapture.apk"
Invoke-Checked "$Jdk/bin/java.exe" -jar "$BuildTools/lib/apksigner.jar" sign --ks ../debug.p12 --ks-pass pass:android --out $out --v4-signing-enabled false ../aligned.apk
Invoke-Checked "$Jdk/bin/java.exe" -jar "$BuildTools/lib/apksigner.jar" verify --verbose $out
Invoke-Checked "$BuildTools/zipalign.exe" -c 4 $out
