$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
$repoRoot = Split-Path $PSScriptRoot -Parent
$artifacts = Join-Path $repoRoot 'build/prototype-consumer-artifacts'
$consumer = Join-Path $PSScriptRoot 'consumer'
$log = Join-Path $repoRoot 'build/prototype-missing-plugin.log'
Push-Location $repoRoot
try {
    & .\gradlew.bat -p $consumer "-PprototypeArtifacts=$artifacts" '-Pkproxyable.prototype.disablePlugin=true' :compileTestKotlinJvm --console=plain *> $log
    if ($LASTEXITCODE -eq 0) { throw 'Expected compilation to fail without the compiler plugin.' }
    if (-not (Select-String -LiteralPath $log -SimpleMatch 'KProxyable proxy creation requires the io.github.elianfabian.kproxyable.prototype Gradle plugin')) { throw 'Missing compiler-plugin requirement diagnostic.' }
    if (Select-String -LiteralPath $log -Pattern 'Internal compiler error|Backend Internal error') { throw 'Missing plugin caused a backend crash.' }
    Write-Output 'Missing compiler plugin rejected by the frontend opt-in requirement.'
}
finally { Pop-Location }
$global:LASTEXITCODE = 0
