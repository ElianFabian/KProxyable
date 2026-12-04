package consumer

import kotlin.test.*

// Binary inspection only; proxy creation itself does not use reflection.
class ArtifactProtocolTest {
    @Test fun exportedBridgeHasVersionedNameAndFactoryParameter() {
        val owner = Class.forName("artifact.wrapper.ArtifactLibraryWrapperKt")
        val bridge = owner.declaredMethods.single { it.name.startsWith("__kproxy_v1_artifactLibraryWrapper_") }
        assertTrue(Regex("__kproxy_v1_artifactLibraryWrapper_[0-9a-f]{64}").matches(bridge.name))
        assertEquals(3, bridge.parameterCount)
        println("KPROXY_BRIDGE_NAME:${bridge.name}")
    }
}
