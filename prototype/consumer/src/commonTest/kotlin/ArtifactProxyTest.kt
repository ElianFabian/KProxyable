package consumer

import com.elianfabian.kproxyable.*
import com.elianfabian.kproxyable.proxy
import com.elianfabian.kproxyable.prototype.*
import kotlin.test.*

class ArtifactHandler : ProxyHandler {
    override fun onCall(function: FunctionDescriptor, args: List<Any?>): Any? = args.single()
    override suspend fun onSuspendCall(function: FunctionDescriptor, args: List<Any?>): Any? = args.single()
    override fun onGetProperty(property: PropertyDescriptor): Any? = null
    override fun onSetProperty(property: PropertyDescriptor, value: Any?) {}
    override fun onEquals(other: Any?) = this === other
    override fun onHashCode() = 7
    override fun onToString() = "artifact"
}
private inline fun <reified T : Any> local(handler: ProxyHandler): T = proxy<T>(handler)

class ArtifactProxyTest {
    @Test fun directCreationFromArtifact() {
        val service = proxy<ExternalService>(ArtifactHandler())
        assertIs<_ExternalServiceProxy>(service)
        assertEquals("artifact", service.echo("artifact"))
    }
    @Test fun localWrapperUsingArtifactProxy() {
        val service = local<ExternalService>(ArtifactHandler())
        assertIs<_ExternalServiceProxy>(service)
        assertEquals("local", service.echo("local"))
    }
}
