@file:Suppress("OPT_IN_USAGE", "OPT_IN_USAGE_ERROR")
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("io.github.elianfabian.kproxyable.prototype")
}
kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs() }
    wasmJs { nodejs() }
    mingwX64()
    sourceSets {
        commonMain.dependencies { api("com.elianfabian.kproxyable.probe:published-wrapper:0.0.0-local") }
        commonTest.dependencies { implementation(kotlin("test")) }
        commonTest.get().kotlin.srcDir("../consumer/src/commonTest/kotlin")
        getByName("jvmTest").kotlin.srcDir("../consumer/src/jvmTest/kotlin")
    }
}
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    // Kotlin 2.0.0 does not support -Xverify-ir=error; it still runs the contract tests.
    if (project.providers.gradleProperty("prototype.kotlinVersion").orElse("2.0.21").get() != "2.0.0") {
        compilerOptions.freeCompilerArgs.add("-Xverify-ir=error")
    }
}

// Resolve every compile classpath and assert that all three libraries come from Maven variants.
tasks.register("verifyPublishedDependencies") {
    doLast {
        kotlin.targets.filter { it.name != "metadata" }.forEach { target ->
            val compilation = target.compilations.getByName("main")
            val components = configurations.getByName(compilation.compileDependencyConfigurationName)
                .incoming.resolutionResult.allComponents.mapNotNull { it.moduleVersion }
                .filter { it.group == "com.elianfabian.kproxyable.probe" }
            listOf("prototype-api", "kproxyable-runtime", "published-wrapper").forEach { artifact ->
                check(components.any { (it.name == artifact || it.name.startsWith("$artifact-")) && it.version == "0.0.0-local" }) {
                    "Missing published $artifact for ${target.name}: $components"
                }
            }
            println("PUBLISHED_VARIANTS:${target.name}:$components")
        }
    }
}


rootProject.plugins.withType<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin> {
    rootProject.the<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension>().apply {
        yarnLockMismatchReport = org.jetbrains.kotlin.gradle.targets.js.yarn.YarnLockMismatchReport.NONE
        yarnLockAutoReplace = true
    }
}
