package com.elianfabian.kproxyable

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

/** Configures KSP generation and aligns runtime and processor dependencies. */
class KProxyablePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.plugins.withId("com.google.devtools.ksp") {
            project.plugins.withId("org.jetbrains.kotlin.multiplatform") {
                val kotlin = project.extensions.getByType(KotlinMultiplatformExtension::class.java)
                kotlin.sourceSets.getByName("commonMain").dependencies {
                    implementation(project.kproxyDependency("runtime"))
                }
                kotlin.targets.configureEach {
                    if (platformType == KotlinPlatformType.common) return@configureEach
                    val suffix = name.replaceFirstChar { it.uppercase() }
                    project.dependencies.add("ksp$suffix", project.kproxyDependency("processor"))
                    compilations.configureEach {
                        if (name == "test") {
                            project.dependencies.add("ksp${suffix}Test", project.kproxyDependency("processor"))
                        }
                    }
                }
            }
        }
    }

    private fun Project.kproxyDependency(module: String): Any =
        rootProject.findProject(":kproxyable-$module")
            ?: "${BuildConstants.GROUP}:kproxyable-$module:${BuildConstants.VERSION}"
}
