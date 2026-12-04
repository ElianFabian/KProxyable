plugins {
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

kotlin.sourceSets.commonMain.get().dependencies { api(project(":prototype-api")) }


// Exercise the optimizer separately; the regular Native test binary uses DEBUG.
if (providers.gradleProperty("prototype.optimized").orNull == "true") {
    kotlin.targets.withType<org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTargetWithHostTests>().configureEach {
        binaries.test("optimized", listOf(org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType.RELEASE))
        testRuns.create("optimized") {
            setExecutionSourceFrom(binaries.getTest("optimized", org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType.RELEASE))
        }
    }
}
