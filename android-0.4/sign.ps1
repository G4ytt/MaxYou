# Shared signing path for opt-in APK signing and instrumentation builds.
function Assert-MaxYouSigning {
    foreach ($name in 'MAXYOU_KEYSTORE','MAXYOU_KEY_ALIAS','MAXYOU_STORE_PASSWORD','MAXYOU_KEY_PASSWORD') {
        if (-not [Environment]::GetEnvironmentVariable($name)) { throw "Set $name before signing." }
    }
    if (-not (Test-Path -LiteralPath $env:MAXYOU_KEYSTORE -PathType Leaf)) { throw 'Keystore not found.' }
}
function Invoke-MaxYouSigning([string]$Tools, [string]$Source, [string]$OutputFile) {
    Assert-MaxYouSigning
    $signer = Join-Path $Tools 'lib\apksigner.jar'
    & java.exe -jar $signer sign --ks $env:MAXYOU_KEYSTORE --ks-key-alias $env:MAXYOU_KEY_ALIAS `
        --ks-pass env:MAXYOU_STORE_PASSWORD --key-pass env:MAXYOU_KEY_PASSWORD --out $OutputFile $Source
    if ($LASTEXITCODE) { throw 'Signing failed.' }
    & java.exe -jar $signer verify --verbose $OutputFile
    if ($LASTEXITCODE) { throw 'Signature verification failed.' }
}
