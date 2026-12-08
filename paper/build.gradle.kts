plugins {
    alias(libs.plugins.shadow)
}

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
    implementation(libs.bstats.bukkit)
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

// One plugin jar with our own modules and bStats. The big third-party libraries
// (JDA, HikariCP) are downloaded by Paper's library loader at startup.
tasks.shadowJar {
    archiveBaseName.set("Doorman-Paper")
    archiveClassifier.set("")
    // bStats must be relocated so it cannot clash with other plugins' copies.
    relocate("org.bstats", "io.github.nicompter.doorman.paper.libs.bstats")
}

tasks.jar {
    enabled = false
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
