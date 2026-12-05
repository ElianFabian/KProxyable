package fixture

import com.elianfabian.kproxyable.*
import fixture.library.*
import kotlin.test.*

class NoKspTest {
    private val handler = object : ProxyHandler {
        override fun onCall(function: FunctionDescriptor, args: List<Any?>): Any? = args.single()
        override suspend fun onSuspendCall(function: FunctionDescriptor, args: List<Any?>): Any? = args.single()
        override fun onGetProperty(property: PropertyDescriptor): Any? = false
        override fun onSetProperty(property: PropertyDescriptor, value: Any?) = Unit
        override fun onEquals(other: Any?) = false
        override fun onHashCode() = 0
        override fun onToString() = "without-ksp"
    }
    @Test fun directFromPublishedLibrary() {
        val service = KProxy.create<Service>(handler)
        assertIs<_ServiceProxy>(service)
        assertEquals("direct", service.echo("direct"))
    }
    @Test fun deferredWrapperFromPublishedLibrary() {
        val factory = deferred<Service>(handler)
        assertNotSame(factory(), factory())
        assertEquals("deferred", factory().echo("deferred"))
    }
}
