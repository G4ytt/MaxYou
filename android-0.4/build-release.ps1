[CmdletBinding()]
param(
    [string]$Root = (Split-Path -Parent $PSScriptRoot),
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$Destination,
    [switch]$OnlyOptions,
    [switch]$Sign
)
$ErrorActionPreference = 'Stop'
if (-not $Sdk) { throw 'Set ANDROID_HOME or pass -Sdk.' }
$Root = (Resolve-Path -LiteralPath $Root).Path
$Sdk = (Resolve-Path -LiteralPath $Sdk).Path
if ($Sign) {
    . "$PSScriptRoot\sign.ps1"
    Assert-MaxYouSigning
}
$kit=$PSScriptRoot
$wk=Join-Path $Root 'build\whitelab\release'
$base=Join-Path $Root 'build\whitebase'
$src=Join-Path $Root 'client\composeApp\src\androidMain\res'
$bt=Join-Path $Sdk 'build-tools\36.0.0'
$androidJar=Join-Path $Sdk 'platforms\android-36\android.jar'
$package='dev.g4ytt.maxyou'
$label='MaxYou'
if (-not $Destination) { $Destination = Join-Path $wk 'out' }
$name = if ($Sign) { 'MaxYou-0.4.0.apk' } else { 'MaxYou-0.4.0-unsigned.apk' }
New-Item -ItemType Directory -Force -Path $Destination | Out-Null
$apk=Join-Path $Destination $name
$classes=Join-Path $wk ('classes-'+[Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $classes | Out-Null
foreach($dir in 'classes','dex','home','tmp','framework'){
    New-Item -ItemType Directory -Force -Path "$wk\$dir" | Out-Null
}
$env:TMP="$wk\tmp"
$env:TEMP=$env:TMP
$env:JAVA_TOOL_OPTIONS = "-Duser.home=`"$wk\home`" -Djava.io.tmpdir=`"$wk\tmp`""
$env:PYTHONDONTWRITEBYTECODE='1'
$env:PYTHONUTF8='1'
$env:ANDROID_USER_HOME="$wk\home\.android"
$env:ANDROID_HOME=$Sdk
if(-not $OnlyOptions){
    if(-not (Test-Path -LiteralPath "$base\src\apktool.yml")){
        & "$kit\build-whitebase.ps1" -Root $base -Sdk $Sdk -PrepareOnly
    }
    if((Get-FileHash -LiteralPath "$base\tools\apktool_2.12.0.jar").Hash -ne 'effb69dab2f93806cafc0d232f6be32c2551b8d51c67650f575e46c016908fdd'){throw 'Check Apktool'}
python "$kit\prepare_release.py" "$base\src" "$wk\project" "$src\drawable"
if($LASTEXITCODE){throw 'overlay'}
& java.exe '-Dfile.encoding=UTF-8' -Xmx3G -jar "$base\tools\apktool_2.12.0.jar" b -j 4 -p "$wk\framework" -o "$wk\resources-and-client.apk" "$wk\project" *> "$wk\build.log"
if($LASTEXITCODE){Get-Content "$wk\build.log" -Tail 10;throw 'Apktool failed'}
Get-Content "$wk\build.log" -Tail 2
}
& javac.exe -encoding UTF-8 -source 8 -target 8 -classpath $androidJar -d $classes "$kit\SettingsActivity.java" "$kit\DeletedMessages.java" "$kit\Privacy.java"
if($LASTEXITCODE){throw 'Java compilation failed'}
& jar.exe cf "$wk\ui.jar" -C $classes .
if($LASTEXITCODE){throw 'JAR creation failed'}
& java.exe -cp "$bt\lib\d8.jar" com.android.tools.r8.D8 --min-api 26 --lib $androidJar --output "$wk\dex" "$wk\ui.jar"
if($LASTEXITCODE){throw 'D8 failed'}
& python "$kit\package_release.py" "$wk"
if($LASTEXITCODE){throw 'APK checks failed'}
& "$bt\zipalign.exe" -f -P 16 4 "$wk\complete-raw.apk" "$wk\aligned.apk"
if($LASTEXITCODE){throw 'zipalign failed'}
$outputApk = "$wk\aligned.apk"
if ($Sign) {
    Invoke-MaxYouSigning $bt $outputApk "$wk\signed.apk"
    $outputApk = "$wk\signed.apk"
}
& "$bt\zipalign.exe" -c -P 16 4 $outputApk
if ($LASTEXITCODE) { throw 'Alignment verification failed' }
$meta = & "$bt\aapt2.exe" dump badging $outputApk
if($LASTEXITCODE -or $meta[0] -notlike "package: name='$package' versionCode='6857' versionName='0.4.0'*" -or $meta -notcontains "application-label:'$label'"){
    $meta | Select-String '^package:|^application-label:'
    throw 'Release metadata mismatch'
}
$meta | Select-String '^package:|^application-label:|^launchable-activity:|^minSdkVersion:|^targetSdkVersion:'
Copy-Item -Force -LiteralPath $outputApk -Destination $apk
$sha = (Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash.ToLowerInvariant()
"$sha  $name" | Set-Content -LiteralPath "$Destination\SHA256SUMS" -Encoding ascii
Write-Output $apk
