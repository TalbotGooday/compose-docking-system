plugins {
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
    kotlin("plugin.serialization")
    `maven-publish`
}

kotlin {
    jvmToolchain(17)
}

java {
    withSourcesJar()
}

dependencies {
    // The app picks its own OS-specific runtime (compose.desktop.currentOs); the library needs only the API.
    compileOnly(compose.desktop.common)
    api(compose.material3)
    implementation(compose.materialIconsExtended)
    api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    testImplementation(kotlin("test"))
    testImplementation(compose.desktop.currentOs)
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "docking"
            from(components["java"])
            pom {
                name.set("Compose Docking System")
                description.set("IDE-style docking workspace for Compose Desktop: dockable, floating, slide-out and pinnable panels with a persisted layout.")
                licenses { license { name.set("MIT"); url.set("https://opensource.org/licenses/MIT") } }
            }
        }
    }
}
