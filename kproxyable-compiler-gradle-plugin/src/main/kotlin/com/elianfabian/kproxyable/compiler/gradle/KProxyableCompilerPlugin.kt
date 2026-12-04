package com.elianfabian.kproxyable.compiler.gradle

import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.*

/** Optional IR integration. The KSP/registry plugin retains its independent default behavior. */
class KProxyableCompilerPlugin : KotlinCompilerPluginSupportPlugin {
    private lateinit var project: Project
    override fun apply(target: Project) {
        project = target
        target.plugins.withId("org.jetbrains.kotlin.multiplatform") {
            // Reading compilerVersion finalizes that KGP property. Leave the DSL
            // configurable until a concrete compilation selects its artifact.
            requireSupported(target.getKotlinPluginVersion())
            target.extensions.getByType(KotlinMultiplatformExtension::class.java).apply {
                compilerOptions.optIn.addAll(MARKERS)
                sourceSets.getByName("commonMain").dependencies { implementation(runtimeDependency()) }
            }
        }
        target.plugins.withId("org.jetbrains.kotlin.jvm") {
            requireSupported(target.getKotlinPluginVersion())
            target.extensions.getByType(KotlinJvmProjectExtension::class.java).compilerOptions.optIn.addAll(MARKERS)
            target.dependencies.add("implementation", runtimeDependency())
        }
        target.configurations.configureEach {
            val local = target.rootProject.findProject(":prototype-compiler")
            if (local != null) resolutionStrategy.dependencySubstitution {
                substitute(module("${Release.GROUP}:kproxyable-compiler-plugin-kotlin-${target.getKotlinPluginVersion()}"))
                    .using(project(":prototype-compiler"))
            }
        }
    }
    private fun runtimeDependency(): Any = project.rootProject.findProject(":kproxyable-runtime")
        ?: "${Release.GROUP}:kproxyable-runtime:${Release.VERSION}"

    // Newer KGP exposes the actual compiler provider; older KGP uses its bundled compiler.
    private fun compilerVersion(): String {
        val extension = project.extensions.findByName("kotlin")
        val getter = extension?.javaClass?.methods?.firstOrNull { it.name == "getCompilerVersion" && it.parameterCount == 0 }
        if (getter != null) {
            val provider = getter.invoke(extension) as? Provider<*>
                ?: error("KProxyable: unsupported Kotlin compilerVersion provider")
            return provider.get().toString()
        }
        return project.getKotlinPluginVersion()
    }
    private fun nativeVersion(): String = project.providers.gradleProperty("kotlin.native.version").orNull
        ?: project.getKotlinPluginVersion()
    private fun requireBundledCompiler(native: Boolean = false): String {
        val bundled = project.getKotlinPluginVersion()
        val actual = if (native) nativeVersion() else compilerVersion()
        requireSupported(bundled)
        require(actual == bundled) {
            "KProxyable compiler: compiler version overrides are not supported ($actual with Kotlin Gradle plugin $bundled); use its bundled compiler."
        }
        if (native) require(project.providers.gradleProperty("kotlin.native.home").orNull == null) {
            "KProxyable compiler: custom kotlin.native.home distributions are not supported; use the bundled Native compiler."
        }
        return actual
    }
    private fun requireSupported(version: String) {
        require(version in SUPPORTED) { "KProxyable compiler: Kotlin compiler $version is not supported; supported: ${SUPPORTED.joinToString()}" }
    }
    override fun isApplicable(kotlinCompilation: KotlinCompilation<*>): Boolean {
        if (kotlinCompilation.target.platformType == KotlinPlatformType.common) return false
        requireBundledCompiler(kotlinCompilation.target.platformType == KotlinPlatformType.native)
        return true
    }
    override fun getCompilerPluginId(): String = "com.elianfabian.kproxyable.prototype"
    private fun artifact(version: String): SubpluginArtifact {
        requireSupported(version)
        return SubpluginArtifact(Release.GROUP, "kproxyable-compiler-plugin-kotlin-$version", Release.VERSION)
    }
    override fun getPluginArtifact(): SubpluginArtifact = artifact(requireBundledCompiler())
    override fun getPluginArtifactForNative(): SubpluginArtifact = artifact(requireBundledCompiler(native = true))
    override fun applyToCompilation(kotlinCompilation: KotlinCompilation<*>): Provider<List<SubpluginOption>> {
        kotlinCompilation.compilerOptions.options.optIn.addAll(MARKERS)
        return project.provider { emptyList() }
    }
    companion object {
        val SUPPORTED = setOf("2.0.0", "2.0.21", "2.1.21", "2.2.21", "2.3.21", "2.4.21")
        val MARKERS = listOf("com.elianfabian.kproxyable.ProxyCompilerRequired")
    }
}
