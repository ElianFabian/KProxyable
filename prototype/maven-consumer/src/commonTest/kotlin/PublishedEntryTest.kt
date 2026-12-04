package consumer
import kotlin.test.*
class PublishedEntryTest {
    @Test fun creationInCommonMain() {
        assertEquals("common metadata", createPublished(ArtifactHandler()).echo("common metadata"))
    }
}
