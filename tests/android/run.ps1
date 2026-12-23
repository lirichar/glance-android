param([string]$Maven="mvn",[string]$Settings="")
$ErrorActionPreference='Stop'
Push-Location "$PSScriptRoot/../.."
try {
  if(!(Test-Path Glance.apk)){throw 'Build Glance.apk first'}
  $work="out/robo"
  $config="$work/src/test/resources/com/android/tools"
  New-Item -Force -ItemType Directory $config,"$work/src/test/java","$work/sdk" | Out-Null
  Copy-Item "$PSScriptRoot/test_config.properties" $config
  Copy-Item "$PSScriptRoot/*.java" "$work/src/test/java"
  Copy-Item "$PSScriptRoot/pom.xml" $work
  $sdk="15-robolectric-12650502-i7"
  $file="android-all-instrumented-$sdk.jar"
  if(!(Test-Path "$work/sdk/$file")){
    Invoke-WebRequest "https://repo.maven.apache.org/maven2/org/robolectric/android-all-instrumented/$sdk/$file" -OutFile "$work/sdk/$file"
  }
  foreach($pair in @(@('monitor','monitor/1.7.2/monitor-1.7.2'),@('espresso','espresso/espresso-idling-resource/3.6.1/espresso-idling-resource-3.6.1'))){
    $target="$work/"+$pair[0]
    if(Test-Path "$target.jar"){continue}
    Invoke-WebRequest ("https://dl.google.com/dl/android/maven2/androidx/test/"+$pair[1]+".aar") -OutFile "$target.zip"
    Expand-Archive "$target.zip" $target -Force
    Copy-Item "$target/classes.jar" "$target.jar"
  }
  $options=@('-B','-ntp','-f',"$work/pom.xml")
  if($Settings){$options+=@('-s',$Settings)}
  & $Maven @options test
  if($LASTEXITCODE){throw 'UI tests failed'}
}finally{Pop-Location}
