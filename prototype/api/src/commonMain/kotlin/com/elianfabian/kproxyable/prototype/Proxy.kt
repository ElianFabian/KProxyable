package com.elianfabian.kproxyable.prototype

import com.elianfabian.kproxyable.KProxyable
import com.elianfabian.kproxyable.ProxyHandler

// Deliberately no registry fallback: execution proves a missing transformation.
@ProxyCompilerRequired
public inline fun <reified T : Any> proxy(handler: ProxyHandler): T =
    error("Untransformed prototype proxy call")

public inline fun <reified T : Any> externalWrapper(handler: ProxyHandler, before: () -> Unit): T {
    before()
    return proxy<T>(handler)
}

@KProxyable
public interface ExternalService { public fun echo(value: String): String }

/** Compiler metadata for the experimental factory-passing strategy. */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY_GETTER)
@Retention(AnnotationRetention.BINARY)
public annotation class ProxyBridge(val version: Int, val name: String, val parameters: String)

public inline fun <reified T : Any> externalNested(handler: ProxyHandler, before: () -> Unit): T = externalWrapper<T>(handler, before)

public inline fun <reified A : Any, reified B : Any> externalPair(handler: ProxyHandler): Pair<A, B> =
    Pair(proxy<A>(handler), proxy<B>(handler))

public inline fun <reified Unused, reified T : Any> externalUnused(handler: ProxyHandler): T = proxy<T>(handler)

public inline fun <reified T : Any> externalDeferred(handler: ProxyHandler): () -> T = { proxy<T>(handler) }

public inline fun <reified T : Any> externalOverload(handler: ProxyHandler, input: String): T {
    check(input.isNotEmpty())
    return proxy<T>(handler)
}
public inline fun <reified T : Any> externalOverload(handler: ProxyHandler, input: Int): T {
    check(input > 0)
    return proxy<T>(handler)
}

/** Compile-time barrier when the Gradle integration is missing. */
@RequiresOptIn(level = RequiresOptIn.Level.ERROR, message = "KProxyable proxy creation requires the io.github.elianfabian.kproxyable.prototype Gradle plugin.")
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY_GETTER)
public annotation class ProxyCompilerRequired

public inline infix fun <reified T : Any> ProxyHandler.infixProxy(token: Int): T {
    check(token > 0)
    return proxy<T>(this)
}

public class ExternalProxyBuilder {
    public inline operator fun <reified T : Any> invoke(handler: ProxyHandler): T = proxy<T>(handler)
}

public inline fun <reified T> recursiveBoundWrapper(handler: ProxyHandler): T where T : Any, T : Comparable<T> = proxy<T>(handler)

public interface BuilderContract {
    public fun <T : Any> build(handler: ProxyHandler, factory: (ProxyHandler) -> T): T
}
public class BuilderOverride : BuilderContract {
    public override inline fun <T : Any> build(handler: ProxyHandler, factory: (ProxyHandler) -> T): T = factory(handler)
    public inline fun <reified T : Any> proxied(handler: ProxyHandler): T = build(handler) { proxy<T>(it) }
}
public inline val <reified T : Any> Pair<ProxyHandler, T?>.proxiedValue: T
    get() = proxy<T>(first)

public inline fun <reified T : Any> nullableWrapper(handler: ProxyHandler): T? = proxy<T>(handler)
public inline fun <reified T : Any> repeatedWrapper(handler: ProxyHandler): Pair<T, T> = proxy<T>(handler) to proxy<T>(handler)

public inline fun <reified T : Any> viaBuilderContract(builder: BuilderContract, handler: ProxyHandler): T = builder.build(handler) { proxy<T>(it) }
public open class InheritedProxyBuilder {
    public inline fun <reified T : Any> create(handler: ProxyHandler): T = proxy<T>(handler)
}
public class ChildProxyBuilder : InheritedProxyBuilder()
public inline fun <reified T : Any> varargWrapper(handler: ProxyHandler, vararg before: () -> Unit): T {
    before.forEach { it() }
    return proxy<T>(handler)
}
