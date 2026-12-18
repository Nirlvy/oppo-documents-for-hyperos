param([string]$Sdk="$env:USERPROFILE\AppData\Local\Android\Sdk",[string]$Python="python.exe")
$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
$null=New-Item -Type Directory -Force tools
foreach($f in (Get-Content .\inputs.json -Raw|ConvertFrom-Json)){
  if((Get-FileHash -LiteralPath $f.path).Hash -ne $f.sha256){throw "Unexpected original or dependency: $($f.path)"}
}
if(!(Test-Path .\localport.p12)){
 $env:OVR_LOCAL_KEY_PASS=[Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(36))
 $env:OVR_LOCAL_KEY_PASS|ConvertTo-SecureString -AsPlainText -Force|ConvertFrom-SecureString|Set-Content .\localport.dat
 keytool -genkeypair -keystore localport.p12 -alias localport -keyalg RSA -keysize 3072 -validity 3650 -storepass:env OVR_LOCAL_KEY_PASS -dname 'CN=OVR Personal Rebuild'
 if($LASTEXITCODE){throw "Signing key"}
}
& .\ports\Build.ps1 -n o -Sdk $Sdk -Python $Python
