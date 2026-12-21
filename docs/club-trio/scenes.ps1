param([int[]]$Roles=@(0,1,2),[int[]]$Scenes=@(0,1,2))
$ErrorActionPreference='Stop'
$u='http://127.0.0.1:8188'
$rolesText=@('long straight black hair, blunt bangs, navy hairclip, blue grey eyes, thin round glasses, navy school blazer with gold buttons, white shirt, red ribbon bow, navy pleated skirt','ash brown bob hair, crossed gold hairpins, purple eyes, short sleeved white blouse with lilac ribbon bow, lavender plaid skirt','red high ponytail, amber eyes, open burgundy track jacket with white stripes, white shirt, black athletic shorts')
$actions=@('rain, raindrops, transparent umbrella, rainy street, green hedge, She holds a clear umbrella above her head and smiles at the raindrops falling onto her open palm. Rain streaks fill the air.','shiba inu, puppy, outdoors, sunny green park, She holds a small tan and white shiba inu puppy close beside her face at shoulder height, smiling at the puppy. Both faces visible in upper third.','ocean, beach, seaside, waves, horizon, clear blue sky, summer, She stands on the beach smiling and looking back at viewer with the brilliant turquoise ocean behind her and white waves rolling ashore.')
foreach($r in $Roles){foreach($i in $Scenes){
 $p=Get-Content "$PSScriptRoot/anima-api.json" -Raw | ConvertFrom-Json -AsHashtable
 $p.Remove('4')
 $p['5']=@{class_type='EmptySD3LatentImage';inputs=@{width=768;height=1152;batch_size=1}}
 $p['6'].inputs.text="masterpiece, best quality, newest, anime coloring, 1girl, solo, upper body, fine lineart, luminous eyes, detailed hair, soft cool shadows, expressive face, clean cel shading, bright daylight, Japanese anime game illustration, young adult woman, $($rolesText[$r]), $($actions[$i])"
 $p['8'].inputs.denoise=1.0
 $p['8'].inputs.seed=721123+$r*100+$i
 $p['10'].inputs.filename_prefix="club-trio/study-$r-$i"
 $id=(Invoke-RestMethod "$u/prompt" -Method Post -ContentType 'application/json' -Body (@{prompt=$p}|ConvertTo-Json -Depth 15 -Compress)).prompt_id
 for($n=0;$n -lt 240;$n++){Start-Sleep 1;$history=(Invoke-RestMethod "$u/history/$id").$id;if($history){break}}
 $pic=$history.outputs.'10'.images[0]
 if(!$pic){throw "generation failed $id"}
 Invoke-WebRequest "$u/view?filename=$($pic.filename)&subfolder=$($pic.subfolder)&type=output" -OutFile "$PSScriptRoot/../../assets/study-$r-$i.png"
 Write-Output "$r-$i"
}}
