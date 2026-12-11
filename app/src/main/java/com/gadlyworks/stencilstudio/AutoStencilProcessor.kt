
package com.gadlyworks.stencilstudio

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min

/**
 * Converts tattoo artwork into thin, individual stencil lines.
 *
 * Uses local contrast thresholding followed by Zhang-Suen
 * skeletonization to reduce detected strokes to thin lines.
 *
 * No external image-processing library is required.
 */
object AutoStencilProcessor {

    data class Settings(
        val thresholdOffset: Int = 12,
        val windowRadius: Int = 12,
        val maxDimension: Int = 1400
    )

    /**
     * @param source Original tattoo image.
     * @param settings Line extraction settings.
     * @param subjectMask Optional transparent-background AI result.
     *
     * If subjectMask is supplied, its non-transparent pixels
     * determine which parts of the source are processed.
     */
    fun process(
        source: Bitmap,
        settings: Settings = Settings(),
        subjectMask: Bitmap? = null
    ): Bitmap {

        require(!source.isRecycled) {
            "Source image is unavailable."
        }

        require(settings.maxDimension >= 64) {
            "Maximum dimension must be at least 64."
        }

        require(settings.windowRadius >= 2) {
            "Window radius must be at least 2."
        }

        val scale = min(
            1f,
            settings.maxDimension.toFloat() /
                max(source.width, source.height)
        )

        val width = max(1, (source.width * scale).toInt())
        val height = max(1, (source.height * scale).toInt())

        val working = Bitmap.createScaledBitmap(
            source,
            width,
            height,
            true
        )

        val mask = subjectMask?.let {
            Bitmap.createScaledBitmap(it, width, height, true)
        }

        val size = width * height
        val pixels = IntArray(size)

        working.getPixels(
            pixels, 0, width, 0, 0, width, height
        )

        val maskPixels = mask?.let {
            IntArray(size).also { array ->
                it.getPixels(array, 0, width, 0, 0, width, height)
            }
        }

        val gray = IntArray(size)
        val allowed = BooleanArray(size)

        // Convert image to grayscale.
        for (i in 0 until size) {
            val color = pixels[i]

            gray[i] = (
                0.299f * Color.red(color) +
                0.587f * Color.green(color) +
                0.114f * Color.blue(color)
            ).toInt().coerceIn(0, 255)

            allowed[i] = maskPixels?.let {
                Color.alpha(it[i]) > 0
            } ?: (Color.alpha(color) > 0)
        }

        // Build an integral image for fast local contrast.
        val integral = LongArray((width + 1) * (height + 1))
        val integralWidth = width + 1

        for (y in 0 until height) {
            var rowSum = 0L

            for (x in 0 until width) {
                rowSum += gray[y * width + x]

                integral[
                    (y + 1) * integralWidth + x + 1
                ] = integral[
                    y * integralWidth + x + 1
                ] + rowSum
            }
        }

        val binary = IntArray(size)

        // Adaptive local thresholding.
        for (y in 0 until height) {
            for (x in 0 until width) {

                val index = y * width + x

                if (!allowed[index]) continue

                val x1 = max(0, x - settings.windowRadius)
                val y1 = max(0, y - settings.windowRadius)
                val x2 = min(width - 1, x + settings.windowRadius)
                val y2 = min(height - 1, y + settings.windowRadius)

                val a = integral[y1 * integralWidth + x1]
                val b = integral[y1 * integralWidth + x2 + 1]
                val c = integral[(y2 + 1) * integralWidth + x1]
                val d = integral[(y2 + 1) * integralWidth + x2 + 1]

                val sum = d - b - c + a

                val area = (x2 - x1 + 1) * (y2 - y1 + 1)

                val localMean = sum.toFloat() / area

                val threshold = localMean - settings.thresholdOffset

                if (gray[index] < threshold) {
                    binary[index] = 1
                }
            }
        }

        // Thin detected strokes into individual lines.
        skeletonize(binary, width, height)

        // Produce a clean black-and-white stencil.
        val outputPixels = IntArray(size)

        for (i in 0 until size) {
            outputPixels[i] = if (binary[i] == 1) {
                Color.BLACK
            } else {
                Color.WHITE
            }
        }

        val result = Bitmap.createBitmap(
            width,
            height,
            Bitmap.Config.ARGB_8888
        )

        result.setPixels(
            outputPixels,
            0,
            width,
            0,
            0,
            width,
            height
        )

        if (working !== source) {
            working.recycle()
        }

        if (mask != null && mask !== subjectMask) {
            mask.recycle()
        }

        // Restore the original image dimensions.
        return if (
            result.width != source.width ||
            result.height != source.height
        ) {
            Bitmap.createScaledBitmap(
                result,
                source.width,
                source.height,
                false
            ).also {
                result.recycle()
            }
        } else {
            result
        }
    }

    /**
     * Zhang-Suen thinning algorithm.
     * Reduces binary strokes to approximately one-pixel centerlines.
     */
    private fun skeletonize(
        image: IntArray,
        width: Int,
        height: Int
    ) {
        if (width < 3 || height < 3) return

        val remove = BooleanArray(image.size)

        var changed: Boolean

        do {
            changed = false

            // First thinning phase.
            remove.fill(false)

            for (y in 1 until height - 1) {
                for (x in 1 until width - 1) {

                    val i = y * width + x

                    if (image[i] == 0) continue

                    val p2 = image[(y - 1) * width + x]
                    val p3 = image[(y - 1) * width + x + 1]
                    val p4 = image[y * width + x + 1]
                    val p5 = image[(y + 1) * width + x + 1]
                    val p6 = image[(y + 1) * width + x]
                    val p7 = image[(y + 1) * width + x - 1]
                    val p8 = image[y * width + x - 1]
                    val p9 = image[(y - 1) * width + x - 1]

                    val neighbors = intArrayOf(
                        p2, p3, p4, p5, p6, p7, p8, p9
                    )

                    val count = neighbors.sum()

                    if (count !in 2..6) continue

                    var transitions = 0

                    for (j in neighbors.indices) {
                        if (
                            neighbors[j] == 0 &&
                            neighbors[(j + 1) % 8] == 1
                        ) {
                            transitions++
                        }
                    }

                    if (transitions != 1) continue

                    if (p2 * p4 * p6 != 0) continue
                    if (p4 * p6 * p8 != 0) continue

                    remove[i] = true
                }
            }

            for (i in image.indices) {
                if (remove[i]) {
                    image[i] = 0
                    changed = true
                }
            }

            // Second thinning phase.
            remove.fill(false)

            for (y in 1 until height - 1) {
                for (x in 1 until width - 1) {

                    val i = y * width + x

                    if (image[i] == 0) continue

                    val p2 = image[(y - 1) * width + x]
                    val p3 = image[(y - 1) * width + x + 1]
                    val p4 = image[y * width + x + 1]
                    val p5 = image[(y + 1) * width + x + 1]
                    val p6 = image[(y + 1) * width + x]
                    val p7 = image[(y + 1) * width + x - 1]
                    val p8 = image[y * width + x - 1]
                    val p9 = image[(y - 1) * width + x - 1]

                    val neighbors = intArrayOf(
                        p2, p3, p4, p5, p6, p7, p8, p9
                    )

                    val count = neighbors.sum()

                    if (count !in 2..6) continue

                    var transitions = 0

                    for (j in neighbors.indices) {
                        if (
                            neighbors[j] == 0 &&
                            neighbors[(j + 1) % 8] == 1
                        ) {
                            transitions++
                        }
                    }

                    if (transitions != 1) continue

                    if (p2 * p4 * p8 != 0) continue
                    if (p2 * p6 * p8 != 0) continue

                    remove[i] = true
                }
            }

            for (i in image.indices) {
                if (remove[i]) {
                    image[i] = 0
                    changed = true
                }
            }

        } while (changed)
    }
}
