package com.elianfabian.kproxyable.prototype

import com.elianfabian.kproxyable.KProxyable
import kotlin.test.*

@KProxyable
interface RecursiveService : Comparable<RecursiveService> { fun echo(value: String): String }

class ExtendedContractTest {
    @Test fun inheritedInlineMember() {
        assertEquals("inherited", ChildProxyBuilder().create<ExternalService>(EchoHandler()).echo("inherited"))
    }
    @Test fun noninlineInterfaceDispatchPreservesFactory() {
        assertEquals("dispatch", viaBuilderContract<ExternalService>(BuilderOverride(), EchoHandler()).echo("dispatch"))
    }
    @Test fun varargsPreserveOrder() {
        val events = mutableListOf<Int>()
        val service = varargWrapper<ExternalService>(EchoHandler(), { events += 1 }, { events += 2 })
        assertEquals(listOf(1, 2), events)
        assertEquals("vararg", service.echo("vararg"))
    }

    @Test fun recursiveBounds() {
        assertEquals("recursive", recursiveBoundWrapper<RecursiveService>(EchoHandler()).echo("recursive"))
    }
    @Test fun inlineOverrideHelper() {
        assertEquals("override", BuilderOverride().proxied<ExternalService>(EchoHandler()).echo("override"))
    }
    @Test fun inlinePropertyGetter() {
        val input = Pair< com.elianfabian.kproxyable.ProxyHandler, ExternalService?>(EchoHandler(), null)
        assertEquals("getter", input.proxiedValue.echo("getter"))
    }
    @Test fun nullableReturnPreservesInstance() {
        assertEquals("nullable", nullableWrapper<ExternalService>(EchoHandler())!!.echo("nullable"))
    }
    @Test fun repeatedCreationDoesNotCacheInstance() {
        val pair = repeatedWrapper<ExternalService>(EchoHandler())
        assertNotSame(pair.first, pair.second)
    }
}
