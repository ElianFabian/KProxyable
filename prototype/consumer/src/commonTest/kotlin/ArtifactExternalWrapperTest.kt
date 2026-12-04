package consumer

import com.elianfabian.kproxyable.prototype.*
import kotlin.test.*

class ArtifactExternalWrapperTest {
    @Test fun infixAndOperatorWrappersFromArtifacts() {
        val first: ExternalService = ArtifactHandler() infixProxy 1
        val second: ExternalService = ExternalProxyBuilder()(ArtifactHandler())
        assertEquals("infix artifact", first.echo("infix artifact"))
        assertEquals("operator artifact", second.echo("operator artifact"))
    }

    @Test fun deferredWrapperFromArtifact() {
        val create = externalDeferred<ExternalService>(ArtifactHandler())
        val first = create()
        val second = create()
        assertNotSame(first, second)
        assertEquals("deferred artifact", first.echo("deferred artifact"))
    }

    @Test fun wrapperFromAnotherStandaloneBuild() {
        val events = mutableListOf<String>()
        val service = artifact.wrapper.artifactLibraryWrapper<ExternalService>(ArtifactHandler()) { events += it }
        assertIs<_ExternalServiceProxy>(service)
        assertEquals("third build", service.echo("third build"))
        assertEquals(2, events.size)
        assertEquals("inner", events[1])
        println("KPROXY_WRAPPER_REVISION:${events[0]}")
    }

    @Test fun wrapperFromJar() {
        val events = mutableListOf<String>()
        val service = externalWrapper<ExternalService>(ArtifactHandler()) { events += "before" }
        assertIs<_ExternalServiceProxy>(service)
        assertEquals("external", service.echo("external"))
        assertEquals(listOf("before"), events)
    }
}
