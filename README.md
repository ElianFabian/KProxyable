# KProxyable

**Compile-time Dynamic Proxies for Kotlin Multiplatform.**

`KProxyable` brings the power of dynamic proxies to the entire Kotlin Multiplatform (KMP) ecosystem.
Intercept interface invocations at runtime with zero reflection, maximum performance, and full type
safety.

This library uses **KSP (Kotlin Symbol Processing)** to generate proxy implementations and registry
linkages at compile-time.

## Key Features

- 🌍 **Pure KMP Architecture**: Works seamlessly on JVM, JS, Native (iOS, Android, Desktop), and
  WasmJs.
- ⚡ **Zero Runtime Reflection**: Proxy logic and factory linkage are generated at compile-time.
- 🔄 **Unified Interception**: Handle both synchronous and `suspend` function calls.
- 🛠️ **Property Interception**: Intercept property getters and setters.
- 🔍 **Any Method Interception**: Custom behavior for `equals`, `hashCode`, and `toString`.
- 📦 **Cross-Module Discovery**: Automatically aggregates proxies from separate library modules into
  your main application.
- 🚀 **Optional direct creation**: `proxy<T>(handler)` with a compiler plugin for six exact Kotlin versions. See [compatibility and setup](docs/DIRECT_CREATION.md).

---

## Installation

### 1. Root Project Setup

In your root `build.gradle.kts`, apply the KSP and KProxyable plugins:

```kotlin
plugins {
    // 1. Apply KSP matching your Kotlin version
    id("com.google.devtools.ksp") version "2.0.21-1.0.28" apply false

    // 2. Apply KProxyable
    id("io.github.elianfabian.kproxyable") version "2.1.0" apply false
}
```

### 2. Module Setup

KProxyable is built on the **Kotlin Multiplatform (KMP)** engine to enable zero-reflection linkage 
via `expect/actual`. It works automagically for all KMP projects.

In your module's `build.gradle.kts`:

```kotlin
plugins {
    kotlin("multiplatform")
    id("com.google.devtools.ksp")
    id("io.github.elianfabian.kproxyable")
}

kotlin {
    jvm() // or js(), wasmJs(), androidTarget(), etc.
    
    // The plugin automatically handles dependencies for you!
}
```

---

## Optional direct creation

Version 2.1.0 adds `proxy<Service>(handler)` with the optional
`io.github.elianfabian.kproxyable.compiler` Gradle plugin. It replaces the call
with construction of the generated proxy, including inline wrappers exported
from other modules. Registry creation remains available and enabled by default.
See [setup, exact compiler versions, and binary protocol](docs/DIRECT_CREATION.md).

## Migration Guide: Single-Target Projects (JVM/JS)

If you have an existing project using a single-target plugin like `kotlin("jvm")` or `kotlin("js")`, 
you can easily convert it to a **Single-Target KMP** project to use KProxyable.

### Converting from `kotlin("jvm")` to KMP:

**Before:**
```kotlin
plugins {
    kotlin("jvm") version "2.0.21"
}
```

**After:**
```kotlin
plugins {
    kotlin("multiplatform") version "2.0.21"
    id("com.google.devtools.ksp")
    id("io.github.elianfabian.kproxyable")
}

kotlin {
    jvm() // Defines the single target
    
    // Your code moves from src/main to src/commonMain 
    // or you can configure source sets manually.
}
```

> [!TIP]
> Using KMP even for a single target allows you to use the `expect/actual` mechanism for the 
> `KProxy` registry, which is what makes KProxyable so fast and reflection-free!

---

## Basic Usage

### 1. Define your Interface

Annotate any `public` or `internal` interface with `@KProxyable`:

```kotlin
@KProxyable
interface MyService {
    fun doSomething(id: Int): String
    suspend fun fetchData(): List<String>
    var isActive: Boolean
}
```

### 2. Create a Shared Registry

Define an `expect object` in `commonMain` (or `commonTest`) annotated with `@KProxyRegistry`. This
is your entry point for creating proxies.

```kotlin
// src/commonMain/kotlin/...
import com.elianfabian.kproxyable.KProxyFactory
import com.elianfabian.kproxyable.KProxyRegistry

@KProxyRegistry
expect object KProxy : KProxyFactory
```

KProxyable will automatically generate the `actual` implementation in your target platform,
linking all discovered proxies from the current module and all library dependencies.

### 3. Implement a ProxyHandler

The `ProxyHandler` intercepts all calls to the proxy instance:

```kotlin
class MyHandler : ProxyHandler {
    override fun onCall(function: FunctionDescriptor, args: List<Any?>): Any? {
        println("Calling ${function.name} with $args")
        return "Intercepted result"
    }

    override suspend fun onSuspendCall(function: FunctionDescriptor, args: List<Any?>): Any? {
        return listOf("Async", "Result")
    }

    override fun onGetProperty(property: PropertyDescriptor): Any? {
        return if (property.name == "isActive") true else null
    }

    override fun onSetProperty(property: PropertyDescriptor, value: Any?) {
        println("Setting ${property.name} to $value")
    }

    override fun onEquals(other: Any?): Boolean = this === other
    override fun onHashCode(): Int = 42
    override fun onToString(): String = "MyProxyHandler"
}
```

### 4. Create the Proxy

Use the `create` extension method on your registry:

```kotlin
import com.elianfabian.kproxyable.create

val service = KProxy.create<MyService>(MyHandler())
```

---

## Developer Matrix Testing

The type metadata model, migration notes, implementation details, and test commands are documented in
[Type descriptors](docs/TYPE_DESCRIPTORS.md).

The agreed implementation steps and acceptance tests are in the
[implementation plan](docs/IMPLEMENTATION_PLAN.md).

The publication workflow runs tests on Linux, Windows, and macOS before publishing. It covers JVM,
JS/Wasm on Node and headless Chrome, and Native Linux x64, Windows x64, and macOS ARM64. Test reports
are retained as workflow artifacts for seven days, including on failure. Publication requires every
test job to succeed. Apple simulator tests and the Kotlin/KSP version matrix are separate checks.

The Windows job also checks an independent consumer fixture to ensure the plugin selects matching
runtime and processor versions. This checks dependency declarations without downloading unreleased artifacts.

To ensure the library remains stable across the rapidly evolving Kotlin 2.x ecosystem, we've included 
automation scripts in the `scratch/` folder.

```powershell
# Run the full verified suite (2.0 - 2.4)
powershell -File scratch/test_all_versions.ps1
```

---

## 🤖 About the Project

KProxyable is a showcase of **AI-Collaborative Engineering**.
The library's specialized infrastructure, including its KSP processor and multi-platform linkage
system, was primarily implemented by AI assistants under human architectural guidance.

## License

MIT License. See [LICENSE](LICENSE) for details.
