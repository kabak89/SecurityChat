package com.security.chat.multiplatform.common.core.test.util

import androidx.compose.ui.graphics.toComposeImageBitmap
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals

class ScreenshotComparatorTest {

    @TempDir
    lateinit var directory: File

    private val diffFile: File get() = File(directory, "diff.png")
    private val expected = BufferedImage(250, 100, BufferedImage.TYPE_INT_RGB)
    private val actual = BufferedImage(expected.width, expected.height, BufferedImage.TYPE_INT_RGB)

    @Test
    fun `differences at the channel threshold do not produce a report`() {
        actual.setRGB(10, 10, Color(5, 5, 5).rgb)

        compare(actual)

        assertFalse(diffFile.exists())
    }

    @Test
    fun `a single changed pixel is counted and outlined on a muted background`() {
        actual.setRGB(50, 50, Color(0, 6, 0).rgb)
        actual.setRGB(51, 50, Color(0, 5, 0).rgb)

        val error = assertFailsWith<AssertionError> { compare(actual) }

        assertContains(error.message.orEmpty(), "1 px (0.004%)")
        val report = ImageIO.read(diffFile)
        val y = report.height - expected.height + 50
        assertEquals(Color.BLACK.rgb, report.getRGB(50, y))
        assertEquals(Color.RED.rgb, report.getRGB(expected.width + 50, y))
        assertEquals(Color.RED.rgb, report.getRGB(expected.width + 42, y))
        val background = report.getRGB(expected.width + 10, y)
        assertNotEquals(Color.BLACK.rgb, background)
        assertEquals(background, report.getRGB(expected.width + 51, y))
        assertEquals(actual.getRGB(50, 50), report.getRGB(expected.width * 2 + 50, y))
    }

    @Test
    fun `nearby changes share an outline and distant changes stay separate`() {
        actual.setRGB(30, 50, Color.WHITE.rgb)
        actual.setRGB(40, 50, Color.WHITE.rgb)
        actual.setRGB(90, 50, Color.WHITE.rgb)

        val error = assertFailsWith<AssertionError> { compare(actual) }

        assertContains(error.message.orEmpty(), "3 px (0.012%)")
        val report = ImageIO.read(diffFile)
        val y = report.height - expected.height + 50
        val red = (0 until expected.width).filter { x ->
            report.getRGB(expected.width + x, y) == Color.RED.rgb
        }
        assertContains(red, 22)
        assertContains(red, 48)
        assertContains(red, 82)
        assertContains(red, 98)
        assertFalse(32 in red || 38 in red)
    }

    @Test
    fun `a full frame change stays inside the middle panel`() {
        val graphics = actual.createGraphics()
        graphics.color = Color.WHITE
        graphics.fillRect(0, 0, actual.width, actual.height)
        graphics.dispose()

        val error = assertFailsWith<AssertionError> { compare(actual) }

        assertContains(error.message.orEmpty(), "25000 px (100%)")
        val report = ImageIO.read(diffFile)
        val y = report.height - 1
        assertEquals(Color.BLACK.rgb, report.getRGB(expected.width - 1, y))
        assertEquals(Color.RED.rgb, report.getRGB(expected.width, y))
        assertEquals(Color.RED.rgb, report.getRGB(expected.width * 2 - 1, y))
        assertEquals(Color.WHITE.rgb, report.getRGB(expected.width * 2, y))
    }

    @Test
    fun `size mismatches preserve both images and report their dimensions`() {
        val taller = BufferedImage(200, 120, BufferedImage.TYPE_INT_RGB)
        taller.setRGB(199, 119, Color.BLUE.rgb)

        val error = assertFailsWith<AssertionError> { compare(taller) }

        assertContains(error.message.orEmpty(), "250x100")
        assertContains(error.message.orEmpty(), "200x120")
        val report = ImageIO.read(diffFile)
        assertEquals(expected.width * 3, report.width)
        assertEquals(Color.BLUE.rgb, report.getRGB(expected.width * 2 + 199, report.height - 1))
    }

    private fun compare(image: BufferedImage) {
        val reference = File(directory, "expected.png")
        ImageIO.write(expected, "png", reference)
        ScreenshotComparator.compare(
            expectedFile = reference,
            actualBitmap = image.toComposeImageBitmap(),
            diffFile = diffFile,
        )
    }
}
