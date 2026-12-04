@file:Suppress("OPT_IN_USAGE", "OPT_IN_USAGE_ERROR")
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.google.devtools.ksp")
    id("io.github.elianfabian.kproxyable")
    id("io.github.elianfabian.kproxyable.compiler")
    `maven-publish`
}
group = "fixture"
version = "1.0-${providers.gradleProperty("kotlinVersion").orElse("2.4.21").get()}"
publishing.repositories.maven {
    name = "Fixture"
    url = uri(providers.gradleProperty("integrationRepository").orElse("../../build/integration-repository").get())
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
        commonMain.dependencies { api("io.github.elianfabian:kproxyable-runtime:${providers.gradleProperty("kproxyableVersion").orElse(rootProject.version.toString()).get()}") }
        commonTest.dependencies { implementation(kotlin("test")) }

    }
}
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    if (providers.gradleProperty("kotlinVersion").orElse("2.4.21").get() != "2.0.0") compilerOptions.freeCompilerArgs.add("-Xverify-ir=error")
}
