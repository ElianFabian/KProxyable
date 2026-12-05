# KProxyable 3.0.0

## Breaking API change

- Replace the top-level `proxy<T>(handler)` function with
  `KProxy.create<T>(handler)`, imported from `com.elianfabian.kproxyable.KProxy`.
- `KProxy` is a stateless facade. Creation still compiles to the generated
  constructor; no registration or runtime lookup is introduced.

```kotlin
import com.elianfabian.kproxyable.KProxy

val service = KProxy.create<MyService>(handler)
```

## Improvements

- Recognize the facade by its exact qualified member, preserving unrelated
  methods named `create` and supporting import aliases.
- Preserve receiver evaluation order and exceptions for expressions returning
  the facade, including deferred calls in exported inline wrappers.
- Migrate samples, integration fixtures, diagnostics and documentation to the
  single public entry point.
- Check that published runtime JARs contain the facade and exclude retired
  factory, registry and top-level creation classes.

## Compatibility and validation

- Kotlin compiler support remains 2.0.0, 2.0.21, 2.1.21, 2.2.21, 2.3.21 and
  2.4.21, using the matching bundled compilers. The compiler plugin is required;
  interface producers also use KSP.
- The binary bridge protocol remains version 1. Its version is independent of
  the library release version.
- Run Gradle with JDK 21. JVM runtime artifacts target Java 8; compiler artifacts
  target Java 17.
- The API implementation passed 558 local integration executions across the six
  compilers, plus 93 with KSP1, browser and Native regressions, compiler
  diagnostics and direct-constructor bytecode checks. Release publication also
  requires the Windows, Linux and Apple CI gates.

See [direct creation](DIRECT_CREATION.md) for setup and migration details.
