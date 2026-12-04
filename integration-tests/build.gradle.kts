plugins {
    id("org.jetbrains.kotlin.multiplatform") apply false
    id("com.google.devtools.ksp") apply false
    id("io.github.elianfabian.kproxyable") apply false
    id("io.github.elianfabian.kproxyable.compiler") apply false
}
rootProject.plugins.withType<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin> {
    rootProject.the<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension>().apply {
        yarnLockMismatchReport = org.jetbrains.kotlin.gradle.targets.js.yarn.YarnLockMismatchReport.NONE
        yarnLockAutoReplace = true
    }
}
