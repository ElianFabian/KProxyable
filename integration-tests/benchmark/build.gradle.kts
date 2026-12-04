plugins { java }
java { toolchain.languageVersion.set(JavaLanguageVersion.of(21)) }
dependencies {
    implementation(project(":consumer"))
    implementation("org.openjdk.jmh:jmh-core:1.37")
    annotationProcessor("org.openjdk.jmh:jmh-generator-annprocess:1.37")
}
tasks.register<JavaExec>("measure") {
    dependsOn(tasks.classes)
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("org.openjdk.jmh.Main")
    args(providers.gradleProperty("jmhArgs").orElse("-wi 3 -i 5 -w 1s -r 1s -f 2 -prof gc -rf json -rff build/creation-benchmark.json").get().split(" "))
}
