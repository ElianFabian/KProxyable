import java.util.Properties

plugins {
    id("org.jetbrains.kotlin.multiplatform") apply false
    id("com.google.devtools.ksp") apply false
    id("io.github.elianfabian.kproxyable") apply false
    id("io.github.elianfabian.kproxyable.compiler") apply false
}
version = Properties().apply {
    file("../gradle.metadata.properties").reader(Charsets.UTF_8).use(::load)
}.getProperty("version")
// Native compiler processes can retain open KLIBs on Windows. Give each driver
// invocation its own outputs instead of deleting another compiler's open files.
providers.gradleProperty("integrationBuildRoot").orNull?.let { base ->
    allprojects { layout.buildDirectory.set(file(base).resolve(project.name)) }
}
allprojects {
    tasks.withType<org.gradle.api.tasks.testing.AbstractTestTask>().configureEach {
        outputs.upToDateWhen { false }
        outputs.cacheIf { false }
    }
}
rootProject.plugins.withType<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin> {
    rootProject.the<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension>().apply {
        yarnLockMismatchReport = org.jetbrains.kotlin.gradle.targets.js.yarn.YarnLockMismatchReport.NONE
        yarnLockAutoReplace = true
    }
}
