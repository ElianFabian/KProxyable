package consumer
import com.elianfabian.kproxyable.ProxyHandler
import com.elianfabian.kproxyable.prototype.*
import kotlin.test.*

// These calls cross a compiled library boundary, rather than sharing a source compilation.
class ArtifactExtendedTest {
    @Test fun inheritedInlineMember() {
        assertEquals("inherited", ChildProxyBuilder().create<ExternalService>(ArtifactHandler()).echo("inherited"))
    }
    @Test fun noninlineInterfaceDispatchPreservesFactory() {
        assertEquals("dispatch", viaBuilderContract<ExternalService>(BuilderOverride(), ArtifactHandler()).echo("dispatch"))
    }
    @Test fun varargsPreserveOrder() {
        val events = mutableListOf<Int>()
        val service = varargWrapper<ExternalService>(ArtifactHandler(), { events += 1 }, { events += 2 })
        assertEquals(listOf(1, 2), events)
        assertEquals("vararg", service.echo("vararg"))
    }
    @Test fun inlineOverrideHelper() {
        assertEquals("override", BuilderOverride().proxied<ExternalService>(ArtifactHandler()).echo("override"))
    }
    @Test fun inlinePropertyGetter() {
        val input = Pair<ProxyHandler, ExternalService?>(ArtifactHandler(), null)
        assertEquals("getter", input.proxiedValue.echo("getter"))
    }
    @Test fun nullableReturnPreservesInstance() {
        assertEquals("nullable", nullableWrapper<ExternalService>(ArtifactHandler())!!.echo("nullable"))
    }
    @Test fun repeatedCreationDoesNotCacheInstance() {
        val pair = repeatedWrapper<ExternalService>(ArtifactHandler())
        assertNotSame(pair.first, pair.second)
    }
}
