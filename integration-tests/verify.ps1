param(
    [string[]] $KotlinVersion = @('2.0.0', '2.0.21', '2.1.21', '2.2.21', '2.3.21', '2.4.21'),
    [switch] $SkipPublishBase,
    [switch] $JvmOnly,
    [switch] $Browsers
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$repository = Join-Path $root 'build/integration-repository'
$reports = Join-Path $root 'build/direct-integration-results'
New-Item -ItemType Directory -Force $reports | Out-Null
$timings = Join-Path $reports 'phase-timings.jsonl'
Set-Content $timings '' -NoNewline -Encoding utf8
if ($env:GITHUB_STEP_SUMMARY) {
    @"

### Integration phase timings

Nonzero Gradle exit codes are expected for the negative diagnostic checks.

| Phase | Seconds | Gradle exit code |
| --- | ---: | ---: |
"@ | Add-Content $env:GITHUB_STEP_SUMMARY -Encoding utf8
}
$wrapper = if ($IsWindows) { Join-Path $root 'gradlew.bat' } else { Join-Path $root 'gradlew' }
function Invoke-GradlePhase([string] $Label, [string[]] $Arguments) {
    Write-Host "Running $Label"
    $log = Join-Path $reports "$Label.log"
    $started = [DateTimeOffset]::UtcNow
    $clock = [System.Diagnostics.Stopwatch]::StartNew()
    $exitCode = $null
    try {
        & $wrapper @Arguments --no-configuration-cache --console=plain *> $log
        $exitCode = $LASTEXITCODE
    } finally {
        $clock.Stop()
        $seconds = [math]::Round($clock.Elapsed.TotalSeconds, 3)
        [pscustomobject]@{
            phase = $Label
            startedAtUtc = $started.ToString('o')
            elapsedSeconds = $seconds
            exitCode = $exitCode
        } | ConvertTo-Json -Compress | Add-Content $timings -Encoding utf8
        Write-Host "TIMING $Label : $seconds seconds (Gradle exit code: $exitCode)"
        if ($env:GITHUB_STEP_SUMMARY) {
            "| $Label | $seconds | $exitCode |" | Add-Content $env:GITHUB_STEP_SUMMARY -Encoding utf8
        }
    }
    return $exitCode
}
function Gradle([string] $Label, [string[]] $Arguments) {
    $exitCode = Invoke-GradlePhase $Label $Arguments
    if ($exitCode -ne 0) {
        $log = Join-Path $reports "$Label.log"
        $tail = Get-Content $log -Tail 100
        $tail | Write-Host
        if ($env:GITHUB_ACTIONS -eq 'true') {
            $diagnostic = ($tail -join "`n").Replace('%', '%25').Replace("`r", '%0D').Replace("`n", '%0A')
            Write-Host "::error::$diagnostic"
        }
        throw "$Label failed; see $log"
    }
}
$publicationArgs = @('-I', (Join-Path $PSScriptRoot 'local-publish.init.gradle.kts'), "-Pkproxyable.integration.repository=$repository")
if (!$SkipPublishBase) {
    $native = if ($IsWindows) { @('MingwX64') } elseif ($IsMacOS) { @('MacosArm64', 'IosSimulatorArm64') } else { @('LinuxX64') }
    $tasks = @('KotlinMultiplatform', 'Jvm', 'Js', 'WasmJs') + $native | ForEach-Object { ":kproxyable-runtime:publish${_}PublicationToIntegrationRepository" }
    Gradle 'publish-runtime-processor' (@('-p', $root, '-Pkproxyable.matrix=true') + $publicationArgs + $tasks + ':kproxyable-processor:publishMavenPublicationToIntegrationRepository')
    foreach ($plugin in @('kproxyable-gradle-plugin', 'kproxyable-compiler-gradle-plugin')) {
        Gradle "publish-$plugin" (@('-p', (Join-Path $root $plugin)) + $publicationArgs + 'publishAllPublicationsToIntegrationRepository')
    }
}
# Inspect the actual published runtime, not only generated source directories.
$releaseVersion = ((Get-Content (Join-Path $root 'gradle.metadata.properties') | Where-Object { $_ -match '^version=' }) -replace '^version=', '').Trim()
$runtimeJar = Join-Path $repository "io/github/elianfabian/kproxyable-runtime-jvm/$releaseVersion/kproxyable-runtime-jvm-$releaseVersion.jar"
$archive = [System.IO.Compression.ZipFile]::OpenRead($runtimeJar)
try {
    if (!$archive.GetEntry('com/elianfabian/kproxyable/KProxy.class')) { throw 'The published runtime is missing the KProxy facade.' }
    if ($archive.GetEntry('com/elianfabian/kproxyable/DirectProxyKt.class')) { throw 'The published runtime still contains the retired top-level proxy entry point.' }
    $retired = @($archive.Entries | Where-Object { $_.FullName -match '/KProxy(Factory|FactoryKt|Registry)\.class$' })
    if ($retired.Count) { throw 'The published runtime still contains the retired factory or registry API.' }
} finally {
    $archive.Dispose()
}
Write-Host 'PASS runtime exposes KProxy without retired entry points'
$ksp = @{
    '2.0.0' = '2.0.21-1.0.28'
    '2.0.21' = '2.0.21-1.0.28'
    '2.1.21' = '2.1.21-2.0.2'
    '2.2.21' = '2.2.21-2.0.5'
    '2.3.21' = '2.3.15'
    '2.4.21' = '2.3.15'
}
$targets = @('jvm')
if (!$JvmOnly) {
    $targets += @('jsNode', 'wasmJsNode')
    $targets += if ($IsWindows) { @('mingwX64') } elseif ($IsMacOS) { @('macosArm64', 'iosSimulatorArm64') } else { @('linuxX64') }
    if ($Browsers) { $targets += @('jsBrowser', 'wasmJsBrowser') }
}
foreach ($sdk in $KotlinVersion) {
    if (!$ksp.ContainsKey($sdk)) { throw "No tested KSP pairing for $sdk" }
    Gradle "publish-compiler-$sdk" (@('-p', (Join-Path $root 'kproxyable-compiler-plugin'), "-Pkproxyable.compiler.kotlinVersion=$sdk") + $publicationArgs + 'publishAllPublicationsToIntegrationRepository')
    $workspace = Join-Path $root "build/direct-integration-workspaces/$sdk-$([guid]::NewGuid().ToString('N'))"
    # Reuse immutable remote plugins between rounds. The fixture repository is file-based:
    # Gradle reads its republished artifacts directly, without refreshing remote dependencies.
    $common = @('-p', $PSScriptRoot, "-PkotlinVersion=$sdk", "-PkspVersion=$($ksp[$sdk])", "-PintegrationRepository=$repository", "-PintegrationBuildRoot=$workspace", '-Pkotlin.native.disableCompilerDaemon=true')
    # Isolated outputs ensure this SDK generates and consumes fresh proxies.
    Gradle "$sdk-clean" ($common + 'clean')
    Gradle "$sdk-publish-library-direct" ($common + ':library:publishAllPublicationsToFixtureRepository')
    $tasks = foreach ($module in @('consumer', 'without-ksp')) { foreach ($target in $targets) { ":${module}:${target}Test" } }
    Gradle "$sdk-test-direct" ($common + @('-PusePublishedLibrary=true') + $tasks)
    foreach ($module in @('library', 'consumer')) {
        $generated = Join-Path $workspace "$module/generated/ksp"
        $registryFiles = @(Get-ChildItem $generated -Recurse -File | Where-Object { $_.Name -match '^KProxyRegistry_|^Registry\.kt$' -or $_.FullName -match 'META-INF[\\/]services' })
        if ($registryFiles.Count) { throw "Unexpected registry outputs in $module : $($registryFiles.FullName -join ', ')" }
    }
    $destination = Join-Path $reports "$sdk-direct"
    New-Item -ItemType Directory -Force $destination | Out-Null
    $artifacts = Join-Path $destination 'artifacts'
    New-Item -ItemType Directory -Force $artifacts | Out-Null
    $sizes = foreach ($artifact in Get-ChildItem (Join-Path $repository 'fixture') -Recurse -File | Where-Object { $_.Directory.Name -eq "1.0-$sdk" -and $_.Extension -in @('.jar', '.klib') -and $_.Name -notmatch '-sources\.jar$' }) {
        Copy-Item $artifact.FullName $artifacts
        [pscustomobject]@{ name = $artifact.Name; bytes = $artifact.Length }
    }
    $sizes | ConvertTo-Json | Set-Content (Join-Path $destination 'library-artifact-sizes.json') -Encoding utf8
    $executed = 0
    foreach ($module in @('consumer', 'without-ksp')) {
        foreach ($target in $targets) {
            $xml = @(Get-ChildItem (Join-Path $workspace "$module/test-results/${target}Test") -Filter 'TEST-*.xml' -ErrorAction SilentlyContinue)
            if (!$xml.Count) { throw "Missing results for $sdk/$module/$target" }
            foreach ($file in $xml) {
                [xml] $result = Get-Content $file.FullName -Raw
                if ([int]$result.testsuite.failures -or [int]$result.testsuite.errors -or [int]$result.testsuite.skipped) { throw "Unsuccessful or skipped tests in $($file.FullName)" }
                $executed += [int]$result.testsuite.tests
                Copy-Item $file.FullName (Join-Path $destination "$module-$target-$($file.Name)")
            }
        }
    }
    Write-Host "PASS Kotlin $sdk, direct construction : $executed executions"
    if (!$sdk.StartsWith('2.0.')) {
        $libraryClass = Join-Path $workspace 'library/classes/kotlin/jvm/main/fixture/library/ServicesKt.class'
        $bytes = [System.Text.Encoding]::Latin1.GetString([System.IO.File]::ReadAllBytes($libraryClass))
        $bridge = [regex]::Match($bytes, '__kproxy_v1_intercepted_[a-f0-9]{64}').Value
        if (!$bridge) { throw 'No exported bridge found in the producer class' }
        $negative = Join-Path $reports "negative-$sdk"
        New-Item -ItemType Directory -Force $negative | Out-Null
        @"
package fixture.negative
import com.elianfabian.kproxyable.*
import fixture.library.*
fun expose(handler: ProxyHandler): Service = fixture.library.$bridge<Service>(handler) { _ServiceProxy(it) }
"@ | Set-Content (Join-Path $negative 'HiddenBridge.kt') -Encoding utf8
        $log = Join-Path $reports "$sdk-hidden-bridge.log"
        $exitCode = Invoke-GradlePhase "$sdk-hidden-bridge" ($common + @("-PnegativeSource=$negative", ':without-ksp:compileKotlinJvm'))
        if ($exitCode -eq 0 -or (Get-Content $log -Raw) -notmatch "Unresolved reference.*$bridge") { throw "Hidden bridge source-resolution check failed; see $log" }
        # A rejected source call is success for this negative test. Do not leak
        # Gradle's expected nonzero status into the calling shell or CI runner.
        $global:LASTEXITCODE = 0
        Write-Host "PASS Kotlin $sdk : exported bridge hidden from Kotlin source"
    }
    $missingProxy = Join-Path $reports "missing-proxy-$sdk"
    New-Item -ItemType Directory -Force $missingProxy | Out-Null
    @"
package fixture.negative
import com.elianfabian.kproxyable.*
interface UnprocessedService
fun missing(handler: ProxyHandler): UnprocessedService = KProxy.create<UnprocessedService>(handler)
"@ | Set-Content (Join-Path $missingProxy 'MissingProxy.kt') -Encoding utf8
    foreach ($case in @(
        @{ Name = 'missing-compiler'; Arguments = @('-PdisableCompiler=true', ':without-ksp:compileTestKotlinJvm'); Expected = 'KProxyable direct creation requires' },
        @{ Name = 'missing-proxy'; Arguments = @("-PnegativeSource=$missingProxy", ':without-ksp:compileKotlinJvm'); Expected = 'annotate the interface with @KProxyable and run KSP' }
    )) {
        $log = Join-Path $reports "$sdk-$($case.Name).log"
        [string[]] $caseArguments = $case.Arguments
        $exitCode = Invoke-GradlePhase "$sdk-$($case.Name)" ($common + @('-PusePublishedLibrary=true') + $caseArguments)
        if ($exitCode -eq 0 -or (Get-Content $log -Raw) -notmatch [regex]::Escape($case.Expected)) { throw "Expected diagnostic not found for $($case.Name); see $log" }
        $global:LASTEXITCODE = 0
        Write-Host "PASS Kotlin $sdk : $($case.Name) rejected with the expected diagnostic"
    }
    if ($sdk -eq '2.4.21') {
        $native = if ($IsWindows) { 'MingwX64' } elseif ($IsMacOS) { 'MacosArm64' } else { 'LinuxX64' }
        foreach ($case in @(
            @{ Name = 'unsupported-version'; Arguments = @('-PkotlinVersion=2.2.10', 'help'); Expected = 'Kotlin compiler 2.2.10 is not supported' },
            @{ Name = 'compiler-override'; Arguments = @('-PcompilerVersionOverride=2.3.21', 'compileKotlinJvm'); Expected = 'compiler version overrides are not supported' },
            @{ Name = 'native-override'; Arguments = @('-Pkotlin.native.version=2.3.21', "compileKotlin$native"); Expected = 'compiler version overrides are not supported' }
        )) {
            $log = Join-Path $reports "$sdk-$($case.Name).log"
            [string[]] $caseArguments = $case.Arguments
            $exitCode = Invoke-GradlePhase "$sdk-$($case.Name)" (@('-p', (Join-Path $PSScriptRoot 'guard'), "-PintegrationRepository=$repository") + $caseArguments)
            if ($exitCode -eq 0 -or (Get-Content $log -Raw) -notmatch [regex]::Escape($case.Expected)) { throw "Expected guard not found for $($case.Name); see $log" }
            $global:LASTEXITCODE = 0
            Write-Host "PASS $($case.Name) rejected before compiler plugin loading"
        }
    }
}
