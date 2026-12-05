pluginManagement {
    includeBuild("kproxyable-compiler-gradle-plugin")
    if (providers.gradleProperty("kproxyable.prototype").orNull == "true") includeBuild("prototype/gradle-plugin")
	includeBuild("kproxyable-gradle-plugin")
	repositories {
		mavenLocal()
		google()
		mavenCentral()
		gradlePluginPortal()
	}
}

dependencyResolutionManagement {
	repositories {
		mavenLocal()
		google()
		mavenCentral()
	}
}

rootProject.name = "KProxyable"

include(":kproxyable-processor")
include(":kproxyable-runtime")
include(":sample-common")
include(":sample-jvm")
include(":sample-js")
include(":sample-wasmjs")
include(":sample-kmp")

// Experimental compiler plugin: excluded from normal builds and publication.
if (providers.gradleProperty("kproxyable.prototype").orNull == "true") {
    include(":prototype-compiler", ":prototype-api", ":prototype-tests")
    project(":prototype-compiler").projectDir = file("prototype/compiler")
    project(":prototype-api").projectDir = file("prototype/api")
    project(":prototype-tests").projectDir = file("prototype/tests")
}

// Build the production compiler locally when running samples without published artifacts.
val libraryKotlin = java.util.Properties().apply {
    file("gradle.metadata.properties").reader(Charsets.UTF_8).use(::load)
}.getProperty("kotlin")
includeBuild("kproxyable-compiler-plugin") {
    dependencySubstitution {
        substitute(module("io.github.elianfabian:kproxyable-compiler-plugin-kotlin-$libraryKotlin"))
            .using(project(":"))
    }
}
