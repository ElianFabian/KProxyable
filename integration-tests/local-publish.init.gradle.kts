import org.gradle.api.publish.PublishingExtension
import org.gradle.plugins.signing.Sign
allprojects {
    afterEvaluate {
        extensions.findByType(PublishingExtension::class.java)?.repositories?.maven {
            name = "Integration"
            url = uri(providers.gradleProperty("kproxyable.integration.repository").get())
        }
        tasks.withType<Sign>().configureEach { enabled = false }
    }
}
