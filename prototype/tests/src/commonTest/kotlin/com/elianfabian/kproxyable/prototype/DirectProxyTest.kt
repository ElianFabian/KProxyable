package com.elianfabian.kproxyable.prototype

import com.elianfabian.kproxyable.*
import kotlin.test.*

@KProxyable
interface LocalService { fun echo(value: String): String }
@KProxyable
interface Repository<T> { fun echo(value: T): T }

class EchoHandler : ProxyHandler {
    override fun onCall(function: FunctionDescriptor, args: List<Any?>): Any? = args.single()
    override suspend fun onSuspendCall(function: FunctionDescriptor, args: List<Any?>): Any? = args.single()
    override fun onGetProperty(property: PropertyDescriptor): Any? = null
    override fun onSetProperty(property: PropertyDescriptor, value: Any?) {}
    override fun onEquals(other: Any?): Boolean = this === other
    override fun onHashCode(): Int = 7
    override fun onToString(): String = "echo"
}

class Namespace {
    @KProxyable
    interface Nested { fun echo(value: String): String }
}
@KProxyable
interface BoundedRepository<T : CharSequence> { fun echo(value: T): T }

typealias StringRepository = Repository<String>

class DirectProxyTest {
    @Test fun nestedInterface() {
        assertEquals("nested type", proxy<Namespace.Nested>(EchoHandler()).echo("nested type"))
    }
    @Test fun boundedGenericAndStar() {
        assertEquals("bound", proxy<BoundedRepository<String>>(EchoHandler()).echo("bound"))
        assertEquals("echo", proxy<BoundedRepository<*>>(EchoHandler()).toString())
    }

    @Test fun starProjection() {
        val service = proxy<Repository<*>>(EchoHandler())
        assertEquals("echo", service.toString())
    }
    @Test fun expandedAlias() {
        assertEquals("alias", proxy<StringRepository>(EchoHandler()).echo("alias"))
    }

    @Test fun handlerFailureKeepsItsIdentityAndIsEvaluatedOnce() {
        var calls = 0
        val expected = IllegalStateException("handler creation")
        val actual = assertFailsWith<IllegalStateException> {
            proxy<LocalService>(run { calls++; throw expected })
        }
        assertSame(expected, actual)
        assertEquals(1, calls)
    }
    @Test fun customFactoryIsStillDispatchedVirtually() {
        var calls = 0
        val service = object : LocalService { override fun echo(value: String) = value }
        val factory = object : KProxyFactory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : Any> createProxy(handler: ProxyHandler, classifier: kotlin.reflect.KClass<T>): T {
                calls++
                return service as T
            }
        }
        assertSame(service, factory.create<LocalService>(EchoHandler()))
        assertEquals(1, calls)
    }
    @Test fun localGeneratedImplementation() {
        val service = proxy<LocalService>(EchoHandler())
        assertEquals("local", service.echo("local"))
    }
    @Test fun dependencyGeneratedImplementation() {
        val service = proxy<ExternalService>(EchoHandler())
        assertIs<_ExternalServiceProxy>(service)
        assertEquals("external", service.echo("external"))
    }
    @Test fun genericImplementationAndHandlerEvaluatedOnce() {
        var evaluations = 0
        val service = proxy<Repository<String>>(run { evaluations++; EchoHandler() })
        assertEquals("generic", service.echo("generic"))
        assertEquals(1, evaluations)
    }
}
