package com.elianfabian.kproxyable.prototype

import kotlin.test.*

class ExternalReifiedProxyTest {
    @Test fun infixExtensionWrapper() {
        val service: ExternalService = EchoHandler() infixProxy 1
        assertEquals("infix", service.echo("infix"))
    }
    @Test fun operatorMemberWrapper() {
        val service: ExternalService = ExternalProxyBuilder()(EchoHandler())
        assertEquals("operator", service.echo("operator"))
    }

    @Test fun overloadedDependencyWrappers() {
        assertEquals("string", externalOverload<ExternalService>(EchoHandler(), "text").echo("string"))
        assertEquals("int", externalOverload<ExternalService>(EchoHandler(), 1).echo("int"))
    }

    @Test fun returnedLambdaKeepsFactoryAndCreatesFreshInstances() {
        val create = externalDeferred<ExternalService>(EchoHandler())
        val first = create()
        val second = create()
        assertNotSame(first, second)
        assertEquals("deferred first", first.echo("deferred first"))
        assertEquals("deferred second", second.echo("deferred second"))
    }

    @Test fun twoDependencyWrappers() {
        var calls = 0
        val service = externalNested<ExternalService>(EchoHandler()) { calls++ }
        assertEquals(1, calls)
        assertEquals("nested dependency", service.echo("nested dependency"))
    }
    @Test fun twoReifiedTypes() {
        val pair = externalPair<ExternalService, LocalService>(EchoHandler())
        assertEquals("first", pair.first.echo("first"))
        assertEquals("second", pair.second.echo("second"))
    }
    @Test fun unusedTypeParameterNeedsNoFactory() {
        val service = externalUnused<Int, ExternalService>(EchoHandler())
        assertEquals("unused", service.echo("unused"))
    }
    @Test fun genericDependencyTarget() {
        val service = externalWrapper<Repository<String>>(EchoHandler()) {}
        assertEquals("generic dependency", service.echo("generic dependency"))
    }

    @Test fun functionReferenceArgument() {
        val events = mutableListOf("before")
        val service = defaultWrapper<LocalService>(EchoHandler(), events::clear)
        assertTrue(events.isEmpty())
        assertEquals("reference", service.echo("reference"))
    }

    @Test fun separatelyCompiledWrapper() {
        var calls = 0
        val service = externalWrapper<ExternalService>(EchoHandler()) { calls++ }
        assertIs<_ExternalServiceProxy>(service)
        assertEquals("dependency", service.echo("dependency"))
        assertEquals(1, calls)
    }
}
