import org.gradle.api.provider.Property
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("io.github.elianfabian.kproxyable.compiler")
}
providers.gradleProperty("compilerVersionOverride").orNull?.let { override ->
    val getter = kotlin.javaClass.methods.single { it.name == "getCompilerVersion" && it.parameterCount == 0 }
    @Suppress("UNCHECKED_CAST")
    val version = getter.invoke(kotlin) as Property<String>
    version.set(override)
}
kotlin {
    jvmToolchain(21)
    jvm()
    val host = System.getProperty("os.name")
    when {
        host.startsWith("Windows") -> mingwX64()
        host == "Linux" -> linuxX64()
        host == "Mac OS X" -> macosArm64()
    }
}
