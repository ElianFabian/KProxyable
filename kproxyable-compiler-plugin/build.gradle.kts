import java.util.Properties
import com.vanniktech.maven.publish.SonatypeHost
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("com.vanniktech.maven.publish") version "0.30.0"
}
val release = Properties().apply { file("../gradle.metadata.properties").reader(Charsets.UTF_8).use(::load) }
val sdk = providers.gradleProperty("kproxyable.compiler.kotlinVersion").orElse("2.0.21").get()
val api = sdk.split('.').let { KotlinVersion(it[0].toInt(), it[1].toInt()) }
group = release.getProperty("group")
version = release.getProperty("version")
val adapters = listOf(
    if (api >= KotlinVersion(2, 4)) "annotations-modern" else "annotations-legacy",
    if (api >= KotlinVersion(2, 3)) "registrar-modern" else "registrar-legacy",
    if (api >= KotlinVersion(2, 3)) "lookup-modern" else "lookup-legacy",
    if (api >= KotlinVersion(2, 2)) "unified-parameters" else "classic-parameters",
    if (api >= KotlinVersion(2, 1)) "modern" else "legacy",
)
kotlin {
    jvmToolchain(21)
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    if (api >= KotlinVersion(2, 4)) compilerOptions.optIn.add("org.jetbrains.kotlin.config.MessageCollectorAccess")
    sourceSets.main { kotlin.srcDirs(adapters.map { "compat/$it" }) }
}
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-compiler-embeddable:$sdk")
    compileOnly(kotlin("stdlib"))
}
tasks.jar {
    archiveBaseName.set("kproxyable-compiler-plugin-kotlin-$sdk")
    manifest.attributes["KProxyable-Kotlin-Compiler"] = sdk
    manifest.attributes["KProxyable-Bridge-Protocol"] = "1"
}
mavenPublishing {
    coordinates(group.toString(), "kproxyable-compiler-plugin-kotlin-$sdk", version.toString())
    publishToMavenCentral(SonatypeHost.CENTRAL_PORTAL, automaticRelease = true)
    signAllPublications()
    pom {
        name.set("KProxyable compiler plugin for Kotlin $sdk")
        description.set("Direct proxy construction for KProxyable; compiled against Kotlin $sdk.")
        url.set(release.getProperty("POM_URL"))
        licenses { license { name.set("MIT License"); url.set("https://opensource.org/licenses/MIT") } }
        developers { developer { id.set(release.getProperty("POM_DEVELOPER_ID")); name.set(release.getProperty("POM_DEVELOPER_NAME")); email.set(release.getProperty("POM_DEVELOPER_EMAIL")) } }
        scm { url.set(release.getProperty("POM_SCM_URL")); connection.set(release.getProperty("POM_SCM_CONNECTION")); developerConnection.set(release.getProperty("POM_SCM_DEV_CONNECTION")) }
    }
}
