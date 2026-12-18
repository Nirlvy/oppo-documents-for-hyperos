param([string]$n='o',[string]$Sdk="$env:USERPROFILE\AppData\Local\Android\Sdk",[string]$Python="$env:USERPROFILE\.cache\codex-runtimes\codex-primary-runtime\dependencies\python\python.exe")
$ErrorActionPreference='Stop'
$bt="$Sdk\build-tools\35.0.0"; $jar="$Sdk\platforms\android-35\android.jar"
$work=Split-Path $PSScriptRoot -Parent
$env:OVR_LOCAL_KEY_PASS=ConvertFrom-SecureString (Get-Content "$work\localport.dat"|ConvertTo-SecureString) -AsPlainText
$build=Join-Path $work ('test-'+$n+'-'+[guid]::NewGuid().ToString().Substring(0,6))
$null=New-Item -Type Directory "$build\cls"
$javafiles=@(Get-ChildItem "$PSScriptRoot\$n" -Recurse -Filter *.java|ForEach-Object FullName)
$classpath=$jar
if($n -eq "o"){
 & $Python "$PSScriptRoot\box.py" "$build\box.jar"
 if($LASTEXITCODE){throw 'PDF library'}
 $classpath="$jar;$build\box.jar"
}
& javac -encoding UTF-8 --release 8 -Xlint:-options -classpath $classpath -d "$build\cls" @javafiles
if($LASTEXITCODE){throw 'javac'}
$cls=@(Get-ChildItem "$build\cls" -Recurse -Filter *.class|ForEach-Object FullName)
if($n -eq "o"){$cls+="$build\box.jar"}
& java -cp "$bt\lib\d8.jar" com.android.tools.r8.D8 --min-api 30 --lib $jar --output $build @cls
if($LASTEXITCODE){throw 'D8'}
if($n -eq "o"){
 $cp="$work\tools\dexlib.jar;$work\tools\guava.jar"
 & javac -encoding UTF-8 -cp $cp -d $build "$PSScriptRoot\OppoPatch.java"
 if($LASTEXITCODE){throw "OPPO compile"}
 $profileArgs=@()
 if(Test-Path "$work\input\ci.properties"){$profileArgs+=("$work\input\ci.properties")}
 & java -Xmx4g -cp "$cp;$build" OppoPatch "$work\input\o.apk" $build @profileArgs
 if($LASTEXITCODE){throw "OPPO routing"}
}
& $Python "$PSScriptRoot\add.py" "$work\input\$n.apk" "$build\unsigned.apk" "$build\classes.dex"
if($LASTEXITCODE){throw 'archive'}
& "$bt\zipalign.exe" -f -P 16 4 "$build\unsigned.apk" "$build\aligned.apk"
if($LASTEXITCODE){throw 'align'}
& java -jar "$bt\lib\apksigner.jar" sign --ks "$work\localport.p12" --ks-pass env:OVR_LOCAL_KEY_PASS --v4-signing-enabled false --out "$build\port.apk" "$build\aligned.apk"
if($LASTEXITCODE){throw 'sign'}
& java -jar "$bt\lib\apksigner.jar" verify --print-certs "$build\port.apk" |Select-Object -First 2
if($LASTEXITCODE){throw 'signature'}
Copy-Item -LiteralPath "$build\port.apk" -Destination "$work\port-$n.apk" -Force
Write-Host "Ready $n $build"

