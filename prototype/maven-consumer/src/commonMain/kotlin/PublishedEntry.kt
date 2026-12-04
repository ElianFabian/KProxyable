package consumer
import com.elianfabian.kproxyable.ProxyHandler
import com.elianfabian.kproxyable.prototype.ExternalService
public fun createPublished(handler: ProxyHandler): ExternalService =
    artifact.wrapper.artifactLibraryWrapper<ExternalService>(handler) {}
