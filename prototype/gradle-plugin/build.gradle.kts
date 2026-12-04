plugins { `kotlin-dsl`; `java-gradle-plugin` }
group = "io.github.elianfabian.kproxyable.prototype"
version = "1.0-prototype"
repositories { mavenCentral(); gradlePluginPortal() }
dependencies { compileOnly("org.jetbrains.kotlin:kotlin-gradle-plugin:2.0.21") }
gradlePlugin {
    plugins {
        register("prototype") {
            id = "io.github.elianfabian.kproxyable.prototype"
            implementationClass = "com.elianfabian.kproxyable.prototype.gradle.ProxyCompilerPlugin"
        }
    }
}
