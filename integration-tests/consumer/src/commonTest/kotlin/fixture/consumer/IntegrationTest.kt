package fixture.consumer

import com.elianfabian.kproxyable.*
import fixture.library.*
import kotlin.coroutines.*
import kotlin.test.*

class RecordingHandler : ProxyHandler {
    var enabled = false
    var last: FunctionDescriptor? = null
    override fun onCall(function: FunctionDescriptor, args: List<Any?>): Any? {
        last = function
        return when (function.name) {
            "sum" -> (args[0] as Int) + (args[1] as Int)
            "callback" -> (args[0] as (Int) -> String)(7)
            "plain", "receiver", "suspended", "nested", "named" -> Unit
            else -> args.single()
        }
    }
    override suspend fun onSuspendCall(function: FunctionDescriptor, args: List<Any?>): Any? { last = function; return args.single() }
    override fun onGetProperty(property: PropertyDescriptor): Any? = enabled
    override fun onSetProperty(property: PropertyDescriptor, value: Any?) { enabled = value as Boolean }
    override fun onEquals(other: Any?) = this === other
    override fun onHashCode() = 7
    override fun onToString() = "recording"
}
class IntegrationTest {
    @Test fun handlerIsEvaluatedOnce() {
        var evaluations = 0
        val service = proxy<LocalService>(run { evaluations++; RecordingHandler() })
        assertEquals(1, evaluations)
        assertEquals("once", service.echo("once"))
    }
    @Test fun handlerCreationFailureIsPreserved() {
        val expected = IllegalStateException("handler creation")
        val actual = assertFailsWith<IllegalStateException> {
            proxy<LocalService>(throw expected)
        }
        assertSame(expected, actual)
    }
    @Test fun ownModuleGeneratedProxy() { assertIs<_LocalServiceProxy>(local(RecordingHandler())); assertEquals("local", local(RecordingHandler()).echo("local")) }
    @Test fun libraryGeneratedProxy() { assertIs<_ServiceProxy>(proxy<Service>(RecordingHandler())) }
    @Test fun inheritedMemberSubstitution() {
        val handler = RecordingHandler(); assertEquals("inherited", proxy<Service>(handler).echo("inherited"))
        assertEquals(String::class, handler.last!!.returnType.classifier)
    }
    @Test fun interceptionAndProperties() {
        val service = proxy<Service>(RecordingHandler()); service.enabled = true
        assertTrue(service.enabled); assertEquals(9, service.sum(4, 5)); assertEquals("callback7", service.callback { "callback$it" })
    }
    @Test fun genericProxy() { assertEquals("generic", proxy<Box<String>>(RecordingHandler()).echo("generic")) }
    @Test fun exportedInlineWrapper() { assertEquals("wrapper", intercepted<Service>(RecordingHandler()).echo("wrapper")) }
    @Test fun annotatedExportedWrapper() { assertEquals("decorated", decorated<Service>(RecordingHandler()).echo("decorated")) }
    @Test fun exportedGetterAndOperator() {
        val input = Pair<ProxyHandler, Service?>(RecordingHandler(), null)
        assertEquals("getter", input.intercepted.echo("getter"))
        val other: Service = Builder()(RecordingHandler()); assertEquals("operator", other.echo("operator"))
    }
    @Test fun deferredCreatesFreshInstances() { val create = deferred<Service>(RecordingHandler()); assertNotSame(create(), create()) }
    @Test fun definitelyNonNullType() {
        val handler = RecordingHandler(); assertEquals("nonnull", proxy<Service>(handler).nonNull<String?>("nonnull"))
        assertEquals(TypeNullability.NOT_NULL, handler.last!!.returnType.nullability)
        assertNotNull(handler.last!!.returnType.typeParameter)
    }
    @Test fun functionAnnotationHomonymIsPreserved() {
        val handler = RecordingHandler(); proxy<Shapes>(handler).named { "named" }
        val type = handler.last!!.parameters[0].type
        assertFalse(type.functionFlags!!.hasReceiver)
        assertTrue(type.annotations.any { it is fixture.library.ExtensionFunctionType })
        assertTrue(type.functionType!!.parameters[0].annotations.none { it is ParameterName })
    }
    @Test fun functionTypeMetadata() {
        val handler = RecordingHandler(); val shapes = proxy<Shapes>(handler)
        shapes.plain { "plain" }; val plain = handler.last!!.parameters[0].type
        assertNotNull(plain.functionType); assertFalse(plain.functionFlags!!.isSuspend)
        shapes.suspended { "suspend" }; assertTrue(handler.last!!.parameters[0].type.functionFlags!!.isSuspend)
        shapes.receiver { true }; assertTrue(handler.last!!.parameters[0].type.functionFlags!!.hasReceiver)
        shapes.nested { }; assertNotNull(handler.last!!.parameters[0].type.functionType)
    }
    @Test fun suspendDispatch() {
        var result: Result<String>? = null
        val block: suspend () -> String = { proxy<Service>(RecordingHandler()).request("suspend") }
        block.startCoroutine(object : Continuation<String> { override val context = EmptyCoroutineContext; override fun resumeWith(value: Result<String>) { result = value } })
        assertEquals("suspend", assertNotNull(result).getOrThrow())
    }
    @Test fun directCallsCreateFreshInstances() { assertNotSame(proxy<LocalService>(RecordingHandler()), proxy<LocalService>(RecordingHandler())) }

}
