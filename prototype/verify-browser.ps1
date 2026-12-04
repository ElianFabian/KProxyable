param([string]$ChromeBin = 'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe')
$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $ChromeBin)) { throw "Browser not found: $ChromeBin" }
$previous = $env:CHROME_BIN
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    $env:CHROME_BIN = $ChromeBin
    & .\gradlew.bat '-Pkproxyable.prototype=true' :prototype-tests:jsBrowserTest :prototype-tests:wasmJsBrowserTest --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Browser contract tests failed.' }
}
finally { $env:CHROME_BIN = $previous; Pop-Location }
