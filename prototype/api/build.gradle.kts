plugins {
    id("maven-publish")
    id("org.jetbrains.kotlin.multiplatform")
    id("com.google.devtools.ksp")
    id("io.github.elianfabian.kproxyable")
    id("io.github.elianfabian.kproxyable.prototype")
}
kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs(); browser { testTask { useKarma { useChromeHeadless() } } } }
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs { nodejs(); browser { testTask { useKarma { useChromeHeadless() } } } }
    mingwX64()
    if (providers.gradleProperty("prototype.linux").orNull == "true") linuxX64()
    sourceSets {
        commonMain.dependencies { api(project(":kproxyable-runtime")) }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    compilerOptions.freeCompilerArgs.add("-Xverify-ir=error")
}
