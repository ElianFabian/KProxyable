param([string]$KotlinVersion = '2.0.21')
$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path $PSScriptRoot -Parent
Push-Location $repoRoot
try {
    # The compiler plugin repository is staged by the independent artifact checks.
    if (-not (Test-Path 'build/prototype-consumer-artifacts/repository')) {
        throw 'Run verify-artifact-consumer.ps1 first and stage the matching compiler variant first.'
    }
    $publications = @('KotlinMultiplatform', 'Jvm', 'Js', 'WasmJs', 'MingwX64')
    $publishTasks = foreach ($module in @('kproxyable-runtime', 'prototype-api')) {
        foreach ($publication in $publications) { ':' + $module + ':publish' + $publication + 'PublicationToPrototypeProbeRepository' }
    }
    # Only the named local repository is used. No publish-to-Central tasks are invoked.
    & .\gradlew.bat -I prototype/local-publish.init.gradle.kts '-Pkproxyable.prototype=true' '-Pkproxyable.matrix=true' @publishTasks --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Local producer publication failed.' }
    $wrapperTasks = foreach ($publication in $publications) { 'publish' + $publication + 'PublicationToPrototypeProbeRepository' }
    & .\gradlew.bat -p prototype/published-wrapper "-Pprototype.kotlinVersion=$KotlinVersion" @wrapperTasks --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Local wrapper publication failed.' }
    & .\gradlew.bat -p prototype/maven-consumer "-Pprototype.kotlinVersion=$KotlinVersion" verifyPublishedDependencies compileCommonMainKotlinMetadata jvmTest jsNodeTest wasmJsNodeTest mingwX64Test --continue --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Published KMP consumer failed.' }
    foreach ($target in 'jvmTest', 'jsNodeTest', 'wasmJsNodeTest', 'mingwX64Test') {
        $results = Join-Path $repoRoot "build/prototype-maven-results/$KotlinVersion/$target"
        New-Item -ItemType Directory -Path $results -Force | Out-Null
        foreach ($report in (Get-ChildItem "prototype/maven-consumer/build/test-results/$target" -Filter 'TEST-*.xml')) {
            [xml]$xml = Get-Content -LiteralPath $report.FullName -Raw
            if ([int]$xml.testsuite.failures -ne 0 -or [int]$xml.testsuite.errors -ne 0 -or [int]$xml.testsuite.skipped -ne 0) {
                throw "Failed or skipped Maven tests in $($report.FullName)"
            }
            Copy-Item -LiteralPath $report.FullName -Destination $results -Force
        }
    }
}
finally { Pop-Location }
