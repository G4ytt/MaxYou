# Windows PowerShell. Requires Git for Windows, JDK 17, Android Build Tools 36.0.0.
# Use an isolated directory. src is the unmodified snapshot, work contains Apktool output.
[CmdletBinding()]
param(
    [string]$Root = $PSScriptRoot,
    [string]$Sdk = $env:ANDROID_HOME,
    [switch]$PrepareOnly
)
$ErrorActionPreference = 'Stop'
$release = '26.34.1-1.5.3'
$commit = '1d0749f0012c745b8cd68aca8a97c4cd814324cc'
$tree = '20146cbcd7b139b954e44cb43ed268f6c02df96e'
$remote = 'https://github.com/WhiteMAX-Mod/whitemaxmod.git'
$jarUrl = 'https://github.com/iBotPeaches/Apktool/releases/download/v2.12.0/apktool_2.12.0.jar'
$jarHash = 'effb69dab2f93806cafc0d232f6be32c2551b8d51c67650f575e46c016908fdd'

function Invoke-SourceGit {
    & git.exe --git-dir=base.git -c core.autocrlf=false -c checkout.workers=1 @args
    if ($LASTEXITCODE) { throw "Git failed ($LASTEXITCODE): $args" }
}

# Git for Windows expects bare LF separators for fetch --stdin.
function Receive-SourceBlobs([string[]]$Ids) {
    $cmd = '--git-dir=base.git -c fetch.negotiationAlgorithm=noop fetch origin --quiet --no-tags --no-write-fetch-head --recurse-submodules=no --filter=blob:none --stdin'
    $info = [Diagnostics.ProcessStartInfo]::new((Get-Command git.exe).Source, $cmd)
    $info.WorkingDirectory = $Root
    $info.UseShellExecute = $false
    $info.RedirectStandardInput = $true
    $info.CreateNoWindow = $true
    $fetch = [Diagnostics.Process]::Start($info)
    try {
        $lf = [char]10
        $fetch.StandardInput.Write(($Ids -join $lf) + $lf)
        $fetch.StandardInput.Close()
        $fetch.WaitForExit()
        if ($fetch.ExitCode) { throw 'Git blob download failed. Re-run to resume.' }
    } finally {
        $fetch.Dispose()
    }
}

$oldTemp = $env:TEMP
$oldTmp = $env:TMP
New-Item -ItemType Directory -Force -Path $Root | Out-Null
$Root = (Resolve-Path -LiteralPath $Root).Path
Push-Location -LiteralPath $Root
try {
    foreach ($folder in 'tmp', 'tools', 'home', 'framework', 'out') {
        New-Item -ItemType Directory -Force -Path $folder | Out-Null
    }
    $env:TEMP = $env:TMP = Join-Path $Root 'tmp'
    $jar = Join-Path $Root 'tools\apktool_2.12.0.jar'
    if (-not (Test-Path -LiteralPath $jar)) {
        & curl.exe -fsSL --retry 3 --connect-timeout 20 --proto '=https' --proto-redir '=https' -o "$jar.part" $jarUrl
        if ($LASTEXITCODE -or (Get-FileHash -LiteralPath "$jar.part").Hash -ne $jarHash) {
            throw 'Apktool download or SHA-256 verification failed.'
        }
        Move-Item -LiteralPath "$jar.part" -Destination $jar
    }
    if ((Get-FileHash -LiteralPath $jar).Hash -ne $jarHash) { throw 'Unexpected Apktool SHA-256.' }

    if (-not (Test-Path -LiteralPath 'base.git')) {
        & git.exe init --quiet --bare base.git
        if ($LASTEXITCODE) { throw 'Cannot initialize source cache.' }
        Invoke-SourceGit remote add origin $remote
        Invoke-SourceGit config remote.origin.promisor true
        Invoke-SourceGit config remote.origin.partialclonefilter blob:none
    }
    if ((Invoke-SourceGit remote get-url origin) -cne $remote) { throw 'Wrong source cache origin.' }
    & git.exe --git-dir=base.git rev-parse --quiet --verify "$commit^{commit}" | Out-Null
    if ($LASTEXITCODE) {
        Invoke-SourceGit fetch --quiet --no-tags --depth=1 --filter=blob:none origin $commit
    }
    if ((Invoke-SourceGit rev-parse --verify "$($commit):$release") -cne $tree) {
        throw 'Pinned release tree mismatch.'
    }
    $missing = @(Invoke-SourceGit rev-list --objects --no-object-names --missing=print $tree |
        Where-Object { $_ -match '^\?[0-9a-f]{40}$' } | ForEach-Object { $_.Substring(1) })
    for ($i = 0; $i -lt $missing.Count; $i += 3500) {
        $end = [Math]::Min($i + 3499, $missing.Count - 1)
        Write-Host "Downloading WhiteMAX blobs $($i+1)-$($end+1) of $($missing.Count)"
        Receive-SourceBlobs -Ids $missing[$i..$end]
    }

    # A detached bare object cache keeps the outer repository and Git index untouched.
    Invoke-SourceGit --work-tree=. read-tree $tree
    $directories = @('src')
    if (-not $PrepareOnly) { $directories += 'work' }
    foreach ($directory in $directories) {
        if (-not (Test-Path -LiteralPath $directory)) {
            New-Item -ItemType Directory -Path $directory | Out-Null
            Invoke-SourceGit "--work-tree=$directory" restore "--source=$tree" --worktree '--' .
        }
        Invoke-SourceGit "--work-tree=$directory" diff --quiet $tree '--'
        $filters = @()
        if ($directory -eq 'work') { $filters = @('--exclude=/build/') }
        if (Invoke-SourceGit "--work-tree=$directory" ls-files --others @filters) {
            throw "Unexpected files in $directory. Use an empty, isolated -Root."
        }
        Write-Host "Verified $directory against Git tree $tree"
    }
    if ($PrepareOnly) { return }

    if (-not $Sdk) { throw 'Set ANDROID_HOME or pass -Sdk.' }
    $bt = Join-Path $Sdk 'build-tools\36.0.0'
    $apk = Join-Path $Root "out\WhiteMAX-$release-unsigned.apk"
    $raw = Join-Path $Root 'out\raw.apk'
    & java.exe "-Duser.home=$Root\home" "-Djava.io.tmpdir=$Root\tmp" '-Dfile.encoding=UTF-8' -Xmx4g -jar $jar b -f -j 4 -p "$Root\framework" -o $raw "$Root\work" |
        Tee-Object -FilePath 'build.log' | Out-Host
    if ($LASTEXITCODE) { throw 'Apktool build failed.' }
    & "$bt\zipalign.exe" -f -P 16 4 $raw $apk
    if ($LASTEXITCODE) { throw 'zipalign failed.' }
    & "$bt\zipalign.exe" -c -P 16 4 $apk
    if ($LASTEXITCODE) { throw 'APK alignment check failed.' }
    $badging = & "$bt\aapt2.exe" dump badging $apk
    if ($LASTEXITCODE) { throw 'aapt2 dump badging failed.' }
    $badging | Set-Content -Encoding UTF8 -LiteralPath 'badging.log'
    if ($badging[0] -notlike "package: name='ru.oneme.app' versionCode='6856' versionName='26.34.1'*compileSdkVersion='37'*" -or
        $badging -notcontains "minSdkVersion:'26'" -or $badging -notcontains "targetSdkVersion:'37'" -or
        $badging -notcontains "application-label:'WhiteMAX'") { throw 'Unexpected base APK metadata.' }
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::OpenRead($apk)
    try {
        foreach ($entry in 'AndroidManifest.xml', 'resources.arsc', 'classes.dex', 'classes2.dex', 'classes3.dex') {
            if ($zip.GetEntry($entry).Length -lt 1) { throw "Missing or empty file in APK: $entry" }
        }
        $libs = @($zip.Entries | Where-Object { $_.FullName -match '^lib/[^/]+/[^/]+\.so$' })
        foreach ($abi in 'arm64-v8a', 'armeabi-v7a', 'x86', 'x86_64') {
            if (@($libs | Where-Object { $_.FullName -like "lib/$abi/*" }).Count -ne 17) {
                throw "Wrong native library count for $abi"
            }
        }
        if ($libs | Where-Object { $_.CompressedLength -ne $_.Length }) { throw 'Compressed native library.' }
    } finally {
        $zip.Dispose()
    }
    Write-Output $apk
    Get-FileHash -LiteralPath $apk -Algorithm SHA256
} finally {
    Pop-Location
    $env:TEMP = $oldTemp
    $env:TMP = $oldTmp
}
