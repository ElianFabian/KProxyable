# Direct creation (3.0.0)

`KProxy.create<T>(handler)` is the construction API and requires the compiler plugin.
Registries, discovery resources and the previous factory API have been removed.

## Installation

Run Gradle with JDK 21. The published Gradle plugins target Java 21; the JVM
runtime targets Java 8 and the compiler artifacts target Java 17.

The interface producer uses KSP and the normal KProxyable plugin. Apply the
compiler plugin wherever `KProxy.create<T>()` or a wrapper around it is compiled:

```kotlin
plugins {
    kotlin("multiplatform") version "2.0.21"
    id("com.google.devtools.ksp") version "2.0.21-1.0.28"
    id("io.github.elianfabian.kproxyable") version "3.0.0"
    id("io.github.elianfabian.kproxyable.compiler") version "3.0.0"
}
```

```kotlin
@KProxyable
interface Service { fun findById(id: Long): String }

val service = KProxy.create<Service>(handler)
```

The compiler emits the equivalent of `_ServiceProxy(handler)`. It preserves the
handler contract, descriptors, arguments and suspend dispatch. Every call creates
a fresh instance. Interception remains ordinary generated Kotlin code that can
be inspected and debugged.

A module consuming interfaces already processed by KSP can apply only the
compiler plugin. The compiler plugin supplies the runtime dependency. A library
that exposes interfaces in its public API should declare the runtime as an `api`
dependency, so its consumers can resolve those public types.

## Inline wrappers and deferred creation

```kotlin
inline fun <reified T : Any> intercepted(handler: ProxyHandler): T = KProxy.create<T>(handler)
inline fun <reified T : Any> deferred(handler: ProxyHandler): () -> T = {
    intercepted<T>(handler)
}
```

An unresolved `T` cannot name a concrete constructor in the wrapper's producer.
The compiler therefore exports an inline helper with an additional factory
parameter. At a concrete call site it supplies `{ _ServiceProxy(it) }`. Kotlin's
normal inlining then carries the constructor into the consumer. Deferred lambdas
capture this factory; they construct the proxy when invoked.

`ProxyBridge` is added to the original inline wrapper in compiled metadata, not
to the proxied interface. Its `version` identifies the bridge protocol, `name`
locates the generated helper, and `parameters` lists the zero-based type-parameter
indices that need constructor functions (`"0"` for the first type parameter).
Applications do not write this annotation. No additional Kotlin source file is
created: the compiler exports the helper and annotation in the library binary.

Apply the plugin to both the wrapper producer and its consumers. The helpers are
binary implementation details and are marked `Deprecated(HIDDEN)` to exclude
them from ordinary Kotlin source resolution. They remain in the binary metadata
for the compiler plugin. Kotlin 2.0's metadata registrar only supports literal
annotation arguments (KT-58968), so it cannot export the enum argument required
by `Deprecated(HIDDEN)`. With Kotlin 2.0 these implementation helpers remain
visible; their names and signatures are not application APIs. Kotlin 2.1 and later
use the hidden annotation.

Helpers retain `PublishedApi` when needed but do not inherit API annotations or
JVM names from their originals. The original declaration retains its annotations;
a wrapper with `JvmName` or an enum-valued annotation therefore does not duplicate
that JVM name or require serializing its annotation onto a generated helper.

## Compiler compatibility

Compiler artifacts are separate for each exact compiler version:

| Kotlin compiler | Integration KSP pairing |
| --- | --- |
| 2.0.0 | 2.0.21-1.0.28, KSP2 |
| 2.0.21 | 2.0.21-1.0.28, KSP2 |
| 2.1.21 | 2.1.21-2.0.2 |
| 2.2.21 | 2.2.21-2.0.5 |
| 2.3.21 | 2.3.15 |
| 2.4.21 | 2.3.15 |

The matrix uses KSP2 (`ksp.useKSP2=true` in `gradle.properties`). Kotlin 2.0.21
can also use KSP1. Consumers of published interfaces do not require KSP. The 2.0.0 pairing uses the newer KSP2 engine and emits KSP's version warning;
the listed combination is tested, rather than a promise about older KSP APIs.

The Gradle plugin selects
`io.github.elianfabian:kproxyable-compiler-plugin-kotlin-<exact-version>:3.0.0`.
Unlisted compiler versions fail during configuration. This is a finite supported
set, not a promise about every version between the entries or future releases.
The runtime declares a minimum stdlib dependency of 2.0.0 so a 2.0.0 consumer
does not silently receive newer experimental Wasm interop code. Consumers on
newer Kotlin versions still select their newer standard library normally.

Use the compiler bundled with the matching Kotlin Gradle plugin version.
`compilerVersion` overrides, differing `kotlin.native.version` overrides and
custom `kotlin.native.home` distributions are rejected. A mixed-version probe
(KGP 2.4.21, JVM compiler 2.3.21, Native 2.4.21) exposed scripting class-loading
and Native registrar ABI failures; it is not part of the supported contract.

Compiler API differences live in build-selected adapters for declaration lookup,
parameters, constants, annotations, copying and registrar APIs. There is no
runtime ABI probing. The selected artifact matches the bundled compiler in each
supported configuration.

## Binary protocol

`ProxyBridge` stores protocol version 1, the exported helper name, and ordered
reified parameter indices. Helper names contain a SHA-256 digest of a
length-prefixed structural signature: declaration types, bounds, receivers,
parameter flags, return type and factory indices. Source positions, parameter
names and function bodies do not contribute to the digest.

The reader validates the protocol, factory layout, signatures and `crossinline`
contract before rewriting a call. Missing helpers and incompatible metadata are
compile-time diagnostics. There is no registry fallback. Calling the untransformed
stub throws an actionable error; the public opt-in marker normally prevents
accidental use without the plugin.

An incompatible protocol change requires a new protocol version and an explicit
reader policy. Kotlin compiler ABI compatibility and this library protocol are
different contracts; preserving the bridge format does not make an old compiler
plugin binary compatible with a new compiler.

## Reproducible validation

From the repository root, using PowerShell 7:

```powershell
./integration-tests/verify.ps1 -KotlinVersion 2.4.21
./integration-tests/verify.ps1 # all six compilers
./integration-tests/verify.ps1 -KotlinVersion 2.0.21 -Browsers
```

The driver publishes actual runtime, processor, plugin markers, Gradle plugins,
compiler variants and an independently consumable fixture library to a local
Maven repository. It tests a KSP consumer and a consumer with no KSP, with
direct construction and no registry or discovery outputs.
It checks XML results for failures, errors and skipped tests, and checks generated
outputs for unexpected registries. It does not publish to Maven Central or the Plugin
Portal.
Each driver invocation uses isolated output directories under
`build/direct-integration-workspaces`, and disables the Native compiler daemon.
This avoids deleting KLIBs retained by another compiler process on Windows.
Integration test tasks execute on every invocation; their test results are neither reused
as up-to-date outputs nor restored from the build cache.

The CI integration workflow runs the six compilers on Windows, Linux and macOS,
including macOS and iOS Simulator execution on Apple hosts. Publication depends
on both this matrix and the existing regression suite. Configuring the matrix
does not establish that it has passed: inspect the uploaded reports for the
specific revision being released.

The `KProxy.create` API was checked locally on 2026-12-05 against all
six listed compilers: 93 executions each on JVM, JS/Node, Wasm/Node and MinGW
(558 total), plus 93 executions using KSP1 on Kotlin 2.0.21. Baseline tests also
passed in browsers, on Windows Native, and on Linux Native in debug and optimized
builds. Bytecode checks confirm that concrete calls contain constructor calls.
Facade aliases, unrelated `create` methods, receiver evaluation order and failures,
and cross-module deferred construction have explicit integration tests.

### CI caches and timings

Test jobs restore Gradle state and `~/.konan`. The publication job builds in a
fresh environment: restoring its caches took 13 minutes 33 seconds in the 2.1.0
release, exceeding the time spent publishing.
Native cache keys separate the host OS, architecture and compiler set. A cache
miss is supported; integration test tasks still execute, and their
results remain excluded from the build cache. The test matrix is unchanged.

GitHub permits restoring caches from the current ref and the default branch,
not from another release tag. To warm caches for future releases, manually run
the **Direct proxy integration** workflow on `main`. Tag runs can save caches
for later jobs and retries of the same tag. The first cold run still downloads
and prepares the Native distributions. Cache transfers also take time; compare
the Actions cache summaries before claiming a speed improvement.

The integration driver records every Gradle invocation, including expected
negative diagnostic checks, in `build/direct-integration-results/phase-timings.jsonl`.
Each line includes the phase, UTC start time, elapsed seconds and Gradle exit
code. Timings are also printed in the log and appended to the Actions job summary,
including failed phases. The existing report upload includes the JSONL file.

## Benchmark

The JVM benchmark compares direct creation and explicit generated construction
with a shared handler. JMH uses independent forks, warmups and allocation profiling.
Run the integration driver first to publish its fixtures:

```powershell
./gradlew.bat -p integration-tests -PkotlinVersion=2.4.21 -PkspVersion=2.3.15 `
  -PusePublishedLibrary=true -Pbenchmark=true :benchmark:measure
```

Measurements describe this fixture and do not establish startup or dispatch costs.

## Migration from the prototype

Use the stable runtime package `com.elianfabian.kproxyable.KProxy`, and replace the
prototype Gradle plugin with `io.github.elianfabian.kproxyable.compiler`.
Canonical compiler sources now live in `kproxyable-compiler-plugin`; the
`prototype` directory retains compatibility harnesses and historical probes.
Do not invoke or depend on `__kproxy_v1_*` helpers directly.
