package com.security.chat.multiplatform.common.core.test.util

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.BitSet
import java.util.Locale
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.max

public object ScreenshotComparator {

    /** Tolerance for differences in channels (0-255) */
    private const val THRESHOLD: Int = 5
    private const val REGION_PADDING = 8
    private const val HEADER_HEIGHT = 38

    public fun compare(expectedFile: File, actualBitmap: ImageBitmap, diffFile: File) {
        val actualImage = actualBitmap.toBufferedImage()
        val expectedImage = ImageIO.read(expectedFile)

        val width = expectedImage.width
        val height = expectedImage.height
        if (width != actualImage.width || height != actualImage.height) {
            saveDiff(expected = expectedImage, actual = actualImage, diffFile = diffFile)
            val message = "Screenshot size mismatch!\n" +
                    "Expected: ${width}x$height\n" +
                    "Actual:   ${actualImage.width}x${actualImage.height}\n" +
                    "Diff image saved to: file://${diffFile.absolutePath}"
            println(message)
            throw AssertionError(message)
        }

        val changed = BitSet()
        for (y in 0 until height) {
            for (x in 0 until width) {
                val expectedRgb = expectedImage.getRGB(x, y)
                val actualRgb = actualImage.getRGB(x, y)
                if (isColorDifferent(expectedRgb, actualRgb)) {
                    changed.set(y * width + x)
                }
            }
        }

        if (changed.isEmpty) return

        val count = changed.cardinality()
        val total = width * height
        val percent = DecimalFormat("0.######%", DecimalFormatSymbols.getInstance(Locale.ROOT))
            .format(count.toDouble() / total)
        val summary = "$count px ($percent)"
        saveDiff(
            expected = expectedImage,
            actual = actualImage,
            diffFile = diffFile,
            changed = changed,
            summary = summary,
        )
        val message = "Screenshot pixel mismatch!\n" +
                "Changed: $summary\n" +
                "Diff image saved to: file://${diffFile.absolutePath}"
        println(message)
        throw AssertionError(message)
    }

    private fun isColorDifferent(rgb1: Int, rgb2: Int): Boolean {
        if (rgb1 == rgb2) return false
        val a1 = (rgb1 shr 24) and 0xff
        val r1 = (rgb1 shr 16) and 0xff
        val g1 = (rgb1 shr 8) and 0xff
        val b1 = rgb1 and 0xff

        val a2 = (rgb2 shr 24) and 0xff
        val r2 = (rgb2 shr 16) and 0xff
        val g2 = (rgb2 shr 8) and 0xff
        val b2 = rgb2 and 0xff

        return abs(a1 - a2) > THRESHOLD ||
                abs(r1 - r2) > THRESHOLD ||
                abs(g1 - g2) > THRESHOLD ||
                abs(b1 - b2) > THRESHOLD
    }

    private fun saveDiff(
        expected: BufferedImage,
        actual: BufferedImage,
        diffFile: File,
        changed: BitSet? = null,
        summary: String = "Size mismatch",
    ) {
        val maxWidth = max(expected.width, actual.width)
        val maxHeight = max(expected.height, actual.height)

        val combined = BufferedImage(
            maxWidth * 3,
            maxHeight + HEADER_HEIGHT,
            BufferedImage.TYPE_INT_ARGB,
        )
        val g = combined.createGraphics()
        try {
            drawHeader(g = g, width = maxWidth, summary = summary)
            g.translate(0, HEADER_HEIGHT)
            drawCheckerboard(g = g, width = combined.width, height = maxHeight)
            g.drawImage(expected, 0, 0, null)
            g.drawImage(actual, maxWidth * 2, 0, null)

            g.translate(maxWidth, 0)
            g.clipRect(0, 0, maxWidth, maxHeight)
            g.drawImage(expected, 0, 0, null)
            if (changed == null) {
                g.color = Color(255, 0, 0, 100)
                g.fillRect(0, 0, maxWidth, maxHeight)
            } else {
                drawChanges(g = g, changed = changed, width = maxWidth, height = maxHeight)
            }
        } finally {
            g.dispose()
        }

        diffFile.parentFile.mkdirs()
        ImageIO.write(combined, "png", diffFile)
    }

    private fun drawCheckerboard(g: Graphics2D, width: Int, height: Int) {
        val tileSize = 8
        val color1 = Color(250, 250, 250)
        val color2 = Color(220, 220, 220)
        for (y in 0 until height step tileSize) {
            for (x in 0 until width step tileSize) {
                g.color = if ((x / tileSize + y / tileSize) % 2 == 0) color1 else color2
                g.fillRect(x, y, tileSize, tileSize)
            }
        }
    }

    private fun ImageBitmap.toBufferedImage(): BufferedImage {
        val skiaBitmap = this.asSkiaBitmap()
        val bytes = Image.makeFromBitmap(skiaBitmap).encodeToData(EncodedImageFormat.PNG)?.bytes
            ?: throw IllegalStateException("Failed to encode bitmap")
        return ImageIO.read(bytes.inputStream())
    }

    private fun drawHeader(g: Graphics2D, width: Int, summary: String) {
        g.color = Color(0x222831)
        g.fillRect(0, 0, width * 3, HEADER_HEIGHT)
        g.setRenderingHint(
            RenderingHints.KEY_TEXT_ANTIALIASING,
            RenderingHints.VALUE_TEXT_ANTIALIAS_ON,
        )
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 14)
        val metrics = g.fontMetrics
        val baseline = (HEADER_HEIGHT - metrics.height) / 2 + metrics.ascent
        fun drawLabel(text: String, panel: Int) {
            val x = panel * width + (width - metrics.stringWidth(text)) / 2
            g.drawString(text, x, baseline)
        }

        val label = "Diff  ·  $summary"
        if (metrics.stringWidth(label) + 16 <= width) {
            g.color = Color.WHITE
            drawLabel("Expected", 0)
            drawLabel("Actual", 2)
        }
        g.color = Color(0xFFAEA5)
        drawLabel(label, 1)
    }

    private fun drawChanges(g: Graphics2D, changed: BitSet, width: Int, height: Int) {
        g.color = Color(226, 230, 235, 158)
        g.fillRect(0, 0, width, height)
        g.color = Color.RED

        val regions = mutableListOf<Rectangle>()
        for (y in 0 until height) {
            val row = changed.get(y * width, (y + 1) * width)
            var x = row.nextSetBit(0)
            while (x >= 0) {
                val end = row.nextClearBit(x)
                g.fillRect(x, y, end - x, 1)
                mergeRegion(regions, Rectangle(x, y, end - x, 1))
                x = row.nextSetBit(end)
            }
        }

        val bounds = Rectangle(width, height)
        g.stroke = BasicStroke(2f)
        for (region in regions) {
            val box = region.intersection(bounds)
            g.drawRect(box.x, box.y, box.width - 1, box.height - 1)
        }
    }

    /** Expanding a region can make it intersect another previously separate outline. */
    private fun mergeRegion(regions: MutableList<Rectangle>, region: Rectangle) {
        region.grow(REGION_PADDING, REGION_PADDING)
        while (true) {
            val overlap = regions.indexOfLast { it.intersects(region) }
            if (overlap == -1) break
            region.add(regions.removeAt(overlap))
        }
        regions.add(region)
    }
}
