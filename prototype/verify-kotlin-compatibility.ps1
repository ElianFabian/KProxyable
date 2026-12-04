param([string[]] $Versions = @('2.0.0', '2.0.21', '2.1.21', '2.2.21', '2.3.21', '2.4.21'))
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
$repoRoot = Split-Path $PSScriptRoot -Parent
$artifacts = Join-Path $repoRoot 'build/prototype-consumer-artifacts'
$consumer = Join-Path $PSScriptRoot 'consumer'
if (-not (Test-Path -LiteralPath (Join-Path $artifacts 'wrapper-jvm.jar'))) { throw 'Run verify-artifact-consumer.ps1 first.' }
$results = @()
Push-Location $repoRoot
try {
    foreach ($version in $Versions) {
        $log = Join-Path $repoRoot "build/prototype-kotlin-$version-jvm.log"
        & .\gradlew.bat -p $consumer "-PprototypeArtifacts=$artifacts" "-Pprototype.kotlinVersion=$version" '-Pkproxyable.prototype.allowUntestedKotlin=true' '-Pkproxyable.prototype.compilerArtifactVersion=1.0-prototype' jvmTest --console=plain *> $log
        $passed = $LASTEXITCODE -eq 0
        $cause = ''
        if (-not $passed) {
            $cause = (Select-String -LiteralPath $log -Pattern 'NoSuchMethodError|AbstractMethodError|NoClassDefFoundError' | Select-Object -First 1).Line
            if (-not $cause) { $cause = (Select-String -LiteralPath $log -Pattern '^e:|not compatible|not supported' | Select-Object -First 1).Line }
        }
        $results += [pscustomobject]@{ Kotlin = $version; JvmPassed = $passed; Cause = $cause; Log = $log }
        Write-Output "Kotlin $version JVM: $passed"
    }
    $results | ConvertTo-Json | Set-Content (Join-Path $repoRoot 'build/prototype-kotlin-compatibility.json') -Encoding utf8
    if ($results.JvmPassed -contains $false) { throw 'Some compiler compatibility probes failed; see build/prototype-kotlin-compatibility.json.' }
}
finally {
    try {
        if ($results.Count -gt 0 -and ($Versions | Where-Object { $_ -ne '2.0.21' })) {
            $restoreLog = Join-Path $repoRoot 'build/prototype-compatibility-baseline-restore.log'
            & .\gradlew.bat -p $consumer "-PprototypeArtifacts=$artifacts" '-Pprototype.kotlinVersion=2.0.21' jvmTest --console=plain *> $restoreLog
            if ($LASTEXITCODE -ne 0) { throw "Could not restore the supported consumer baseline; see $restoreLog" }
        }
    }
    finally { Pop-Location }
}
$global:LASTEXITCODE = 0
