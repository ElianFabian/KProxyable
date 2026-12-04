// The experimental Wasm opt-in annotation moved packages between Kotlin 2.0 patches.
@file:Suppress("OPT_IN_USAGE", "OPT_IN_USAGE_ERROR")

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("io.github.elianfabian.kproxyable.prototype")
}
val artifactsDir = providers.gradleProperty("prototypeArtifacts").map { file(it) }
kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs() }
    wasmJs { nodejs() }
    mingwX64()
    sourceSets {
        commonTest.dependencies { implementation(kotlin("test")) }
        listOf("jvm", "js", "wasmJs", "mingwX64").forEach { target ->
            getByName("${target}Main").dependencies {
                val extension = if (target == "jvm") "jar" else "klib"
                implementation(files(artifactsDir.map { it.resolve("runtime-$target.$extension") }))
                implementation(files(artifactsDir.map { it.resolve("api-$target.$extension") }))
            }
        }

    }
}
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    // Kotlin 2.0.0 does not support -Xverify-ir=error; it still runs the contract tests.
    if (project.providers.gradleProperty("prototype.kotlinVersion").orElse("2.0.21").get() != "2.0.0") {
        compilerOptions.freeCompilerArgs.add("-Xverify-ir=error")
    }
}

val revision = providers.gradleProperty("wrapperRevision").orElse("v1")
val wrapperSource = layout.buildDirectory.dir("generated/wrapper")
val generateWrapper by tasks.registering {
    inputs.property("revision", revision)
    outputs.dir(wrapperSource)
    doLast {
        val output = wrapperSource.get().file("ArtifactLibraryWrapper.kt").asFile
        output.parentFile.mkdirs()
        val source = """
            package artifact.wrapper
            import com.elianfabian.kproxyable.ProxyHandler
            import com.elianfabian.kproxyable.prototype.externalWrapper
            public inline fun <reified T : Any> artifactLibraryWrapper(handler: ProxyHandler, before: (String) -> Unit): T {
                before("REVISION_TOKEN")
                return externalWrapper<T>(handler) { before("inner") }
            }
        """.trimIndent().replace("REVISION_TOKEN", revision.get())
        output.writeText(if (revision.get() == "v2") source.replace("handler", "renamedHandler").replace("before", "action") else source)
    }
}
kotlin.sourceSets.commonMain.get().kotlin.srcDir(wrapperSource)
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach { dependsOn(generateWrapper) }

// Compatibility probes intentionally change the Kotlin/JS toolchain in the same fixture.
rootProject.plugins.withType<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin> {
    rootProject.the<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension>().apply {
        yarnLockMismatchReport = org.jetbrains.kotlin.gradle.targets.js.yarn.YarnLockMismatchReport.NONE
        yarnLockAutoReplace = true
    }
}

kotlin.sourceSets.commonMain.get().kotlin.srcDir("../wrapper-contract/src/commonMain/kotlin")
