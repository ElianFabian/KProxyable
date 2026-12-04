package com.elianfabian.kproxyable.prototype.gradle

import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.jetbrains.kotlin.gradle.plugin.*
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/** Experimental wiring, isolated from the published KSP/registry plugin. */
class ProxyCompilerPlugin : KotlinCompilerPluginSupportPlugin {
    private lateinit var project: Project
    override fun apply(target: Project) {
        project = target
        // Metadata compilations do not run our IR transform, but must type-check
        // source calls to the opt-in protected API as well.
        target.plugins.withId("org.jetbrains.kotlin.multiplatform") {
            requireSupportedVersion(target)
            target.extensions.getByType(KotlinMultiplatformExtension::class.java).compilerOptions.optIn.addAll(REQUIRED_MARKERS)
        }
        target.plugins.withId("org.jetbrains.kotlin.jvm") {
            requireSupportedVersion(target)
            target.extensions.getByType(KotlinJvmProjectExtension::class.java).compilerOptions.optIn.addAll(REQUIRED_MARKERS)
        }
        if (target.rootProject.findProject(":prototype-compiler") != null) {
            target.configurations.configureEach {
                resolutionStrategy.dependencySubstitution {
                    substitute(module("$GROUP:$ARTIFACT")).using(project(":prototype-compiler"))
                }
            }
        }
    }
    private fun requireSupportedVersion(project: Project) {
        val version = project.getKotlinPluginVersion()
        require(version in SUPPORTED_VERSIONS || project.providers.gradleProperty("kproxyable.prototype.allowUntestedKotlin").orNull == "true") {
            "KProxyable prototype: Kotlin $version is not supported by this compiler artifact; supported: ${SUPPORTED_VERSIONS.joinToString()}. Set kproxyable.prototype.allowUntestedKotlin=true only for compatibility probes."
        }
    }
    override fun isApplicable(kotlinCompilation: KotlinCompilation<*>): Boolean {
        requireSupportedVersion(kotlinCompilation.target.project)
        return kotlinCompilation.target.platformType != KotlinPlatformType.common
    }
    override fun getCompilerPluginId() = "com.elianfabian.kproxyable.prototype"
    override fun getPluginArtifact(): SubpluginArtifact {
        val selected = project.providers.gradleProperty("kproxyable.prototype.compilerArtifactVersion").orNull
            ?: when (val kotlinVersion = project.getKotlinPluginVersion()) {
                "2.0.21" -> VERSION
                in SUPPORTED_VERSIONS -> "$VERSION-kotlin-$kotlinVersion"
                else -> VERSION // Explicit compatibility probes may load the baseline artifact.
            }
        return SubpluginArtifact(GROUP, ARTIFACT, selected)
    }
    override fun getPluginArtifactForNative() = getPluginArtifact()
    override fun applyToCompilation(kotlinCompilation: KotlinCompilation<*>): Provider<List<SubpluginOption>> {
        kotlinCompilation.compilerOptions.options.optIn.addAll(REQUIRED_MARKERS)
        return kotlinCompilation.target.project.provider { emptyList() }
    }

    companion object {
        val SUPPORTED_VERSIONS = setOf(
            "2.0.0",
            "2.0.21",
            "2.1.21",
            "2.2.21",
            "2.3.21",
            "2.4.21",
        )
        val REQUIRED_MARKERS = listOf("com.elianfabian.kproxyable.ProxyCompilerRequired", "com.elianfabian.kproxyable.prototype.ProxyCompilerRequired")
        const val REQUIRED_MARKER = "com.elianfabian.kproxyable.prototype.ProxyCompilerRequired"
        const val GROUP = "io.github.elianfabian.kproxyable.prototype"
        const val ARTIFACT = "compiler-plugin"
        const val VERSION = "1.0-prototype"
    }
}
