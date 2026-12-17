param(
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$Jdk,
    [string[]]$Tasks = @(':composeApp:assembleDebug')
)

$ErrorActionPreference = 'Stop'
$out = Join-Path $PSScriptRoot 'build'
$client = Join-Path $PSScriptRoot 'client'
$tempDir = Join-Path $out 'tmp'
$localHome = Join-Path $out 'home'
foreach ($directory in @($tempDir, $localHome)) {
    New-Item -ItemType Directory -Force -Path $directory | Out-Null
}
if (-not $Sdk -or -not (Test-Path -LiteralPath (Join-Path $Sdk 'platforms\android-36\android.jar'))) {
    throw 'Install Android SDK Platform 36 and set ANDROID_HOME or pass -Sdk.'
}
if (-not $Jdk) {
    $compiler = Get-Command javac.exe -ErrorAction SilentlyContinue
    $pathJdk = if ($compiler) { Split-Path -Parent (Split-Path -Parent $compiler.Source) }
    $Jdk = @($env:JAVA_HOME_17_X64, $env:JAVA_HOME, $pathJdk) | Where-Object {
        $_ -and (Test-Path -LiteralPath (Join-Path $_ 'release')) -and
        (Select-String -Quiet -LiteralPath (Join-Path $_ 'release') -Pattern '^JAVA_VERSION="17[."]')
    } | Select-Object -First 1
}
if (-not $Jdk -or -not (Test-Path -LiteralPath (Join-Path $Jdk 'bin\javac.exe'))) {
    throw 'Install JDK 17 and set JAVA_HOME or pass -Jdk.'
}
$Jdk = (Resolve-Path -LiteralPath $Jdk).Path
$Sdk = (Resolve-Path -LiteralPath $Sdk).Path

$variables = @{
    JAVA_HOME = $Jdk
    ANDROID_HOME = $Sdk
    ANDROID_USER_HOME = (Join-Path $localHome '.android')
    GRADLE_USER_HOME = (Join-Path $out 'gradle-home')
    TMP = $tempDir
    TEMP = $tempDir
    JAVA_TOOL_OPTIONS = "-Djava.io.tmpdir=`"$tempDir`" -Duser.home=`"$localHome`""
}
$original = @{}
Push-Location $client
try {
    foreach ($key in $variables.Keys) {
        $original[$key] = [Environment]::GetEnvironmentVariable($key)
        [Environment]::SetEnvironmentVariable($key, $variables[$key])
    }
    & (Join-Path $client 'gradlew.bat') --console=plain --max-workers=6 @Tasks
    if ($LASTEXITCODE) { throw 'Gradle failed.' }
    if ($Tasks -contains ':composeApp:assembleDebug') {
        $apk = Join-Path $client 'composeApp\build\outputs\apk\debug\composeApp-debug.apk'
        & (Join-Path $Jdk 'bin\java.exe') -jar (Join-Path $Sdk 'build-tools\35.0.0\lib\apksigner.jar') verify $apk
        if ($LASTEXITCODE) { throw 'APK verification failed.' }
        Copy-Item -LiteralPath $apk -Destination (Join-Path $out 'MaxYou.apk') -Force
        Write-Output (Join-Path $out 'MaxYou.apk')
    }
} finally {
    Pop-Location
    foreach ($key in $original.Keys) {
        [Environment]::SetEnvironmentVariable($key, $original[$key])
    }
}
