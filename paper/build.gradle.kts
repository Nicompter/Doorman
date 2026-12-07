// -PpaperVersion=... compiles against another Paper API build, e.g. the newest one in CI.
val paperVersion = providers.gradleProperty("paperVersion")

dependencies {
    implementation(project(":core"))
    implementation(project(":discord"))
    if (paperVersion.isPresent) {
        compileOnly("io.papermc.paper:paper-api:${paperVersion.get()}")
    } else {
        compileOnly(libs.paper.api)
    }
    compileOnly(libs.jda)
    compileOnly(libs.hikari)
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version.toString(),
        "jda" to libs.versions.jda.get(),
        "hikari" to libs.versions.hikari.get(),
    )
    inputs.properties(props)
    filesMatching("plugin.yml") { expand(props) }
}

// One plugin jar: bundle our own modules, the big third-party libraries are
// downloaded by Paper's library loader at startup.
tasks.jar {
    archiveBaseName.set("Doorman-Paper")
    dependsOn(":core:jar", ":discord:jar")
    from(project(":core").sourceSets.main.get().output)
    from(project(":discord").sourceSets.main.get().output)
}
