plugins { java; application }
repositories { mavenCentral() }
dependencies {
    implementation("run.endive:runtime:1.3.0")
    implementation("run.endive:wasi:1.3.0")
    implementation("run.endive:compiler:1.3.0")
    implementation("run.endive:wasm:1.3.0")
}
application { mainClass.set("trial.Trial"); applicationDefaultJvmArgs = listOf("-Xmx6g", "-Xss512m") }
tasks.register("printClasspath") { doLast { println(sourceSets.main.get().runtimeClasspath.asPath) } }
