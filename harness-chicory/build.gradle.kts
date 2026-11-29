plugins { java; application }
repositories { mavenCentral() }
dependencies {
    implementation("com.dylibso.chicory:runtime:1.7.5")
    implementation("com.dylibso.chicory:wasi:1.7.5")
    implementation("com.dylibso.chicory:compiler:1.7.5")
    implementation("com.dylibso.chicory:wasm:1.7.5")
}
application { mainClass.set("trial.Trial"); applicationDefaultJvmArgs = listOf("-Xmx6g", "-Xss512m") }
tasks.register("printClasspath") { doLast { println(sourceSets.main.get().runtimeClasspath.asPath) } }
