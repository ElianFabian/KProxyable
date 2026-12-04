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
$wrapper = if ($IsWindows) { Join-Path $root 'gradlew.bat' } else { Join-Path $root 'gradlew' }
function Gradle([string] $Label, [string[]] $Arguments) {
    Write-Host "Running $Label"
    $log = Join-Path $reports "$Label.log"
    & $wrapper @Arguments --no-configuration-cache --console=plain *> $log
    if ($LASTEXITCODE -ne 0) {
        Get-Content $log -Tail 100 | Write-Host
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
    $common = @('-p', $PSScriptRoot, "-PkotlinVersion=$sdk", "-PkspVersion=$($ksp[$sdk])", "-PintegrationRepository=$repository", '--refresh-dependencies')
    # Each SDK has its own outputs; mode switches deliberately run without clean to test removal of stale registries.
    Gradle "$sdk-clean" ($common + 'clean')
    foreach ($round in @('false', 'true', 'false-again')) {
        $mode = if ($round -eq 'true') { 'true' } else { 'false' }
        Gradle "$sdk-publish-library-$round" ($common + "-Pregistries=$mode" + ':library:publishAllPublicationsToFixtureRepository')
        $tasks = foreach ($module in @('consumer', 'without-ksp')) { foreach ($target in $targets) { ":${module}:${target}Test" } }
        Gradle "$sdk-test-$round" ($common + @("-Pregistries=$mode", '-PusePublishedLibrary=true') + $tasks)
        foreach ($module in @('library', 'consumer')) {
            $generated = Join-Path $PSScriptRoot "$module/build/generated/ksp"
            $registryFiles = @(Get-ChildItem $generated -Recurse -File | Where-Object { $_.Name -match '^KProxyRegistry_|^Registry\.kt$' -or $_.FullName -match 'META-INF[\\/]services' })
            if ($mode -eq 'false' -and $registryFiles.Count) { throw "Unexpected registry outputs in $module : $($registryFiles.FullName -join ', ')" }
        }
        $destination = Join-Path $reports "$sdk-$round"
        New-Item -ItemType Directory -Force $destination | Out-Null
        $sizes = foreach ($artifact in Get-ChildItem (Join-Path $PSScriptRoot 'library/build/libs') -File) {
            [pscustomobject]@{ name = $artifact.Name; bytes = $artifact.Length }
        }
        $sizes | ConvertTo-Json | Set-Content (Join-Path $destination 'library-artifact-sizes.json') -Encoding utf8
        $executed = 0
        foreach ($module in @('consumer', 'without-ksp')) {
            foreach ($target in $targets) {
                $xml = @(Get-ChildItem (Join-Path $PSScriptRoot "$module/build/test-results/${target}Test") -Filter 'TEST-*.xml' -ErrorAction SilentlyContinue)
                if (!$xml.Count) { throw "Missing results for $sdk/$module/$target" }
                foreach ($file in $xml) {
                    [xml] $result = Get-Content $file.FullName -Raw
                    if ([int]$result.testsuite.failures -or [int]$result.testsuite.errors -or [int]$result.testsuite.skipped) { throw "Unsuccessful or skipped tests in $($file.FullName)" }
                    $executed += [int]$result.testsuite.tests
                    Copy-Item $file.FullName (Join-Path $destination "$module-$target-$($file.Name)")
                }
            }
        }
        Write-Host "PASS Kotlin $sdk, registries=$mode : $executed executions"
    }
    if (!$sdk.StartsWith('2.0.')) {
        $libraryClass = Join-Path $PSScriptRoot 'library/build/classes/kotlin/jvm/main/fixture/library/ServicesKt.class'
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
        & $wrapper @common '-Pregistries=false' "-PnegativeSource=$negative" :without-ksp:compileKotlinJvm --no-configuration-cache --console=plain *> $log
        if ($LASTEXITCODE -eq 0 -or (Get-Content $log -Raw) -notmatch "Unresolved reference.*$bridge") { throw "Hidden bridge source-resolution check failed; see $log" }
        # A rejected source call is success for this negative test. Do not leak
        # Gradle's expected nonzero status into the calling shell or CI runner.
        $global:LASTEXITCODE = 0
        Write-Host "PASS Kotlin $sdk : exported bridge hidden from Kotlin source"
    }
}
