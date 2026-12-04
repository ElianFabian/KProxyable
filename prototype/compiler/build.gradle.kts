plugins { id("org.jetbrains.kotlin.jvm") }
kotlin {
    jvmToolchain(21)
    sourceSets.main {
        kotlin.srcDir("../../kproxyable-compiler-plugin/src/main/kotlin")
        kotlin.srcDirs(
            "../../kproxyable-compiler-plugin/compat/legacy",
            "../../kproxyable-compiler-plugin/compat/classic-parameters",
            "../../kproxyable-compiler-plugin/compat/registrar-legacy",
            "../../kproxyable-compiler-plugin/compat/annotations-legacy",
            "../../kproxyable-compiler-plugin/compat/lookup-legacy",
        )
    }
}
val compilerBaseline = providers.gradleProperty("prototype.compilerBaseline").orElse(libs.versions.kotlin.get())
dependencies { compileOnly("org.jetbrains.kotlin:kotlin-compiler-embeddable:${compilerBaseline.get()}") }

sourceSets.main { resources.srcDir("../../kproxyable-compiler-plugin/src/main/resources") }
