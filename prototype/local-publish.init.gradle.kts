import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.plugins.signing.Sign

allprojects {
    afterEvaluate {
        if (name == "kproxyable-runtime" || name == "prototype-api") {
            group = "com.elianfabian.kproxyable.probe"
            version = "0.0.0-local"
            extensions.configure<PublishingExtension> {
                repositories.maven {
                    name = "PrototypeProbe"
                    url = uri(rootProject.layout.buildDirectory.dir("prototype-maven-repository"))
                }
                publications.withType<MavenPublication>().configureEach {
                    groupId = "com.elianfabian.kproxyable.probe"
                    version = "0.0.0-local"
                }
            }
            tasks.withType<Sign>().configureEach { enabled = false }
        }
    }
}
