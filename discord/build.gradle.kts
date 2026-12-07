dependencies {
    api(project(":core"))
    // Loaded at runtime by the platform's library loader (see paper/src/main/resources/plugin.yml).
    compileOnly(libs.jda)
}
