param([string]$KotlinVersion)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
$repoRoot = Split-Path $PSScriptRoot -Parent
$isConsumer = -not [string]::IsNullOrEmpty($KotlinVersion)
$fixturePath = if ($isConsumer) { 'consumer/src/commonTest/kotlin/PrototypeNegativeFixture.kt' } else { 'tests/src/commonTest/kotlin/PrototypeNegativeFixture.kt' }
$fixture = Join-Path $PSScriptRoot $fixturePath
[string[]]$buildArguments = if ($isConsumer) {
    $artifactsName = if ($KotlinVersion -eq '2.0.21') { 'prototype-consumer-artifacts' } else { "prototype-consumer-artifacts-$KotlinVersion" }
    @('-p', (Join-Path $PSScriptRoot 'consumer'), "-Pprototype.kotlinVersion=$KotlinVersion", "-PprototypeArtifacts=$(Join-Path $repoRoot ('build/' + $artifactsName))")
} else { @('-Pkproxyable.prototype=true') }
if (Test-Path -LiteralPath $fixture) { throw 'Refusing to overwrite an existing fixture.' }
Push-Location $repoRoot
try {
    $cases = @(
        @{ Declaration = 'class InvalidTarget'; Call = 'KProxy.create<InvalidTarget>(handler)'; Expected = 'Proxy target must be an interface' },
        @{ Declaration = 'interface InvalidTarget'; Call = 'KProxy.create<InvalidTarget>(handler)'; Expected = 'Missing generated proxy' },
        @{ Declaration = 'class InvalidTarget'; Call = 'externalWrapper<InvalidTarget>(handler) {}'; Expected = 'Proxy target must be an interface' }
    )
    $fakeBridge = '__kproxy_v1_invalid_' + ('0' * 64)
    foreach ($case in @(
        @{ Version = 99; Indices = '0'; Expected = 'unsupported protocol version' },
        @{ Version = 1; Indices = '0,0'; Expected = 'factory indices must be unique' },
        @{ Version = 1; Indices = '00'; Expected = 'factory indices must be unique' },
        @{ Version = 1; Indices = '1'; Expected = 'factory indices must reference reified parameters' },
        @{ Version = 1; Indices = '0'; Expected = 'Missing or ambiguous proxy bridge' }
    )) {
        $cases += @{
            Declaration = "@ProxyBridge($($case.Version), `"$fakeBridge`", `"$($case.Indices)`") inline fun <reified T : Any> invalidWrapper(handler: ProxyHandler): T = KProxy.create<T>(handler)"
            Call = 'invalidWrapper<ExternalService>(handler)'
            Expected = $case.Expected
        }
    }
    $cases += @{
        Declaration = "inline fun <reified T : Any> $fakeBridge(handler: String, crossinline factory: (ProxyHandler) -> T): T = error(`"fake`")`n@ProxyBridge(1, `"$fakeBridge`", `"0`") inline fun <reified T : Any> invalidWrapper(handler: ProxyHandler): T = KProxy.create<T>(handler)"
        Call = 'invalidWrapper<ExternalService>(handler)'
        Expected = 'Incompatible proxy bridge signature'
    }
    $index = 0
    foreach ($case in $cases) {
        $index++
        $task = if ($case.Task) { $case.Task } else { 'compileTestKotlinJvm' }
        $source = "package com.elianfabian.kproxyable.prototype.negative`nimport com.elianfabian.kproxyable.prototype.*`nimport com.elianfabian.kproxyable.ProxyHandler`nimport com.elianfabian.kproxyable.KProxy`n$($case.Declaration)`nfun invalid(handler: ProxyHandler) = $($case.Call)`n"
        Set-Content -LiteralPath $fixture -Value $source -Encoding utf8
        $prefix = if ($isConsumer) { "prototype-negative-$KotlinVersion" } else { 'prototype-negative' }
        $log = Join-Path $repoRoot "build/$prefix-$index.log"
        $taskPath = if ($isConsumer) { ":$task" } else { ":prototype-tests:$task" }
        & .\gradlew.bat @buildArguments $taskPath --console=plain *> $log
        if ($LASTEXITCODE -eq 0) { throw "Expected compilation failure for case $index" }
        if (-not (Select-String -LiteralPath $log -SimpleMatch $case.Expected)) { throw "Missing expected diagnostic in $log" }
        if (Select-String -LiteralPath $log -Pattern 'Internal compiler error|Backend Internal error') { throw "Unexpected compiler crash in $log" }
    }
    $label = if ($isConsumer) { $KotlinVersion } else { 'base compiler' }
    Write-Output "Verified nine compiler diagnostics without backend crashes ($label)."
}
finally {
    Remove-Item -LiteralPath $fixture
    Pop-Location
}
$global:LASTEXITCODE = 0
