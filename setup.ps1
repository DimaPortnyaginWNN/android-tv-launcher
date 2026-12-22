param([Parameter(Mandatory)][string]$PC,[Parameter(Mandatory)][string]$Projector,[switch]$SkipDepth)
$ErrorActionPreference='Stop'
Set-Location "$PSScriptRoot/work/diagnostics"
foreach($ip in @($PC,$Projector)){
 if($ip -notmatch '^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)[0-9.]+$' -or ([ipaddress]$ip).ToString() -ne $ip){throw 'Use private IPv4 addresses'}
}
if($PC -eq $Projector){throw 'Addresses must differ'}
if(Test-Path local.json){
 $existing=Get-Content local.json -Raw|ConvertFrom-Json
 if($existing.pc -ne $PC -or $existing.projector -ne $Projector){throw 'Existing pairing belongs to another address. Use a fresh project directory.'}
}
$base='https://github.com/DimaPortnyaginWNN/android-tv-launcher/releases/latest/download'
New-Item -ItemType Directory -Force ../../outputs|Out-Null
if(!(Test-Path release.json)){
 $meta=Invoke-RestMethod "$base/release.json"
 if($meta.name -notmatch '^GugelGPT-TV-[0-9.]+\.apk$'){throw 'Invalid release'}
 $dest="../../outputs/$($meta.name)"
 Invoke-WebRequest "$base/$($meta.name)" -OutFile $dest
 if((Get-FileHash $dest).Hash -ne $meta.sha256){throw 'APK checksum mismatch'}
 $meta|ConvertTo-Json|Set-Content release.json -Encoding utf8NoBOM
}
if(!(Test-Path local.json)){
 if((Test-Path receiver.p12) -or (Test-Path token)){throw 'Pairing files exist. Use a fresh folder.'}
 $pass=[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
 $token=[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)).ToLowerInvariant()
 $pass|Set-Content pass -Encoding ascii
 & keytool -genkeypair -alias receiver -keyalg RSA -keysize 3072 -dname "CN=GugelGPT TV" -validity 3650 -ext "SAN=ip:$PC" -storetype PKCS12 -keystore receiver.p12 -storepass:file pass
 if($LASTEXITCODE){throw 'Certificate generation failed'}
 & keytool -exportcert -alias receiver -keystore receiver.p12 -storepass:file pass -file receiver.cer
 if($LASTEXITCODE){throw 'Certificate export failed'}
 $token|Set-Content token -Encoding ascii
 @{host=$PC;cert=[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path receiver.cer).Path));token=$token}|ConvertTo-Json|Set-Content ../../tv-pair.json -Encoding utf8NoBOM
 @{pc=$PC;projector=$Projector}|ConvertTo-Json|Set-Content local.json -Encoding utf8NoBOM
}
if(!$SkipDepth){
 npm.cmd ci --prefix depth --ignore-scripts --no-audit --no-fund
 if($LASTEXITCODE){throw 'npm ci failed'}
 if(!(Test-Path depth/dynamic.onnx)){
  Invoke-WebRequest 'https://github.com/fabio-sim/Depth-Anything-ONNX/releases/download/v2.0.0/depth_anything_v2_vits_dynamic.onnx' -OutFile depth/dynamic.onnx
 }
 if((Get-FileHash depth/dynamic.onnx).Hash -ne '46c4e8eeda3a27f34701831b6a2ec7753d7b38779b215acb5633424703deed8f'){throw 'Model checksum mismatch'}
}
node update.cjs --test
if($LASTEXITCODE){throw 'Receiver test failed'}
Write-Host 'Keep tv-pair.json private. Import on TV via Menu > Remote. Start with node work/diagnostics/update.cjs --remote from the project root.'
