package com.example.autoadskipper

import android.graphics.Bitmap
import android.graphics.Point
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class ImageAdDetector {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val targetTexts = listOf("skip", "reklamı geç", "geç", "close", "kapat", ">>", "x")

    fun detectAdButton(bitmap: Bitmap, onResult: (Point?) -> Unit) {
        val width = bitmap.width
        val height = bitmap.height

        val cropHeight = (height * 0.22).toInt().coerceAtLeast(1)
        val topAreaBitmap = Bitmap.createBitmap(bitmap, 0, 0, width, cropHeight)

        val image = InputImage.fromBitmap(topAreaBitmap, 0)

        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                var foundPoint: Point? = null

                for (block in visionText.textBlocks) {
                    for (line in block.lines) {
                        val text = line.text.trim().lowercase()
                        val rect: Rect = line.boundingBox ?: continue
                        val isCorner = rect.centerX() < (width * 0.25) || rect.centerX() > (width * 0.75)

                        if (isCorner && isMatch(text)) {
                            foundPoint = Point(rect.centerX(), rect.centerY())
                            break
                        }
                    }
                    if (foundPoint != null) break
                }

                topAreaBitmap.recycle()
                onResult(foundPoint)
            }
            .addOnFailureListener {
                topAreaBitmap.recycle()
                onResult(null)
            }
    }

    private fun isMatch(text: String): Boolean {
        return targetTexts.any { target ->
            text == target || (target.length > 2 && text.contains(target))
        }
    }
}
