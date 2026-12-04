pluginManagement {
    includeBuild("../gradle-plugin")
    plugins { id("org.jetbrains.kotlin.multiplatform") version providers.gradleProperty("prototype.kotlinVersion").orElse("2.0.21").get() }
    repositories { gradlePluginPortal(); mavenCentral() }
}
dependencyResolutionManagement { repositories {
    maven { url = uri("../../build/prototype-maven-repository") }
    maven { url = uri("../../build/prototype-consumer-artifacts/repository") }
    maven {
        val kotlinVersion = providers.gradleProperty("prototype.kotlinVersion").orElse("2.0.21").get()
        url = uri("../../build/prototype-consumer-artifacts-$kotlinVersion/repository")
    }
    mavenCentral()
} }
rootProject.name = "published-wrapper"
