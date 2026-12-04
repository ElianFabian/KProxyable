param([string]$KotlinVersion = '2.2.10')
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
$repoRoot = Split-Path $PSScriptRoot -Parent
$artifacts = Join-Path $repoRoot 'build/prototype-consumer-artifacts'
$consumer = Join-Path $PSScriptRoot 'consumer'
$log = Join-Path $repoRoot 'build/prototype-version-guard.log'
Push-Location $repoRoot
try {
    & .\gradlew.bat -p $consumer "-PprototypeArtifacts=$artifacts" "-Pprototype.kotlinVersion=$KotlinVersion" jvmTest --console=plain *> $log
    if ($LASTEXITCODE -eq 0) { throw 'Expected the unvalidated compiler version to be rejected.' }
    if (-not (Select-String -LiteralPath $log -SimpleMatch "Kotlin $KotlinVersion is not supported by this compiler artifact; supported:")) { throw 'Missing version guard diagnostic.' }
    if (Select-String -LiteralPath $log -Pattern 'AbstractMethodError|NoSuchMethodError|Internal compiler error') { throw 'Version guard did not prevent an ABI crash.' }
    Write-Output 'Unsupported Kotlin version rejected before compiler plugin loading.'
}
finally { Pop-Location }
$global:LASTEXITCODE = 0
