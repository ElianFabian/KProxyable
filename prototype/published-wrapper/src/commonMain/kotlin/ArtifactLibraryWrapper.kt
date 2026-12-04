package artifact.wrapper
import com.elianfabian.kproxyable.ProxyHandler
import com.elianfabian.kproxyable.prototype.externalWrapper
public inline fun <reified T : Any> artifactLibraryWrapper(handler: ProxyHandler, before: (String) -> Unit): T {
    before("maven")
    return externalWrapper<T>(handler) { before("inner") }
}
