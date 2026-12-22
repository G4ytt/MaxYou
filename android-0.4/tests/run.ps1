[CmdletBinding()]
param(
    [string]$Root = (Split-Path -Parent (Split-Path -Parent $PSScriptRoot)),
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$Serial = 'emulator-5554',
    [string]$AvdName = 'MaxYouWhiteTest',
    [int]$AdbPort = 5037
)
$ErrorActionPreference = 'Stop'
if (-not $Sdk) { throw 'Set ANDROID_HOME or pass -Sdk.' }
. "$PSScriptRoot\..\sign.ps1"
Assert-MaxYouSigning
$kit=Split-Path -Parent $PSScriptRoot
$wk=Join-Path $Root 'build\whitelab'
$bt=Join-Path $Sdk 'build-tools\36.0.0'
$adb=Join-Path $Sdk 'platform-tools\adb.exe'
foreach ($folder in 'tmp','home') {
    New-Item -ItemType Directory -Force -Path "$wk\$folder" | Out-Null
}
$env:TMP="$wk\tmp"
$env:TEMP=$env:TMP
$env:JAVA_TOOL_OPTIONS = "-Duser.home=`"$wk\home`" -Djava.io.tmpdir=`"$wk\tmp`""
$env:ANDROID_USER_HOME="$wk\home\.android"
$env:PYTHONDONTWRITEBYTECODE='1'
function Invoke-MaxYouAdb { & $adb -P $AdbPort -s $Serial @args }
$lab=Join-Path $wk ('checks\'+[Guid]::NewGuid().ToString('N'))
foreach($folder in 'classes','dex'){
    New-Item -ItemType Directory -Force -Path "$lab\$folder" | Out-Null
}
if((Invoke-MaxYouAdb emu avd name | Select-Object -First 1).Trim() -ne $AvdName -or (Invoke-MaxYouAdb shell settings get global airplane_mode_on).Trim() -ne '1'){throw 'Not offline test AVD'}
$ErrorActionPreference='Stop'
$android="$sdk\platforms\android-36\android.jar"
& javac.exe -encoding UTF-8 -source 8 -target 8 -classpath $android -d "$lab\classes" "$kit\DeletedMessages.java" "$kit\Privacy.java" "$kit\tests\ArchiveTest.java"
if ($LASTEXITCODE){throw 'javac'}
& jar.exe cf "$lab\test.jar" -C "$lab\classes" .
& java.exe -cp "$bt\lib\d8.jar" com.android.tools.r8.D8 --min-api 26 --lib $android --output "$lab\dex" "$lab\test.jar"
if($LASTEXITCODE){throw 'd8'}
& "$bt\aapt2.exe" link -I $android --manifest "$kit\tests\AndroidManifest.xml" -o "$lab\raw.apk"
if ($LASTEXITCODE){throw 'aapt'}
& python -c "import sys,zipfile;z=zipfile.ZipFile(sys.argv[1],'a');z.write(sys.argv[2],'classes.dex',compress_type=zipfile.ZIP_DEFLATED);z.close()" "$lab\raw.apk" "$lab\dex\classes.dex"
if ($LASTEXITCODE) { throw 'DEX packaging failed.' }
& "$bt\zipalign.exe" -f 4 "$lab\raw.apk" "$lab\aligned.apk"
if ($LASTEXITCODE) { throw 'Alignment failed.' }
Invoke-MaxYouSigning $bt "$lab\aligned.apk" "$lab\check.apk"
Invoke-MaxYouAdb install -r -t "$lab\check.apk"
if ($LASTEXITCODE){throw 'Installation failed'}
$result = Invoke-MaxYouAdb shell am instrument -w dev.g4ytt.maxyou.sandbox/.ArchiveTest
$result
if(-not ($result -match 'INSTRUMENTATION_RESULT: result=PASS:')){throw 'Archive test failed'}
