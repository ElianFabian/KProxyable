# Direct creation (2.1.0)

Direct creation is optional. The existing `KProxyFactory.create<T>(handler)` API
and its virtual dispatch keep their behavior, and registry generation defaults to
`true`.

## Installation

The interface producer uses KSP and the normal KProxyable plugin. Apply the
compiler plugin wherever `proxy<T>()` or a wrapper around it is compiled:

```kotlin
plugins {
    kotlin("multiplatform") version "2.0.21"
    id("com.google.devtools.ksp") version "2.0.21-1.0.28"
    id("io.github.elianfabian.kproxyable") version "2.1.0"
    id("io.github.elianfabian.kproxyable.compiler") version "2.1.0"
}

// Optional for modules using only direct construction.
kproxyable { generateRegistries.set(false) }
```

```kotlin
@KProxyable
interface Service { fun findById(id: Long): String }

val service = proxy<Service>(handler)
```

The compiler emits the equivalent of `_ServiceProxy(handler)`. It preserves the
handler contract, descriptors, arguments and suspend dispatch. Every call creates
a fresh instance. Interception remains ordinary generated Kotlin code that can
be inspected and debugged.

A module consuming interfaces already processed by KSP can apply only the
compiler plugin. The compiler plugin supplies the runtime dependency. A library
that exposes interfaces in its public API should declare the runtime as an `api`
dependency, so its consumers can resolve those public types.

Disabling registries suppresses per-module registry objects, composite actual
objects and `META-INF/services` breadcrumbs. An `@KProxyRegistry` declaration in
such a module is an error. Leave generation enabled when using both APIs.

## Inline wrappers and deferred creation

```kotlin
inline fun <reified T : Any> intercepted(handler: ProxyHandler): T = proxy<T>(handler)
inline fun <reified T : Any> deferred(handler: ProxyHandler): () -> T = {
    intercepted<T>(handler)
}
```

An unresolved `T` cannot name a concrete constructor in the wrapper's producer.
The compiler therefore exports an inline helper with an additional factory
parameter. At a concrete call site it supplies `{ _ServiceProxy(it) }`. Kotlin's
normal inlining then carries the constructor into the consumer. Deferred lambdas
capture this factory; they construct the proxy when invoked.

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
is also verified with KSP1, including registry discovery and consumption without
KSP. The 2.0.0 pairing uses the newer KSP2 engine and emits KSP's version warning;
the listed combination is tested, rather than a promise about older KSP APIs.

The Gradle plugin selects
`io.github.elianfabian:kproxyable-compiler-plugin-kotlin-<exact-version>:2.1.0`.
Unlisted compiler versions fail during configuration. This is a finite supported
set, not a promise about every version between the entries or future releases.
The regular registry API does not acquire this compiler-plugin dependency.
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
registries disabled, enabled and disabled again without cleaning between modes.
It checks XML results for failures, errors and skipped tests, and checks generated
outputs for stale registries. It does not publish to Maven Central or the Plugin
Portal.
Each driver invocation uses isolated output directories under
`build/direct-integration-workspaces`, and disables the Native compiler daemon.
This avoids deleting KLIBs retained by another compiler process on Windows.
Integration test tasks run in every mode; their test results are neither reused
as up-to-date outputs nor restored from the build cache.

The CI integration workflow runs the six compilers on Windows, Linux and macOS,
including macOS and iOS Simulator execution on Apple hosts. Publication depends
on both this matrix and the existing regression suite. Configuring the matrix
does not establish that it has passed: inspect the uploaded reports for the
specific revision being released.

### CI caches and timings

All test jobs and the publication job restore Gradle state and `~/.konan`.
Native cache keys separate the host OS, architecture and compiler set. A cache
miss is supported; test tasks still execute in every registry mode, and their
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

The JVM benchmark compares direct creation, registry creation and the generated
constructor with a shared handler. JMH consumes each returned proxy, warms up
the JVM, uses independent forks and measures allocation with the GC profiler.

```powershell
# First run verify.ps1 so the fixture publications exist.
./gradlew.bat -p integration-tests -PkotlinVersion=2.4.21 -PkspVersion=2.3.15 `
  -Pregistries=true -PusePublishedLibrary=true -Pbenchmark=true :benchmark:measure
```

Results describe warm JVM construction for the fixture and do not establish
startup performance, dispatch speed or behavior on other targets. Registry
suppression removes generated source and metadata; final binary savings depend
on the application's reachability and backend optimization.

Local run on Windows, 2026-12-04, Kotlin 2.4.21 and JDK 21 (JMH 1.37,
two forks, three one-second warmups and five one-second measurements per fork):

| Creation | Mean ns/op | JMH error ns/op | Allocated bytes/op |
| --- | ---: | ---: | ---: |
| Generated constructor | 1.013 | 0.042 | 16 |
| Direct API | 1.004 | 0.035 | 16 |
| Registry API | 1.025 | 0.030 | 16 |

The intervals overlap: this small, warmed-up fixture does not establish a speed
advantage over the registry. Bytecode inspection confirms that the direct API
and explicit constructor have identical instruction sequences; the registry path
still calls `KProxyFactory.createProxy`, which the JVM can optimize. The concrete
benefit established here is removing the lookup from the emitted call site.

For the Kotlin 2.0.21 fixture library, the JVM JAR measured 29,218 bytes without
registries and 31,460 bytes with registries (2,242 bytes, about 7.1% of the latter).
The shared class entries were byte-for-byte identical; the additions were the
module registry, its service breadcrumb and archive directories. Both modes used
the compiler plugin and included its inline helpers. This measures the registry
generation option, not the net size difference from a legacy library without
the compiler plugin or an optimized application binary.

## Migration from the prototype

Use the stable runtime package `com.elianfabian.kproxyable.proxy`, and replace the
prototype Gradle plugin with `io.github.elianfabian.kproxyable.compiler`.
Canonical compiler sources now live in `kproxyable-compiler-plugin`; the
`prototype` directory retains compatibility harnesses and historical probes.
Do not invoke or depend on `__kproxy_v1_*` helpers directly.
