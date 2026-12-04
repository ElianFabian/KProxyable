pluginManagement {
    plugins { id("org.jetbrains.kotlin.jvm") version providers.gradleProperty("prototype.compilerBaseline").get() }
    repositories { gradlePluginPortal(); mavenCentral() }
}
dependencyResolutionManagement { repositories { mavenCentral() } }
rootProject.name = "compiler-plugin"
