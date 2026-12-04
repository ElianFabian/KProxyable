package com.elianfabian.kproxyable

/**
 * Creates the generated implementation of [T] without a registry lookup.
 *
 * Apply `io.github.elianfabian.kproxyable.compiler` to this module and to modules
 * declaring inline wrappers around this function. KSP must generate the proxy in
 * the interface's module. The handler receives the same descriptors and arguments
 * as with [KProxyFactory.create]. Each call creates a new proxy.
 *
 * ```kotlin
 * val service = proxy<MyService>(handler)
 * inline fun <reified T : Any> intercepted(handler: ProxyHandler): T = proxy<T>(handler)
 * ```
 */
@ProxyCompilerRequired
public inline fun <reified T : Any> proxy(handler: ProxyHandler): T =
    error("KProxyable: proxy<T>() was not transformed. Apply io.github.elianfabian.kproxyable.compiler to this module and all inline wrapper producers.")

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
 * its ordered, comma-separated reified type-parameter indices. Applications use [proxy].
 * @suppress
 */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY_GETTER)
@Retention(AnnotationRetention.BINARY)
public annotation class ProxyBridge(public val version: Int, public val name: String, public val parameters: String)
