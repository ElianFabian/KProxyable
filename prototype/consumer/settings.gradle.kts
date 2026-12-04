pluginManagement {
    includeBuild("../gradle-plugin")
    plugins {
        id("org.jetbrains.kotlin.multiplatform") version providers.gradleProperty("prototype.kotlinVersion").orElse("2.0.21").get()
    }
    repositories { gradlePluginPortal(); mavenCentral() }
}
dependencyResolutionManagement { repositories {
    maven { url = uri(file(providers.gradleProperty("prototypeArtifacts").get()).resolve("repository")) }
    mavenCentral()
} }
rootProject.name = "KProxyableArtifactConsumer"
