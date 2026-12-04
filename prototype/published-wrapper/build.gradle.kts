@file:Suppress("OPT_IN_USAGE", "OPT_IN_USAGE_ERROR")
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("io.github.elianfabian.kproxyable.prototype")
    id("maven-publish")
}
kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs() }
    wasmJs { nodejs() }
    mingwX64()
    sourceSets {
        commonMain.dependencies { api("com.elianfabian.kproxyable.probe:prototype-api:0.0.0-local") }
        commonTest.dependencies { implementation(kotlin("test")) }

    }
}
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    // Kotlin 2.0.0 does not support -Xverify-ir=error; it still runs the contract tests.
    if (project.providers.gradleProperty("prototype.kotlinVersion").orElse("2.0.21").get() != "2.0.0") {
        compilerOptions.freeCompilerArgs.add("-Xverify-ir=error")
    }
}

group = "com.elianfabian.kproxyable.probe"
version = "0.0.0-local"
publishing.repositories.maven { name = "PrototypeProbe"; url = uri("../../build/prototype-maven-repository") }

rootProject.plugins.withType<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin> {
    rootProject.the<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension>().apply {
        yarnLockMismatchReport = org.jetbrains.kotlin.gradle.targets.js.yarn.YarnLockMismatchReport.NONE
        yarnLockAutoReplace = true
    }
}

kotlin.sourceSets.commonMain.get().kotlin.srcDir("../wrapper-contract/src/commonMain/kotlin")
