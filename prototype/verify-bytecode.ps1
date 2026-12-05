param([string] $Javap = (Join-Path $env:JAVA_HOME 'bin/javap.exe'))
$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path $PSScriptRoot -Parent
$bytecode = ''
foreach ($className in 'ReifiedProxyTest', 'ExternalReifiedProxyTest', 'ExtendedContractTest') {
    $classFile = Join-Path $PSScriptRoot "tests/build/classes/kotlin/jvm/test/com/elianfabian/kproxyable/prototype/$className.class"
    $bytecode += (& $Javap -c -p $classFile | Out-String)
    if ($LASTEXITCODE -ne 0) { throw 'javap failed; compile the JVM tests first.' }
}
foreach ($relative in @(
    'consumer/build/classes/kotlin/jvm/test/consumer/ArtifactExternalWrapperTest.class',
    'consumer/build/classes/kotlin/jvm/test/consumer/ArtifactExtendedTest.class',
    'consumer/build/classes/kotlin/jvm/test/consumer/ArtifactProducerContractTest.class',
    'maven-consumer/build/classes/kotlin/jvm/test/consumer/ArtifactExtendedTest.class',
    'maven-consumer/build/classes/kotlin/jvm/test/consumer/ArtifactProducerContractTest.class',
    'maven-consumer/build/classes/kotlin/jvm/main/consumer/PublishedEntryKt.class'
)) {
    $consumerClass = Join-Path $PSScriptRoot $relative
    if (Test-Path -LiteralPath $consumerClass) {
        $bytecode += (& $Javap -c -p $consumerClass | Out-String)
        if ($LASTEXITCODE -ne 0) { throw "Consumer javap failed: $relative" }
    }
}
foreach ($name in '_LocalServiceProxy', '_ExternalServiceProxy', '_RepositoryProxy') {
    if ($bytecode -notmatch "new\s+.*$name") { throw "Missing direct construction of $name" }
}
if ($bytecode -match '// (?:InterfaceMethod|Method) (?:[^\s]*\.)?__kproxy_' -or $bytecode -match 'proxyIntrinsic|findProxy|createProxy|reifiedOperationMarker|voidMagicApiCall|/KProxy\.create:') {
    throw 'A deferred operation or registry call survived in the concrete test methods.'
}
$bytecode | Set-Content (Join-Path $repoRoot 'build/prototype-bytecode.txt')
Write-Output 'Verified direct constructors for local, generic and dependency proxies; no deferred operation or registry call remains.'
