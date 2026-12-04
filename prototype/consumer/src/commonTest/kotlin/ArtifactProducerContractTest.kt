package consumer

import artifact.wrapper.*
import com.elianfabian.kproxyable.ProxyHandler
import com.elianfabian.kproxyable.prototype.ExternalService
import kotlin.coroutines.*
import kotlin.test.*

// The producer as well as the consumer uses the selected compiler version.
class ArtifactProducerContractTest {
    @Test fun extensionReceiverBridge() {
        assertEquals("receiver", "prefix".artifactReceiver<ExternalService>(ArtifactHandler()).echo("receiver"))
    }
    @Test fun operatorMemberBridge() {
        val service: ExternalService = ArtifactBuilder()(ArtifactHandler())
        assertEquals("member", service.echo("member"))
    }
    @Test fun inlineGetterBridge() {
        val input = Pair<ProxyHandler, ExternalService?>(ArtifactHandler(), null)
        assertEquals("getter", input.artifactValue.echo("getter"))
    }
    @Test fun returnedLambdaBridge() {
        val create = artifactDeferred<ExternalService>(ArtifactHandler())
        val first = create()
        assertNotSame(first, create())
        assertEquals("deferred", first.echo("deferred"))
    }
    @Test fun suspendBridgeActuallySuspends() {
        var paused: Continuation<Unit>? = null
        var result: Result<ExternalService>? = null
        val block: suspend () -> ExternalService = {
            artifactSuspend<ExternalService>(ArtifactHandler()) { suspendCoroutine { paused = it } }
        }
        block.startCoroutine(object : Continuation<ExternalService> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(value: Result<ExternalService>) { result = value }
        })
        assertNull(result)
        assertNotNull(paused).resume(Unit)
        assertEquals("resumed", assertNotNull(result).getOrThrow().echo("resumed"))
    }
}
