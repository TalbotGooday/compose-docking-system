plugins {
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":docking"))
    implementation(compose.desktop.currentOs)
    implementation(compose.materialIconsExtended)
}

compose.desktop {
    application {
        mainClass = "com.fivesky.docking.sample.MainKt"
    }
}

// Regenerates sample/screenshot.png (used by the README) without opening a window.
tasks.register<JavaExec>("screenshot") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.fivesky.docking.sample.ScreenshotKt")
    args(project.file("screenshot.png").absolutePath)
}

// Regenerates sample/docking.gif (README): scripted drags rendered headlessly. Needs ffmpeg on PATH.
tasks.register<JavaExec>("recording") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.fivesky.docking.sample.RecordingKt")
    args(project.file("docking.gif").absolutePath)
}
