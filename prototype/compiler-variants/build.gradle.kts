plugins { id("org.jetbrains.kotlin.jvm") }
val compilerBaseline = providers.gradleProperty("prototype.compilerBaseline").get()
val compilerApiVersion = compilerBaseline.split('.').let { KotlinVersion(it[0].toInt(), it[1].toInt()) }
val modernHost = compilerApiVersion >= KotlinVersion(2, 3)
val modernAnnotations = compilerApiVersion >= KotlinVersion(2, 4)
val compatibilityDirectories = listOf(
    if (modernAnnotations) "annotations-modern" else "annotations-legacy",
    if (modernHost) "registrar-modern" else "registrar-legacy",
    if (modernHost) "lookup-modern" else "lookup-legacy",
    if (compilerApiVersion >= KotlinVersion(2, 2)) "unified-parameters" else "classic-parameters",
    if (compilerApiVersion >= KotlinVersion(2, 1)) "modern" else "legacy",
)
group = "io.github.elianfabian.kproxyable.prototype"
version = "1.0-prototype-kotlin-$compilerBaseline"
kotlin {
    jvmToolchain(21)
    if (modernAnnotations) {
        compilerOptions.optIn.add("org.jetbrains.kotlin.config.MessageCollectorAccess")
    }
    sourceSets.main {
        kotlin.srcDir("../../kproxyable-compiler-plugin/src/main/kotlin")
        kotlin.srcDirs(compatibilityDirectories.map { "../../kproxyable-compiler-plugin/compat/$it" })
    }
}
sourceSets.main { resources.srcDir("../../kproxyable-compiler-plugin/src/main/resources") }
dependencies { compileOnly("org.jetbrains.kotlin:kotlin-compiler-embeddable:$compilerBaseline") }
