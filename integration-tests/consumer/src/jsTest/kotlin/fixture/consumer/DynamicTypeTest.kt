package fixture.consumer

import com.elianfabian.kproxyable.*
import fixture.library.DynamicService
import kotlin.test.*

class DynamicTypeTest {
    @Test fun dynamicArgumentsAndResultsKeepTheirMetadata() {
        val handler = RecordingHandler()
        val service = KProxy.create<DynamicService>(handler)
        val input: dynamic = js("({ marker: 7 })")
        assertSame(input as Any?, service.echo(input) as Any?)
        assertNull(service.echo(null) as Any?)
        val descriptor = assertNotNull(handler.last)
        assertEquals(TypeKind.DYNAMIC, descriptor.parameters.single().type.kind)
        assertEquals(TypeKind.DYNAMIC, descriptor.returnType.kind)
        assertNull(descriptor.returnType.nullability)
    }
}
