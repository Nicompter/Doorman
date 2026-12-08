plugins {
    alias(libs.plugins.shadow)
    alias(libs.plugins.minotaur)
    alias(libs.plugins.hangar)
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

// Minecraft versions Doorman supports, used for Modrinth and Hangar.
val supportedMinecraftVersions = listOf("26.1", "26.1.1", "26.1.2", "26.2", "26.3")

// Upload to Modrinth: ./gradlew :paper:modrinth :paper:modrinthSyncBody
// Run by .github/workflows/release.yml when a GitHub release is published.
modrinth {
    token.set(providers.environmentVariable("MODRINTH_TOKEN"))
    projectId.set(providers.environmentVariable("MODRINTH_PROJECT").orElse("doorman-nicompter"))
    versionNumber.set(project.version.toString())
    versionName.set("Doorman ${project.version}")
    versionType.set(providers.environmentVariable("MODRINTH_VERSION_TYPE").orElse("release"))
    changelog.set(providers.environmentVariable("MODRINTH_CHANGELOG").orElse("See https://github.com/Nicompter/doorman/releases"))
    uploadFile.set(tasks.shadowJar)
    gameVersions.addAll(supportedMinecraftVersions)
    loaders.addAll("paper", "purpur", "folia")
    // The project description on Modrinth is kept in this file and updated with every release.
    // -PmodrinthDebug=true prints what would be sent instead of uploading.
    debugMode.set(providers.gradleProperty("modrinthDebug").map { it.toBoolean() }.orElse(false))
    syncBodyFrom.set(provider { rootProject.file("docs/modrinth/description.md").readText() })
}

// Upload to Hangar: ./gradlew :paper:publishAllPublicationsToHangar :paper:syncAllPagesToHangar
// Run by .github/workflows/release.yml together with the Modrinth upload.
hangarPublish {
    publications.register("plugin") {
        id.set(providers.environmentVariable("HANGAR_PROJECT").orElse("Doorman"))
        apiKey.set(providers.environmentVariable("HANGAR_API_TOKEN"))
        version.set(project.version.toString())
        // Hangar's default channels: "Release" and "Snapshot" (used for betas).
        channel.set(providers.environmentVariable("HANGAR_CHANNEL").orElse("Release"))
        changelog.set(providers.environmentVariable("MODRINTH_CHANGELOG").orElse("See https://github.com/Nicompter/doorman/releases"))
        platforms {
            register(io.papermc.hangarpublishplugin.model.Platforms.PAPER) {
                // -PhangarJar=path uploads an already built jar (e.g. from an earlier GitHub release).
                val prebuilt = providers.gradleProperty("hangarJar")
                if (prebuilt.isPresent) {
                    jar.set(layout.projectDirectory.file(prebuilt.get()))
                } else {
                    jar.set(tasks.shadowJar.flatMap { it.archiveFile })
                }
                platformVersions.set(supportedMinecraftVersions)
            }
        }
        // The main page on Hangar: the same description as on Modrinth, plus a note on AI use.
        pages {
            resourcePage(provider {
                rootProject.file("docs/modrinth/description.md").readText() + """

## Made with AI assistance

Doorman was developed with the help of an AI assistant (Claude).
"""
            })
        }
    }
}
