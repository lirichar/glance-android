$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$env:JAVA_HOME=(Get-Item .tools/zulu*-win_x64).FullName
$bin="$env:JAVA_HOME/bin"
$b=".tools/android-15"
$j=".tools/android-35/android.jar"
function Confirm-BuildStep { if ($LASTEXITCODE) {throw "Build failed $LASTEXITCODE"} }
New-Item -Force -Type Directory out,out/classes | Out-Null
# AssetManager.openFd requires uncompressed audio for offline playback.
& "$b/aapt.exe" package -f -0 wav -M AndroidManifest.xml -S res -A assets -I $j -F out/base.apk
Confirm-BuildStep
& "$bin/javac" -source 8 -target 8 -bootclasspath "$j;$b/core-lambda-stubs.jar" -encoding UTF-8 -d out/classes (Get-ChildItem src/*.java).FullName
Confirm-BuildStep
& "$bin/jar" cf out/code.jar -C out/classes .
Confirm-BuildStep
& "$bin/java" -cp "$b/lib/d8.jar" com.android.tools.r8.D8 --min-api 28 --lib $j --output out out/code.jar
Confirm-BuildStep
Push-Location out
try { & "../$b/aapt.exe" add base.apk classes.dex; Confirm-BuildStep } finally { Pop-Location }
& "$b/zipalign.exe" -f 4 out/base.apk out/aligned.apk
Confirm-BuildStep
if (!(Test-Path .tools/test.jks)) {
 & "$bin/keytool" -genkeypair -keystore .tools/test.jks -alias test -storepass android -keypass android -keyalg RSA -validity 10000 -dname "CN=Glance local test"
 Confirm-BuildStep
}
& "$bin/java" -jar "$b/lib/apksigner.jar" sign --ks .tools/test.jks --ks-pass pass:android --out Glance.apk out/aligned.apk
Confirm-BuildStep
& "$bin/java" -jar "$b/lib/apksigner.jar" verify --verbose Glance.apk
Confirm-BuildStep
