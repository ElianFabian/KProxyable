package com.elianfabian.kproxyable

/**
 * Entry point for constructing generated interface proxies.
 *
 * Apply `io.github.elianfabian.kproxyable.compiler` to this module and to modules
 * declaring inline wrappers around this function. KSP must generate the proxy in
 * the interface's module. Each call creates a new proxy whose methods dispatch
 * to the supplied handler.
 *
 * ```kotlin
 * val service = KProxy.create<MyService>(handler)
 * inline fun <reified T : Any> intercepted(handler: ProxyHandler): T = KProxy.create<T>(handler)
 * ```
 */
public object KProxy {
    /**
     * Creates a fresh implementation of [T] that dispatches to [handler].
     *
     * The compiler plugin replaces this call with the generated constructor.
     * Generic inline wrappers can forward [T], including deferred creation in lambdas.
     */
    @ProxyCompilerRequired
    public inline fun <reified T : Any> create(handler: ProxyHandler): T =
        error("KProxyable: KProxy.create<T>() was not transformed. Apply io.github.elianfabian.kproxyable.compiler to this module and all inline wrapper producers.")
}

/** Compile-time requirement automatically enabled by the direct-creation Gradle plugin. */
@RequiresOptIn(
    level = RequiresOptIn.Level.ERROR,
    message = "KProxyable direct creation requires the io.github.elianfabian.kproxyable.compiler Gradle plugin.",
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY_GETTER)
public annotation class ProxyCompilerRequired

/**
 * Binary metadata used by the compiler plugin to resolve exported inline wrappers.
 * [version] identifies the wire protocol, [name] the generated helper, and [parameters]
 * its ordered, comma-separated reified type-parameter indices. Applications use [KProxy.create].
 * @suppress
 */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY_GETTER)
@Retention(AnnotationRetention.BINARY)
public annotation class ProxyBridge(public val version: Int, public val name: String, public val parameters: String)
