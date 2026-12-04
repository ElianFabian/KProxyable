plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("io.github.elianfabian.kproxyable.compiler") apply false
}
if (providers.gradleProperty("disableCompiler").orNull != "true") apply(plugin = "io.github.elianfabian.kproxyable.compiler")
kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs(); browser { testTask { useKarma { useChromeHeadless() } } } }
    wasmJs { nodejs(); browser { testTask { useKarma { useChromeHeadless() } } } }
    val host = System.getProperty("os.name")
    when {
        host.startsWith("Windows") -> mingwX64()
        host == "Linux" -> linuxX64()
        host == "Mac OS X" -> { macosArm64(); iosSimulatorArm64() }
    }
    sourceSets {
        providers.gradleProperty("negativeSource").orNull?.let { commonMain.get().kotlin.srcDir(it) }
        commonMain.dependencies {
            implementation("fixture:library:1.0-${providers.gradleProperty("kotlinVersion").orElse("2.4.21").get()}")
        }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    if (providers.gradleProperty("kotlinVersion").orElse("2.4.21").get() != "2.0.0") compilerOptions.freeCompilerArgs.add("-Xverify-ir=error")
}
