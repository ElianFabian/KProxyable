package artifact.wrapper

import com.elianfabian.kproxyable.ProxyHandler
import com.elianfabian.kproxyable.prototype.externalWrapper

public inline fun <reified T : Any> String.artifactReceiver(handler: ProxyHandler): T = externalWrapper<T>(handler) { check(isNotEmpty()) }
public class ArtifactBuilder {
    public operator inline fun <reified T : Any> invoke(handler: ProxyHandler): T = externalWrapper<T>(handler) {}
}
public inline val <reified T : Any> Pair<ProxyHandler, T?>.artifactValue: T
    get() = externalWrapper<T>(first) {}
public inline fun <reified T : Any> artifactDeferred(handler: ProxyHandler): () -> T = { externalWrapper<T>(handler) {} }
public suspend inline fun <reified T : Any> artifactSuspend(handler: ProxyHandler, crossinline before: suspend () -> Unit): T {
    before()
    return externalWrapper<T>(handler) {}
}
