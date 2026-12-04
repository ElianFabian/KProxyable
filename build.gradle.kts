plugins {
	alias(libs.plugins.kotlin.jvm) apply false
	alias(libs.plugins.kotlin.multiplatform) apply false
	alias(libs.plugins.ksp) apply false
	alias(libs.plugins.maven.publish) apply false
}

// Load metadata properties into project extensions for the publish plugin
val metadataProps = java.util.Properties()
file("gradle.metadata.properties").reader(Charsets.UTF_8).use { metadataProps.load(it) }
metadataProps.forEach { key, value ->
	extra[key.toString()] = value.toString()
}

rootProject.plugins.withType<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin> {
	rootProject.the<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension>().apply {
		yarnLockMismatchReport = org.jetbrains.kotlin.gradle.targets.js.yarn.YarnLockMismatchReport.NONE
		reportNewYarnLock = false
		yarnLockAutoReplace = true
	}
}

allprojects {
	group = metadataProps.getProperty("group") ?: "io.github.elianfabian"
	version = requireNotNull(metadataProps.getProperty("version")) { "Missing version in gradle.metadata.properties" }

	repositories {
		mavenCentral()
		google()
	}

	// GLOBAL SIGNING CONFIGURATION
	plugins.withType<SigningPlugin> {
		configure<SigningExtension> {
			val keyId = (project.findProperty("signing.keyId") ?: project.findProperty("signingInMemoryKeyId")) as String?
			val password = (project.findProperty("signing.password") ?: project.findProperty("signingInMemoryKeyPassword")) as String?
			val secretKey = (project.findProperty("signing.secretKey") ?: project.findProperty("signingInMemoryKey")) as String?

			if (keyId != null && password != null && secretKey != null) {
				useInMemoryPgpKeys(keyId, secretKey, password)
			}
		}
	}

	plugins.withId("com.vanniktech.maven.publish") {
		val isSnapshot = project.version.toString().endsWith("SNAPSHOT")
		if (!isSnapshot) {
			val mavenPublishing = project.extensions.getByName("mavenPublishing")
			try {
				mavenPublishing::class.java.getMethod("signAllPublications").invoke(mavenPublishing)
			}
			catch (e: Exception) {
			}
		}
	}
}

// ARROGANTLY DISABLE SIGNING IN MATRIX MODE
allprojects {
	afterEvaluate {
		if (rootProject.findProperty("kproxyable.matrix") == "true") {
			tasks.matching { it.name.contains("sign", ignoreCase = true) }.configureEach {
				enabled = false
			}
			project.extensions.extraProperties["vanniktech.publish.signing.required"] = "false"
		}
	}
}
