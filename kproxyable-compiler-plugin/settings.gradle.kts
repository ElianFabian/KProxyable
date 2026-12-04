pluginManagement {
    plugins { id("org.jetbrains.kotlin.jvm") version providers.gradleProperty("kproxyable.compiler.kotlinVersion").orElse("2.0.21").get() }
    repositories { gradlePluginPortal(); mavenCentral() }
}
dependencyResolutionManagement { repositories { mavenCentral() } }
rootProject.name = "kproxyable-compiler-plugin"
