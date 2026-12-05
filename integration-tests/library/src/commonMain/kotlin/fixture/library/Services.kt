package fixture.library

import com.elianfabian.kproxyable.*

@Target(AnnotationTarget.TYPE)
@Retention(AnnotationRetention.BINARY)
public annotation class ExtensionFunctionType

public interface Parent<T> { public fun echo(value: T): T }
@KProxyable
public interface Service : Parent<String> {
    public var enabled: Boolean
    public fun sum(first: Int, second: Int): Int
    public suspend fun request(value: String): String
    public fun callback(block: (Int) -> String): String
    public fun <T> nonNull(value: T & Any): T & Any
}
@KProxyable
public interface Box<T> { public fun echo(value: T): T }
@KProxyable
public interface Shapes {
    public fun named(block: @ExtensionFunctionType (input: Int) -> String)
    public fun plain(block: (Int) -> String)
    public fun receiver(block: String.(Int) -> Boolean)
    public fun suspended(block: suspend (Int) -> String)
    public fun nested(block: (suspend () -> Unit) -> Unit)
}
public inline fun <reified T : Any> intercepted(handler: ProxyHandler): T = KProxy.create<T>(handler)

public inline fun <reified T : Any> deferredViaFacade(
    crossinline receiver: () -> KProxy,
    crossinline handler: () -> ProxyHandler,
): () -> T = { receiver().create<T>(handler()) }
public enum class WrapperMode { DIRECT }
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.BINARY)
public annotation class WrapperMetadata(public val mode: WrapperMode)
@WrapperMetadata(WrapperMode.DIRECT)
@kotlin.jvm.JvmName("renamedWrapperJvm")
public inline fun <reified T : Any> decorated(handler: ProxyHandler): T = KProxy.create<T>(handler)
public inline fun <reified T : Any> deferred(handler: ProxyHandler): () -> T = { intercepted<T>(handler) }
public inline val <reified T : Any> Pair<ProxyHandler, T?>.intercepted: T get() = KProxy.create<T>(first)
public class Builder {
    public operator inline fun <reified T : Any> invoke(handler: ProxyHandler): T = KProxy.create<T>(handler)
}
