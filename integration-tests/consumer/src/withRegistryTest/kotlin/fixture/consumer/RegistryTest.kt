package fixture.consumer
import com.elianfabian.kproxyable.*
import fixture.library.Service
import kotlin.test.*
class RegistryTest {
    @Test fun localAndDependencyDiscovery() {
        assertEquals("legacy", Registry.create<Service>(RecordingHandler()).echo("legacy"))
        assertEquals("local", Registry.create<LocalService>(RecordingHandler()).echo("local"))
    }
}
