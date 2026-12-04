@file:Suppress("OPT_IN_USAGE", "OPT_IN_USAGE_ERROR")
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.google.devtools.ksp")
    id("io.github.elianfabian.kproxyable")
    id("io.github.elianfabian.kproxyable.compiler")
}
val registries = providers.gradleProperty("registries").orElse("false").map(String::toBoolean)
kproxyable { generateRegistries.set(registries) }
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
        commonMain.dependencies {
            if (providers.gradleProperty("usePublishedLibrary").orNull == "true") {
                implementation("fixture:library:1.0-${providers.gradleProperty("kotlinVersion").get()}")
            } else implementation(project(":library"))
        }
        commonTest.dependencies { implementation(kotlin("test")) }
        if (registries.get() || providers.gradleProperty("forceRegistryDeclaration").orNull == "true") {
            commonMain.get().kotlin.srcDir("src/withRegistry/kotlin")
        }
        if (registries.get()) {
            commonTest.get().kotlin.srcDir("src/withRegistryTest/kotlin")
        }
    }
}
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    if (providers.gradleProperty("kotlinVersion").orElse("2.4.21").get() != "2.0.0") compilerOptions.freeCompilerArgs.add("-Xverify-ir=error")
}
