package com.fivesky.docking.sample

import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.fivesky.docking.rememberDockHostState
import org.jetbrains.skia.EncodedImageFormat
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Polygon
import java.awt.RenderingHints
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory

private const val FPS = 15
private const val FRAME_MS = 1000L / FPS

/**
 * Records the README GIF headlessly: scripted mouse drags on the demo, frames to PNG, then ffmpeg.
 * `./gradlew :sample:recording`. ponytail: needs ffmpeg on PATH; coordinates assume the 1440x900 default layout.
 */
@OptIn(ExperimentalComposeUiApi::class)
private class Recorder(private val scene: ImageComposeScene, private val dir: File) {
    private var time = 0L
    private var frame = 0
    private var cursor = Offset(720f, 420f)
    private var pressed = false

    fun tick() {
        time += FRAME_MS
        val image = scene.render(time * 1_000_000)
        val png = requireNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes
        val buffered = ImageIO.read(ByteArrayInputStream(png))
        drawCursor(buffered.createGraphics())
        ImageIO.write(buffered, "png", File(dir, "f%04d.png".format(frame++)))
    }

    fun hold(ms: Long) = repeat((ms / FRAME_MS).toInt().coerceAtLeast(1)) { tick() }

    fun moveTo(target: Offset, ms: Long) {
        val start = cursor
        val steps = (ms / FRAME_MS).toInt().coerceAtLeast(1)
        for (step in 1..steps) {
            val t = step / steps.toFloat()
            val eased = t * t * (3 - 2 * t)
            cursor = start + (target - start) * eased
            send(PointerEventType.Move)
            tick()
        }
    }

    fun press() {
        pressed = true
        send(PointerEventType.Press, PointerButton.Primary)
        tick()
    }

    fun release() {
        pressed = false
        send(PointerEventType.Release, PointerButton.Primary)
        tick()
    }

    fun drag(from: Offset, to: Offset, ms: Long = 1200) {
        moveTo(from, 500)
        hold(200)
        press()
        moveTo(to, ms)
        hold(400)
        release()
        hold(700)
    }

    fun click(at: Offset) {
        moveTo(at, 600)
        hold(700) // long enough for the tooltip to explain the button
        press()
        release()
        hold(1200)
    }

    private fun send(type: PointerEventType, button: PointerButton? = null) = scene.sendPointerEvent(
        eventType = type,
        position = cursor,
        timeMillis = time,
        buttons = PointerButtons(isPrimaryPressed = pressed),
        button = button,
    )

    private fun drawCursor(g: java.awt.Graphics2D) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        val x = cursor.x.toInt()
        val y = cursor.y.toInt()
        if (pressed) {
            g.color = Color(76, 195, 138, 110)
            g.fillOval(x - 14, y - 14, 28, 28)
        }
        // Standard arrow pointer, scaled for a 1x frame.
        val arrow = Polygon(
            intArrayOf(x, x, x + 5, x + 8, x + 11, x + 8, x + 13),
            intArrayOf(y, y + 18, y + 14, y + 21, y + 20, y + 13, y + 13),
            7,
        )
        g.color = Color.WHITE
        g.fill(arrow)
        g.color = Color.BLACK
        g.stroke = BasicStroke(1.2f)
        g.draw(arrow)
        g.dispose()
    }
}

fun main(args: Array<String>) {
    val out = File(args.firstOrNull() ?: "docking.gif")
    val frames = createTempDirectory("docking-gif").toFile()
    val scene = ImageComposeScene(width = 1440, height = 900, density = Density(1f)) {
        DemoApp(remember { IdeState() }, rememberDockHostState("recording", defaultLayout))
    }
    Recorder(scene, frames).run {
        hold(900)
        drag(from = Offset(1150f, 539f), to = Offset(760f, 720f)) // Changes: right -> bottom, between Terminal and Problems
        drag(from = Offset(330f, 651f), to = Offset(680f, 90f)) // Terminal: bottom -> top (its only other allowed side)
        // The top zone now has a rail (32dp) above the workspace: headers below it moved down.
        drag(from = Offset(120f, 50f), to = Offset(1250f, 650f)) // Explorer: left -> right, under Layout JSON
        drag(from = Offset(277f, 420f), to = Offset(380f, 420f), ms = 800) // widen the left edge
        click(Offset(1320f, 50f)) // Reset layout
        hold(1500)
    }
    scene.close()

    val palette = File(frames, "palette.png")
    fun ffmpeg(vararg args: String) {
        val process = ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", *args).inheritIO().start()
        check(process.waitFor() == 0) { "ffmpeg failed" }
    }
    val input = arrayOf("-framerate", "$FPS", "-i", File(frames, "f%04d.png").path)
    val scale = "scale=1080:-1:flags=lanczos"
    ffmpeg(*input, "-vf", "$scale,palettegen=stats_mode=diff", palette.path)
    ffmpeg(*input, "-i", palette.path, "-lavfi", "$scale [x]; [x][1:v] paletteuse=dither=bayer:bayer_scale=5:diff_mode=rectangle", out.path)
    frames.deleteRecursively()
    println("Saved ${out.absolutePath} (${out.length() / 1024} KB)")
}
