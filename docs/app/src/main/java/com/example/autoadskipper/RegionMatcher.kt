package com.example.autoadskipper

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

object RegionMatcher {

    /**
     * Compares two same-sized bitmaps pixel-by-pixel (with a light sampling step for speed)
     * and returns a similarity percentage between 0 and 100.
     */
    fun calculateSimilarityPercent(template: Bitmap, current: Bitmap): Double {
        if (template.width != current.width || template.height != current.height) {
            val scaled = Bitmap.createScaledBitmap(current, template.width, template.height, false)
            val score = comparePixels(template, scaled)
            scaled.recycle()
            return score
        }
        return comparePixels(template, current)
    }

    private fun comparePixels(a: Bitmap, b: Bitmap): Double {
        val width = a.width
        val height = a.height
        if (width == 0 || height == 0) return 0.0

        val stepX = (width / 40).coerceAtLeast(1)
        val stepY = (height / 40).coerceAtLeast(1)

        var totalSamples = 0
        var totalSimilarity = 0.0

        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val p1 = a.getPixel(x, y)
                val p2 = b.getPixel(x, y)

                val dr = abs(Color.red(p1) - Color.red(p2))
                val dg = abs(Color.green(p1) - Color.green(p2))
                val db = abs(Color.blue(p1) - Color.blue(p2))

                val diff = (dr + dg + db) / 765.0
                totalSimilarity += (1.0 - diff)
                totalSamples++
                x += stepX
            }
            y += stepY
        }

        return if (totalSamples == 0) 0.0 else (totalSimilarity / totalSamples) * 100.0
    }
}
