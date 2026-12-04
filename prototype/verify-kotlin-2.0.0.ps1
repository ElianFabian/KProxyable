$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path $PSScriptRoot -Parent
$baseline = Join-Path $repoRoot 'build/prototype-consumer-artifacts'
$artifacts = Join-Path $repoRoot 'build/prototype-consumer-artifacts-2.0.0'
if (-not (Test-Path -LiteralPath (Join-Path $baseline 'api-jvm.jar'))) { throw 'Run verify-artifact-consumer.ps1 first.' }
New-Item -ItemType Directory -Path $artifacts -Force | Out-Null
Push-Location $repoRoot
try {
    & .\gradlew.bat '-Pkproxyable.prototype=true' '-Pprototype.compilerBaseline=2.0.0' :prototype-compiler:jar --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Kotlin 2.0.0 compiler variant build failed.' }
    $version = (Get-Content 'gradle.metadata.properties' | Where-Object { $_ -match '^version=' }) -replace '^version=', ''
    Copy-Item -LiteralPath "prototype/compiler/build/libs/prototype-compiler-$version.jar" -Destination (Join-Path $artifacts 'compiler.jar') -Force
    foreach ($module in 'api', 'runtime', 'wrapper') {
        foreach ($target in 'jvm', 'js', 'wasmJs', 'mingwX64') {
            $extension = if ($target -eq 'jvm') { 'jar' } else { 'klib' }
            $name = "$module-$target.$extension"
            Copy-Item -LiteralPath (Join-Path $baseline $name) -Destination (Join-Path $artifacts $name) -Force
        }
    }
    $artifactVersion = '1.0-prototype-kotlin-2.0.0'
    $repositoryArtifact = Join-Path $artifacts "repository/io/github/elianfabian/kproxyable/prototype/compiler-plugin/$artifactVersion"
    New-Item -ItemType Directory -Path $repositoryArtifact -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $artifacts 'compiler.jar') -Destination (Join-Path $repositoryArtifact "compiler-plugin-$artifactVersion.jar") -Force
    "<project><modelVersion>4.0.0</modelVersion><groupId>io.github.elianfabian.kproxyable.prototype</groupId><artifactId>compiler-plugin</artifactId><version>$artifactVersion</version></project>" |
        Set-Content -LiteralPath (Join-Path $repositoryArtifact "compiler-plugin-$artifactVersion.pom") -Encoding utf8
    & .\gradlew.bat -p prototype/consumer "-PprototypeArtifacts=$artifacts" '-Pprototype.kotlinVersion=2.0.0' jvmTest jsNodeTest wasmJsNodeTest mingwX64Test --continue --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Kotlin 2.0.0 paired artifact tests failed.' }
}
finally {
    try {
        & .\gradlew.bat '-Pkproxyable.prototype=true' :prototype-compiler:jar --console=plain
        if ($LASTEXITCODE -ne 0) { throw 'Could not restore the default compiler artifact.' }
    }
    finally { Pop-Location }
}
