pluginManagement {
    val release = providers.gradleProperty("kproxyableVersion").orElse(
        file("../../gradle.metadata.properties").readLines().single { it.startsWith("version=") }.substringAfter('=').trim()
    ).get()
    repositories {
        maven { url = uri(providers.gradleProperty("integrationRepository").orElse("../../build/integration-repository").get()) }
        gradlePluginPortal(); mavenCentral()
    }
    plugins {
        id("org.jetbrains.kotlin.multiplatform") version providers.gradleProperty("kotlinVersion").orElse("2.4.21").get()
        id("io.github.elianfabian.kproxyable.compiler") version release
    }
}
dependencyResolutionManagement {
    repositories {
        maven { url = uri(providers.gradleProperty("integrationRepository").orElse("../../build/integration-repository").get()) }
        mavenCentral()
    }
}
rootProject.name = "KProxyableCompilerGuard"
