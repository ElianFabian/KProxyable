@file:OptIn(ExperimentalWasmDsl::class)

import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

plugins {
	id("org.jetbrains.kotlin.multiplatform")
	id("com.vanniktech.maven.publish")
}

kotlin {
	explicitApi()
	jvmToolchain(21)

	jvm { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8) }

	js {
		browser()
		nodejs()
	}
	wasmJs {
		browser()
		nodejs()
	}

	iosX64()
	iosArm64()
	iosSimulatorArm64()
	macosX64()
	macosArm64()
	tvosX64()
	tvosArm64()
	tvosSimulatorArm64()
	watchosX64()
	watchosArm64()
	watchosSimulatorArm64()
	watchosDeviceArm64()
	linuxX64()
	linuxArm64()
	mingwX64()

	sourceSets {
        // Keep the published minimum at 2.0.0. A transitive 2.0.21 stdlib can
        // break Kotlin 2.0.0's experimental Wasm browser interop even though
        // the runtime itself uses no newer standard-library API.
        commonMain.dependencies { implementation(kotlin("stdlib", "2.0.0")) }
		val nonJvmMain by creating {
			dependsOn(commonMain.get())
		}

		jsMain.get().dependsOn(nonJvmMain)
		wasmJsMain.get().dependsOn(nonJvmMain)

		// Link all native targets to nonJvmMain dynamically
		targets.all {
			if (platformType == KotlinPlatformType.native) {
				compilations.getByName("main").defaultSourceSet.dependsOn(nonJvmMain)
			}
		}
	}
}

tasks.named<Jar>("jvmJar") {
	from("kproxyable.pro") {
		into("META-INF/proguard")
	}
}
