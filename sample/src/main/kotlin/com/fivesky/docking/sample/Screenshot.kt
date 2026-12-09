package com.fivesky.docking.sample

import androidx.compose.runtime.remember
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.fivesky.docking.rememberDockHostState
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/** Renders the demo headlessly at 1440x900 dp (x1.5) into the README screenshot: `./gradlew :sample:screenshot`. */
fun main(args: Array<String>) {
    val out = File(args.firstOrNull() ?: "screenshot.png")
    val scene = ImageComposeScene(width = 2160, height = 1350, density = Density(1.5f)) {
        DemoApp(remember { IdeState() }, rememberDockHostState("screenshot", showcaseLayout))
    }
    // A few frames: the host measures zones on the first ones, and the editor scrolls to the caret.
    repeat(30) { scene.render(it * 50_000_000L) }
    val image = scene.render(2_000_000_000L)
    out.writeBytes(requireNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes)
    scene.close()
    println("Saved ${out.absolutePath}")
}
