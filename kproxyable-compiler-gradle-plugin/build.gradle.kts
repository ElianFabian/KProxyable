import java.util.Properties
plugins { `kotlin-dsl`; `java-gradle-plugin`; id("com.gradle.plugin-publish") version "2.0.0" }
val release = Properties().apply { file("../gradle.metadata.properties").reader(Charsets.UTF_8).use(::load) }
group = release.getProperty("group")
version = release.getProperty("version")
repositories { mavenCentral(); gradlePluginPortal() }
dependencies { compileOnly("org.jetbrains.kotlin:kotlin-gradle-plugin:2.0.21") }
gradlePlugin {
    website.set(release.getProperty("POM_URL"))
    vcsUrl.set(release.getProperty("POM_SCM_URL"))
    plugins.register("compiler") {
        id = "io.github.elianfabian.kproxyable.compiler"
        implementationClass = "com.elianfabian.kproxyable.compiler.gradle.KProxyableCompilerPlugin"
        displayName = "KProxyable Direct Proxy Compiler Plugin"
        description = "Creates KProxyable proxies directly, including inline wrappers across KMP libraries."
        tags.set(listOf("kotlin", "multiplatform", "proxy", "compiler-plugin"))
    }
}
val constants by tasks.registering {
    val output = layout.buildDirectory.dir("generated/constants")
    inputs.property("version", project.version.toString()); inputs.property("group", project.group.toString())
    outputs.dir(output)
    doLast {
        val file = output.get().file("com/elianfabian/kproxyable/compiler/gradle/Release.kt").asFile
        file.parentFile.mkdirs()
        file.writeText("""
            package com.elianfabian.kproxyable.compiler.gradle
            internal object Release {
                const val GROUP = "${project.group}"
                const val VERSION = "${project.version}"
            }
        """.trimIndent())
    }
}
kotlin.sourceSets.main { kotlin.srcDir(constants) }
