param(
    [Parameter(Mandatory = $true)][string]$KotlinVersion,
    [switch]$AllowUntested
)
$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path $PSScriptRoot -Parent
$baseline = Join-Path $repoRoot 'build/prototype-consumer-artifacts'
$artifacts = Join-Path $repoRoot "build/prototype-consumer-artifacts-$KotlinVersion"
if (-not (Test-Path -LiteralPath (Join-Path $baseline 'api-jvm.jar'))) { throw 'Run verify-artifact-consumer.ps1 first.' }
$artifactVersion = "1.0-prototype-kotlin-$KotlinVersion"
$compilerArguments = @("-PprototypeArtifacts=$artifacts", "-Pprototype.kotlinVersion=$KotlinVersion")
if ($AllowUntested) {
    $compilerArguments += @('-Pkproxyable.prototype.allowUntestedKotlin=true', "-Pkproxyable.prototype.compilerArtifactVersion=$artifactVersion")
}
New-Item -ItemType Directory -Path $artifacts -Force | Out-Null
Push-Location $repoRoot
try {
    # Compile with the actual matching Kotlin frontend/backend as well as its compiler API.
    & .\gradlew.bat -p prototype/compiler-variants "-Pprototype.compilerBaseline=$KotlinVersion" jar --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Compiler variant build failed for $KotlinVersion" }
    $repositoryArtifact = Join-Path $artifacts "repository/io/github/elianfabian/kproxyable/prototype/compiler-plugin/$artifactVersion"
    New-Item -ItemType Directory -Path $repositoryArtifact -Force | Out-Null
    $jar = "prototype/compiler-variants/build/libs/compiler-plugin-$artifactVersion.jar"
    Copy-Item -LiteralPath $jar -Destination (Join-Path $repositoryArtifact "compiler-plugin-$artifactVersion.jar") -Force
    "<project><modelVersion>4.0.0</modelVersion><groupId>io.github.elianfabian.kproxyable.prototype</groupId><artifactId>compiler-plugin</artifactId><version>$artifactVersion</version></project>" |
        Set-Content -LiteralPath (Join-Path $repositoryArtifact "compiler-plugin-$artifactVersion.pom") -Encoding utf8
    foreach ($module in 'api', 'runtime') {
        foreach ($target in 'jvm', 'js', 'wasmJs', 'mingwX64') {
            $extension = if ($target -eq 'jvm') { 'jar' } else { 'klib' }
            $name = "$module-$target.$extension"
            Copy-Item -LiteralPath (Join-Path $baseline $name) -Destination (Join-Path $artifacts $name) -Force
        }
    }
    $firstBridgeName = $null
    foreach ($revision in 'v1', 'v2') {
        & .\gradlew.bat -p prototype/wrapper-library @compilerArguments "-PwrapperRevision=$revision" jvmJar jsJar wasmJsJar compileKotlinMingwX64 --console=plain
        if ($LASTEXITCODE -ne 0) { throw "Wrapper producer failed for Kotlin $KotlinVersion / $revision" }
        foreach ($target in 'jvm', 'js', 'wasmJs', 'mingwX64') {
            $extension = if ($target -eq 'jvm') { 'jar' } else { 'klib' }
            $suffix = if ($target -eq 'wasmJs') { 'wasm-js' } else { $target }
            $destination = Join-Path $artifacts "wrapper-$target.$extension"
            if ($target -eq 'mingwX64') {
                # Kotlin 2.1+ emits an unpacked KLIB here. A packed 2.0 output may
                # still exist alongside it, so never select that stale file.
                $source = 'prototype/wrapper-library/build/classes/kotlin/mingwX64/main/klib/KProxyableWrapperLibrary'
                $manifest = Get-Content (Join-Path $source 'default/manifest') -Raw
                if ($manifest -notmatch ('(?m)^compiler_version=' + [regex]::Escape($KotlinVersion) + '\s*$')) {
                    throw "Unexpected producer compiler in Native KLIB: $manifest"
                }
                $archive = Join-Path $artifacts 'wrapper-mingwX64.zip'
                Compress-Archive -Path (Join-Path $source '*') -DestinationPath $archive -Force
                Move-Item -LiteralPath $archive -Destination $destination -Force
            } else {
                $source = "prototype/wrapper-library/build/libs/KProxyableWrapperLibrary-$suffix.$extension"
                Copy-Item -LiteralPath $source -Destination $destination -Force
            }
        }
        & .\gradlew.bat -p prototype/consumer @compilerArguments jvmTest jsNodeTest wasmJsNodeTest mingwX64Test --continue --console=plain
        if ($LASTEXITCODE -ne 0) { throw "Consumer tests failed for Kotlin $KotlinVersion / $revision" }
        foreach ($target in 'jvmTest', 'jsNodeTest', 'wasmJsNodeTest', 'mingwX64Test') {
            $report = "prototype/consumer/build/test-results/$target/TEST-consumer.ArtifactExternalWrapperTest.xml"
            if (-not (Select-String -LiteralPath $report -SimpleMatch "KPROXY_WRAPPER_REVISION:$revision")) {
                throw "Stale wrapper for Kotlin $KotlinVersion / $target / $revision"
            }
            $results = Join-Path $artifacts "results/$revision/$target"
            New-Item -ItemType Directory -Path $results -Force | Out-Null
            foreach ($xmlReport in (Get-ChildItem "prototype/consumer/build/test-results/$target" -Filter 'TEST-*.xml')) {
                [xml]$xml = Get-Content -LiteralPath $xmlReport.FullName -Raw
                if ([int]$xml.testsuite.failures -ne 0 -or [int]$xml.testsuite.errors -ne 0 -or [int]$xml.testsuite.skipped -ne 0) {
                    throw "Failed or skipped tests in $($xmlReport.FullName)"
                }
                Copy-Item -LiteralPath $xmlReport.FullName -Destination $results -Force
            }
        }
        $reportText = Get-Content 'prototype/consumer/build/test-results/jvmTest/TEST-consumer.ArtifactProtocolTest.xml' -Raw
        $match = [regex]::Match($reportText, 'KPROXY_BRIDGE_NAME:(__kproxy_v1_[A-Za-z0-9_]+_[0-9a-f]{64})')
        if (-not $match.Success) { throw 'Missing bridge protocol observation.' }
        if ($revision -eq 'v1') { $firstBridgeName = $match.Groups[1].Value }
        elseif ($match.Groups[1].Value -cne $firstBridgeName) { throw 'Bridge identity changed after body/parameter-name edit.' }
        Write-Output "Verified Kotlin $KotlinVersion / $revision in four artifact consumer targets."
    }
}
finally { Pop-Location }
