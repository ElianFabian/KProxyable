pluginManagement {
    val sdk = providers.gradleProperty("kotlinVersion").orElse("2.4.21").get()
    val kspVersion = providers.gradleProperty("kspVersion").orElse("2.3.15").get()
    val release = providers.gradleProperty("kproxyableVersion").orElse(
        file("../gradle.metadata.properties").readLines().single { it.startsWith("version=") }.substringAfter('=').trim()
    ).get()
    repositories {
        maven { url = uri(providers.gradleProperty("integrationRepository").orElse("../build/integration-repository").get()) }
        gradlePluginPortal(); mavenCentral()
    }
    plugins {
        id("org.jetbrains.kotlin.multiplatform") version sdk
        id("com.google.devtools.ksp") version kspVersion
        id("io.github.elianfabian.kproxyable") version release
        id("io.github.elianfabian.kproxyable.compiler") version release
    }
}
dependencyResolutionManagement {
    repositories {
        maven { url = uri(providers.gradleProperty("integrationRepository").orElse("../build/integration-repository").get()) }
        mavenCentral()
    }
}
rootProject.name = "KProxyableIntegration"
include(":library", ":consumer", ":without-ksp")
if (providers.gradleProperty("benchmark").orNull == "true") include(":benchmark")
