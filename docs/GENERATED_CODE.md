# KProxyable: Generated Code Architecture

This document details the patterns and naming conventions used by the KProxyable KSP processor.
The generated code is designed for high-performance static linkage with **zero runtime reflection**.

---

## 1. Proxy Implementation Classes

For every interface annotated with `@KProxyable`, the processor generates a concrete implementation
named `_InterfaceNameProxy`.

### High-Performance Lazy Descriptors

To minimize class-loading overhead, member descriptors (metadata) are initialized only upon first access.

```kotlin
public class _MyServiceProxy(private val handler: ProxyHandler) : MyService {
    override fun greet(name: String): String {
        val descriptor = _greetDescriptor ?: FunctionDescriptor(...)
            .also { _greetDescriptor = it }
        
        // Zero-reflection delegation
        return handler.onCall(descriptor, listOf(name)) as String
    }

    public companion object {
        private var _greetDescriptor: FunctionDescriptor? = null
    }
}
```

---

## 2. Constructor linkage

The compiler rewrites `KProxy.create<MyService>(handler)` to `_MyServiceProxy(handler)`,
resolving generated classes locally or from published dependencies. A missing
implementation produces a compile-time diagnostic. There are no registries,
classpath scans, service breadcrumbs or runtime classifier lookups.

## 3. Generic wrappers

For unresolved reified parameters the compiler exports an inline helper with a
constructor-function parameter. Concrete consumers supply the constructor.
Deferred lambdas capture that function and construct instances when invoked.
See [the bridge protocol](DIRECT_CREATION.md#binary-protocol).

## 4. Test sources

KSP generates concrete proxies in main and test compilations. Test code uses the
same `KProxy.create<T>()` API and can consume proxies from main or published libraries.
