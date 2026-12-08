plugins {
    `java-library`
    alias(libs.plugins.shadow) apply false
    alias(libs.plugins.minotaur) apply false
    alias(libs.plugins.hangar) apply false
}

allprojects {
    group = "io.github.nicompter.doorman"
    // Release builds pass -PreleaseVersion=1.2.3 (taken from the Git tag by the release workflow).
    version = providers.gradleProperty("releaseVersion").getOrElse("0.1.0-SNAPSHOT")
}

subprojects {
    apply(plugin = "java-library")

    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
    }

    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion.set(JavaLanguageVersion.of(25))
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(25)
        options.compilerArgs.add("-Xlint:all,-processing,-serial")
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }
}
