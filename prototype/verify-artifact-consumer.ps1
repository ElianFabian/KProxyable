$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path $PSScriptRoot -Parent
$artifacts = Join-Path $repoRoot 'build/prototype-consumer-artifacts'
$consumer = Join-Path $PSScriptRoot 'consumer'
New-Item -ItemType Directory -Path $artifacts -Force | Out-Null
Push-Location $repoRoot
try {
    & .\gradlew.bat '-Pkproxyable.prototype=true' :prototype-compiler:jar :prototype-api:jvmJar :prototype-api:jsJar :prototype-api:wasmJsJar :prototype-api:compileKotlinMingwX64 --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Producer build failed.' }
    $version = (Get-Content 'gradle.metadata.properties' | Where-Object { $_ -match '^version=' }) -replace '^version=', ''
    Copy-Item -LiteralPath "prototype/compiler/build/libs/prototype-compiler-$version.jar" -Destination (Join-Path $artifacts 'compiler.jar') -Force
    $repositoryArtifact = Join-Path $artifacts 'repository/io/github/elianfabian/kproxyable/prototype/compiler-plugin/1.0-prototype'
    New-Item -ItemType Directory -Path $repositoryArtifact -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $artifacts 'compiler.jar') -Destination (Join-Path $repositoryArtifact 'compiler-plugin-1.0-prototype.jar') -Force
    '<project><modelVersion>4.0.0</modelVersion><groupId>io.github.elianfabian.kproxyable.prototype</groupId><artifactId>compiler-plugin</artifactId><version>1.0-prototype</version></project>' |
        Set-Content -LiteralPath (Join-Path $repositoryArtifact 'compiler-plugin-1.0-prototype.pom') -Encoding utf8
    foreach ($module in 'api', 'runtime') {
        $moduleRoot = if ($module -eq 'api') { 'prototype/api' } else { 'kproxyable-runtime' }
        $artifactName = if ($module -eq 'api') { 'prototype-api' } else { 'kproxyable-runtime' }
        foreach ($target in 'jvm', 'js', 'wasmJs', 'mingwX64') {
            $extension = if ($target -eq 'jvm') { 'jar' } else { 'klib' }
            $suffix = if ($target -eq 'wasmJs') { 'wasm-js' } else { $target }
            $source = if ($target -eq 'mingwX64') {
                "$moduleRoot/build/classes/kotlin/mingwX64/main/klib/$artifactName.klib"
            } else { "$moduleRoot/build/libs/$artifactName-$suffix-$version.$extension" }
            Copy-Item -LiteralPath $source -Destination (Join-Path $artifacts "$module-$target.$extension") -Force
        }
    }
    # Compile a wrapper library in another build, then update only that binary.
    $library = Join-Path $PSScriptRoot 'wrapper-library'
    $firstBridgeName = $null
    foreach ($revision in 'v1', 'v2') {
        & .\gradlew.bat -p $library "-PprototypeArtifacts=$artifacts" "-PwrapperRevision=$revision" jvmJar jsJar wasmJsJar compileKotlinMingwX64 --console=plain
        if ($LASTEXITCODE -ne 0) { throw "Wrapper library build failed for $revision" }
        foreach ($target in 'jvm', 'js', 'wasmJs', 'mingwX64') {
            $extension = if ($target -eq 'jvm') { 'jar' } else { 'klib' }
            $suffix = if ($target -eq 'wasmJs') { 'wasm-js' } else { $target }
            $source = if ($target -eq 'mingwX64') {
                Join-Path $library 'build/classes/kotlin/mingwX64/main/klib/KProxyableWrapperLibrary.klib'
            } else { Join-Path $library "build/libs/KProxyableWrapperLibrary-$suffix.$extension" }
            Copy-Item -LiteralPath $source -Destination (Join-Path $artifacts "wrapper-$target.$extension") -Force
        }
        # No producer includeBuild, project dependencies, KSP, registry plugin or producer sources.
        & .\gradlew.bat -p $consumer "-PprototypeArtifacts=$artifacts" jvmTest jsNodeTest wasmJsNodeTest mingwX64Test --continue --console=plain
        if ($LASTEXITCODE -ne 0) { throw "Artifact consumer tests failed for $revision" }
        foreach ($target in 'jvmTest', 'jsNodeTest', 'wasmJsNodeTest', 'mingwX64Test') {
            $report = Join-Path $consumer "build/test-results/$target/TEST-consumer.ArtifactExternalWrapperTest.xml"
            if (-not (Select-String -LiteralPath $report -SimpleMatch "KPROXY_WRAPPER_REVISION:$revision")) {
                throw "Stale inline wrapper in $target; expected $revision"
            }
        }
        $protocolReport = Join-Path $consumer 'build/test-results/jvmTest/TEST-consumer.ArtifactProtocolTest.xml'
        $protocolText = Get-Content -LiteralPath $protocolReport -Raw
        $match = [regex]::Match($protocolText, 'KPROXY_BRIDGE_NAME:(__kproxy_v1_[A-Za-z0-9_]+_[0-9a-f]{64})')
        if (-not $match.Success) { throw 'Missing bridge protocol observation.' }
        if ($revision -eq 'v1') { $firstBridgeName = $match.Groups[1].Value }
        elseif ($match.Groups[1].Value -cne $firstBridgeName) { throw 'Bridge name changed after renaming parameters or changing the body.' }
        Write-Output "Verified $revision in four independent artifact consumer targets."
    }
}
finally { Pop-Location }
