param(
 [string]$Tools=$env:ANDROID_BUILD_TOOLS,
 [string]$Platform=$env:ANDROID_JAR,
 [string]$Jdk=$env:JAVA_HOME,
 [string]$KeyStore=$env:TV_KEYSTORE,
 [string]$PasswordFile=$env:TV_PASSWORD_FILE
)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
function Check-Build { if($LASTEXITCODE){throw "Build failed $LASTEXITCODE"} }
$dir=Join-Path $PWD ('build/'+[guid]::NewGuid().ToString())
New-Item -ItemType Directory -Force -Path "$dir/classes","$dir/dex","outputs"|Out-Null
$java="$Jdk/bin/java.exe"
$sources=Get-ChildItem work/tv/*.java | Select-Object -ExpandProperty FullName
& "$Jdk/bin/javac.exe" -J-XX:-UsePerfData -encoding UTF-8 --release 8 -cp $Platform -d "$dir/classes" $sources
Check-Build
& "$Jdk/bin/jar.exe" -J-XX:-UsePerfData cf "$dir/program.jar" -C "$dir/classes" .
Check-Build
& $java -XX:-UsePerfData -cp "$Tools/lib/d8.jar" com.android.tools.r8.D8 --min-api 26 --lib $Platform --output "$dir/dex" "$dir/program.jar"
Check-Build
& "$Tools/aapt2.exe" compile --dir work/tv/res -o "$dir/res.zip"
Check-Build
& "$Tools/aapt2.exe" link -I $Platform --manifest work/tv/AndroidManifest.xml -A work/tv/assets -o "$dir/unsigned.apk" "$dir/res.zip"
Check-Build
& "$Jdk/bin/jar.exe" -J-XX:-UsePerfData uf "$dir/unsigned.apk" -C "$dir/dex" classes.dex
Check-Build
& "$Tools/zipalign.exe" -f 4 "$dir/unsigned.apk" "$dir/aligned.apk"
Check-Build
[xml]$xml=Get-Content work/tv/AndroidManifest.xml -Raw
$name="GugelGPT-TV-$($xml.manifest.versionName).apk"
$dest="outputs/$name"
& $java -XX:-UsePerfData -jar "$Tools/lib/apksigner.jar" sign --ks $KeyStore --ks-pass "file:$PasswordFile" --v4-signing-enabled false --out $dest "$dir/aligned.apk"
Check-Build
& $java -XX:-UsePerfData -jar "$Tools/lib/apksigner.jar" verify --verbose $dest
Check-Build
@{code=[int]$xml.manifest.versionCode;name=$name;sha256=(Get-FileHash $dest).Hash.ToLowerInvariant()}|ConvertTo-Json|Set-Content work/diagnostics/release.json -Encoding utf8NoBOM
Get-Content work/diagnostics/release.json
