dependencies {
    compileOnly(libs.gson)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
    testImplementation(libs.gson)
    testImplementation(libs.sqlite)
}
