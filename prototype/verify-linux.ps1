param([string]$Distribution = 'Ubuntu', [switch]$Optimized)
$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path $PSScriptRoot -Parent
# A source-only snapshot keeps Windows and Linux Gradle/Kotlin outputs isolated.
$workspace = Join-Path $repoRoot ('build/prototype-linux-workspace-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
Push-Location $repoRoot
try {
    $files = & git ls-files -c -o --exclude-standard
    if ($LASTEXITCODE -ne 0) { throw 'Could not enumerate source files.' }
    foreach ($relative in ($files | Sort-Object -Unique)) {
        if ($relative -in @('gradle.properties', 'kproxyable.gpg', 'gradle/gradle-daemon-jvm.properties')) { continue }
        # Negative checks create these files temporarily; they are not snapshot sources.
        if ($relative -in @(
            'prototype/tests/src/commonTest/kotlin/PrototypeNegativeFixture.kt',
            'prototype/consumer/src/commonTest/kotlin/PrototypeNegativeFixture.kt'
        )) { continue }
        $source = Join-Path $repoRoot $relative
        if (-not (Test-Path -LiteralPath $source -PathType Leaf)) { continue }
        $target = Join-Path $workspace $relative
        New-Item -ItemType Directory -Path (Split-Path $target -Parent) -Force | Out-Null
        Copy-Item -LiteralPath $source -Destination $target -Force
    }
    # Only test memory settings; never copy the developer's local properties.
    "org.gradle.jvmargs=-Xmx1536m -XX:MaxMetaspaceSize=768m`norg.gradle.workers.max=2`n" |
        Set-Content -LiteralPath (Join-Path $workspace 'gradle.properties') -Encoding utf8
    $linuxPathOutput = & wsl.exe -d $Distribution --exec wslpath -a $workspace
    if ($LASTEXITCODE -ne 0 -or -not $linuxPathOutput) { throw 'Could not resolve WSL workspace path.' }
    $linuxWorkspace = ($linuxPathOutput | Out-String).Trim()
    $nativeTasks = @(':prototype-tests:linuxX64Test')
    if ($Optimized) { $nativeTasks += ':prototype-tests:linuxX64OptimizedTest' }
    & wsl.exe -d $Distribution --cd $linuxWorkspace --exec bash ./gradlew '-Pkproxyable.prototype=true' '-Pkproxyable.matrix=true' '-Pprototype.linux=true' '-Pprototype.optimized=true' @nativeTasks --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Linux Native tests failed.' }
}
finally { Pop-Location }
