param([int[]]$Words=(0..45),[int[]]$Roles=(0..2),[int]$Variation=0)
$ErrorActionPreference="Stop"
$root=Resolve-Path "$PSScriptRoot/../../.."
$out="$root/out/moss"
New-Item -ItemType Directory -Force $out|Out-Null
$scenes=Get-Content "$PSScriptRoot/scenes.txt"
if($scenes.Count -ne 46){throw "Scene count"}
$url='http://127.0.0.1:8190'
$descriptions=@('round glasses, straight long dark hair, neat bangs, blue eyes, navy blazer, red ribbon bow','ash brown bob haircut, gold hairpins, violet eyes, white short sleeved blouse with lavender bow, lilac plaid skirt','high red ponytail, amber eyes, burgundy athletic jacket with white stripes over a white T-shirt')
foreach($i in $Words){foreach($r in $Roles){
 $dest="$out/study-$r-$i.png"
 if($Variation -gt 0){$dest="$out/alt-$r-$i-$Variation.png"};if(Test-Path $dest){continue}
 if($r -eq 0 -and $i -eq 0){Copy-Item "$PSScriptRoot/shiori-rain.png" $dest;continue}
 $graph=Get-Content "$PSScriptRoot/shiori-rain-api.json" -Raw|ConvertFrom-Json -AsHashtable
 $graph['7'].inputs.x=@(96,528,992)[$r]
 $graph['7'].inputs.width=@(480,448,528)[$r]
 $graph['8'].inputs.prompt="Replace the white background and change her pose to illustrate this scene: $($scenes[$i]) Remove any unrelated props from the original. Keep exactly the same young adult woman, face, $($descriptions[$r]), delicate luminous anime illustration style, thin colored outlines and soft detailed shading. Single character, full bleed portrait, upper body, face in upper third, important objects beside her face, rich atmospheric environment, no lettering."
 $graph['11'].inputs.seed=721123+$r*100+$i+1000*$Variation
 if($i -eq 36 -and $r -eq 1){
  $graph['8'].inputs.prompt=$graph['8'].inputs.prompt.Replace('white short sleeved blouse with lavender bow, lilac plaid skirt','lavender long-sleeved winter coat with thick white fur cuffs and warm knitted mittens')
 }
 $graph['13'].inputs.filename_prefix="club-trio/glance06/study-$r-$i"
 $body=@{prompt=$graph}|ConvertTo-Json -Compress -Depth 16
 $job="$out/$r-$i-$Variation.id"
 if(Test-Path $job){$id=Get-Content $job -Raw;$id=$id.Trim()}else{
 $id=(Invoke-RestMethod "$url/prompt" -Method Post -ContentType application/json -Body $body).prompt_id
 $id |Set-Content $job
 }
 for($n=0;$n -lt 900;$n++){
 $h=(Invoke-RestMethod "$url/history/$id").$id
 if($h){break}
 Start-Sleep -Milliseconds 600
 }
 if(!$h.outputs.'13'){throw "No result $id"}
 $f=$h.outputs.'13'.images[0]
 curl.exe -fsS --retry 3 "$url/view?filename=$($f.filename)&subfolder=$($f.subfolder)&type=output" -o "$dest.part"
 if($LASTEXITCODE){throw "download"}
 Move-Item -LiteralPath "$dest.part" -Destination $dest
 "$(Get-Date -Format HH:mm:ss) $r $i $Variation"|Add-Content "$out/render.log"
}}
