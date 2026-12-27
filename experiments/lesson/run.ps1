param([switch]$CheckUI)
$ErrorActionPreference = 'Stop'
Push-Location "$PSScriptRoot/../.."
try {
    $jdk = Get-ChildItem -Path .tools -Filter 'zulu*-win_x64' -Directory -ErrorAction SilentlyContinue | Select-Object -First 1
    $java = if ($jdk) { Join-Path $jdk.FullName 'bin/java.exe' } else { 'java' }
    $javac = if ($jdk) { Join-Path $jdk.FullName 'bin/javac.exe' } else { 'javac' }
    New-Item -ItemType Directory -Path 'out/lesson' -Force | Out-Null
    & $javac -encoding UTF-8 -d out/lesson src/Memory.java src/ReviewPlan.java experiments/lesson/Trial.java
    if ($LASTEXITCODE) { throw 'Could not compile the experiment.' }
    & $java -cp out/lesson ink.glance.study.Trial out/lesson/daily.csv
    if ($LASTEXITCODE) { throw 'Simulation failed.' }
    & node experiments/lesson/summarize.mjs
    if ($LASTEXITCODE) { throw 'Summary failed.' }
    & node experiments/lesson/build.mjs
    if ($LASTEXITCODE) { throw 'Prototype build failed.' }
    if ($CheckUI) {
        & node experiments/lesson/check.cjs
        if ($LASTEXITCODE) { throw 'Chrome smoke test failed.' }
    }
    (Resolve-Path 'out/lesson/Glance.html').Path
} finally {
    Pop-Location
}
