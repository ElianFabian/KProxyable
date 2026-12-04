# KProxyable 2.1.0

## Added

- Optional `proxy<T>(handler)` API that constructs the generated proxy directly.
- Separate `io.github.elianfabian.kproxyable.compiler` Gradle plugin and compiler
  artifacts for Kotlin 2.0.0, 2.0.21, 2.1.21, 2.2.21, 2.3.21 and 2.4.21.
- Cross-module support for reified inline wrappers, deferred factories, inline
  properties, suspend wrappers, operators and nested wrapper calls through a
  versioned binary bridge protocol.
- `kproxyable { generateRegistries.set(false) }` for modules that only use direct
  construction. Registry generation remains enabled by default.
- Maven-based integration fixtures with fresh KSP generation, consumers without
  KSP, registry mode transitions and compiler diagnostics across JVM, JS, Wasm
  and host Native targets.
- Windows, Linux and Apple CI coverage, required before release publication.
- Reproducible JMH construction benchmarks and library artifact size reports.

## Fixed

- Filter compiler function-type annotations before generating annotation
  instances, including the unresolved compiler-only annotation types exposed by
  newer KSP versions. Preserve user annotations with matching short names.
- Preserve Kotlin 2.0.0 Wasm browser compatibility by declaring the runtime's
  minimum stdlib dependency explicitly.
- Generate proxies for JavaScript `dynamic` signatures with KSP2 instead of
  incorrectly deferring them as unresolved types.
- Avoid copying a wrapper's JVM name or API annotations onto its generated helper.
- Load release metadata as UTF-8 so developer names remain correct in generated
  publication metadata.

## Compatibility

- Existing registry APIs, custom factory overrides and handler contracts retain
  their behavior. The compiler plugin is optional.
- Compiler plugin support is restricted to the exact versions listed above;
  unsupported versions fail during configuration.
- Use the compiler bundled with the matching Kotlin Gradle plugin. Mixed compiler
  version overrides and custom Native distributions are rejected before loading
  an incompatible compiler plugin.
- Apply the compiler plugin to consumers and to libraries producing inline proxy
  wrappers. Interface producers still require KSP.
- Generated bridge helpers are hidden from Kotlin source on Kotlin 2.1 and later.
  Kotlin 2.0's metadata exporter cannot represent the required enum annotation;
  helpers remain visible there and are implementation details.
- The warm JVM fixture benchmark found no conclusive speed difference between
  direct and registry creation. Direct creation emits the same instructions as
  explicit constructor calls.

See [direct creation](DIRECT_CREATION.md) for setup, protocol details, validation
commands and measured results.
