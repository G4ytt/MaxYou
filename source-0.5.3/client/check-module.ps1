$ErrorActionPreference = 'Stop'
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if (-not $sdk) { throw 'Set ANDROID_HOME or ANDROID_SDK_ROOT.' }
$android = Join-Path $sdk 'platforms/android-36/android.jar'
if (-not (Test-Path -LiteralPath $android -PathType Leaf)) { throw 'Android SDK Platform 36 is required.' }
$out = Join-Path $PSScriptRoot ('out/run-' + [Guid]::NewGuid().ToString('N'))
[void](New-Item -ItemType Directory -Path $out -Force)
$java = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src/main/java/dev/g4ytt/maxyou/preview') -Filter '*.java' -File | ForEach-Object FullName)
& javac -J-XX:-UsePerfData -encoding UTF-8 -source 8 -target 8 -classpath $android -d $out @java
if ($LASTEXITCODE) { throw 'Java compilation failed.' }
$cp = $out + [IO.Path]::PathSeparator + $android
$testDir = Join-Path $out 'test-classes'
[void](New-Item -ItemType Directory -Path $testDir)
$testSources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'tests') -Filter '*.java' -File | ForEach-Object FullName)
& javac -J-XX:-UsePerfData -encoding UTF-8 -source 8 -target 8 -classpath $cp -d $testDir @testSources
if ($LASTEXITCODE) { throw 'Test compilation failed.' }
$cp = $testDir + [IO.Path]::PathSeparator + $cp
foreach ($test in @('BadgeHandoffTest','BadgeSyncTest','ProfileStylePolicyTest','ProfileStyleStreamTest','UpdatePolicyTest','SettingsTransferTest','WallpaperPolicyTest','ArchiveGuardTest')) {
    & java -XX:-UsePerfData -classpath $cp "dev.g4ytt.maxyou.preview.$test"
    if ($LASTEXITCODE) { throw "Test failed: $test" }
}
