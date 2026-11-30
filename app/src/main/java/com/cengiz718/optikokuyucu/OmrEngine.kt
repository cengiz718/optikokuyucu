package com.cengiz718.optikokuyucu

import android.graphics.Bitmap
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Offline OMR reader for the supported two-column, five-choice answer sheet.
 * Uses a page-wide Otsu threshold so scans with different exposure levels
 * are less dependent on a single hard-coded brightness value.
 */
object OmrEngine {
    private const val OPTIONS = 5
    private const val FILL_THRESHOLD = 0.18
    private const val MIN_MARGIN = 0.035
    private const val AMBIGUOUS_MARGIN = 0.025

    fun read(file: File, questionCount: Int, answerKey: String): OmrResult {
        require(questionCount in listOf(20, 40, 50, 60)) { "Desteklenmeyen soru sayısı." }
        require(answerKey.count { it.uppercaseChar() in 'A'..'E' } >= questionCount) {
            "Cevap anahtarı eksik. Ayarlardan tüm cevapları girin."
        }

        val source = android.graphics.BitmapFactory.decodeFile(file.absolutePath)
            ?: error("Fotoğraf okunamadı. Formu yeniden çekin.")
        require(source.width >= 600 && source.height >= 600) {
            "Fotoğraf çözünürlüğü yetersiz. Formu daha yakından ve net çekin."
        }

        val bitmap = rotateFromExif(source, file)
        val normalized = cropPage(bitmap)
        val threshold = otsuThreshold(normalized)
        val detected = MutableList<Char?>(questionCount) { null }
        val confidence = mutableListOf<Double>()
        val rowsPerBlock = questionCount / 2

        for (block in 0 until 2) {
            val left = if (block == 0) 0.06 else 0.52
            val right = if (block == 0) 0.48 else 0.94
            val top = 0.10
            val bottom = 0.94
            val blockWidth = right - left
            val rowHeight = (bottom - top) / rowsPerBlock
            val optionWidth = blockWidth / OPTIONS

            for (row in 0 until rowsPerBlock) {
                val question = block * rowsPerBlock + row
                val scores = DoubleArray(OPTIONS)
                for (option in 0 until OPTIONS) {
                    val x0 = left + option * optionWidth
                    val y0 = top + row * rowHeight
                    scores[option] = darkness(
                        normalized,
                        x0 + optionWidth * 0.28, y0 + rowHeight * 0.20,
                        x0 + optionWidth * 0.72, y0 + rowHeight * 0.80,
                        threshold
                    )
                }

                val order = scores.indices.sortedByDescending { scores[it] }
                val best = order[0]
                val bestScore = scores[best]
                val secondScore = scores[order[1]]
                val margin = bestScore - secondScore

                // A faint mark or two similarly dark marks is deliberately left
                // unanswered instead of guessing and producing a false result.
                if (bestScore >= FILL_THRESHOLD && margin >= max(MIN_MARGIN, AMBIGUOUS_MARGIN)) {
                    detected[question] = ('A'.code + best).toChar()
                    confidence += min(1.0, bestScore + margin)
                }
            }
        }

        val key = answerKey.uppercase().filter { it in "ABCDE" }.take(questionCount)
        var correct = 0
        var wrong = 0
        var blank = 0
        for (i in 0 until questionCount) {
            val answer = detected[i]
            val expected = key.getOrNull(i)
            if (answer == null || expected == null) blank++
            else if (answer == expected) correct++ else wrong++
        }
        val net = correct - wrong / 4.0
        val score = max(0.0, net / questionCount * 100.0)
        val conf = if (confidence.isEmpty()) 0.0 else confidence.average()
        return OmrResult(detected, correct, wrong, blank, net, score, conf)
    }

    private fun cropPage(bitmap: Bitmap): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val l = (w * 0.035).toInt().coerceIn(0, w - 2)
        val t = (h * 0.035).toInt().coerceIn(0, h - 2)
        val r = (w * 0.965).toInt().coerceIn(l + 1, w)
        val b = (h * 0.965).toInt().coerceIn(t + 1, h)
        return Bitmap.createBitmap(bitmap, l, t, r - l, b - t)
    }

    private fun otsuThreshold(bitmap: Bitmap): Int {
        val histogram = IntArray(256)
        val stepX = max(1, bitmap.width / 180)
        val stepY = max(1, bitmap.height / 180)
        var total = 0
        var sum = 0.0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val c = bitmap.getPixel(x, y)
                val gray = (Color.red(c) * 0.299 + Color.green(c) * 0.587 + Color.blue(c) * 0.114).toInt().coerceIn(0, 255)
                histogram[gray]++
                total++
                sum += gray
                x += stepX
            }
            y += stepY
        }

        var backgroundWeight = 0
        var backgroundSum = 0.0
        var bestVariance = -1.0
        var threshold = 125
        for (i in 0..255) {
            backgroundWeight += histogram[i]
            if (backgroundWeight == 0) continue
            val foregroundWeight = total - backgroundWeight
            if (foregroundWeight == 0) break
            backgroundSum += i.toDouble() * histogram[i]
            val meanBackground = backgroundSum / backgroundWeight
            val meanForeground = (sum - backgroundSum) / foregroundWeight
            val variance = backgroundWeight.toDouble() * foregroundWeight *
                (meanBackground - meanForeground) * (meanBackground - meanForeground)
            if (variance > bestVariance) {
                bestVariance = variance
                threshold = i
            }
        }
        return threshold.coerceIn(70, 200)
    }

    private fun darkness(
        bitmap: Bitmap,
        fx0: Double, fy0: Double, fx1: Double, fy1: Double,
        threshold: Int
    ): Double {
        val x0 = (bitmap.width * fx0).toInt().coerceIn(0, bitmap.width - 1)
        val y0 = (bitmap.height * fy0).toInt().coerceIn(0, bitmap.height - 1)
        val x1 = (bitmap.width * fx1).toInt().coerceIn(x0 + 1, bitmap.width)
        val y1 = (bitmap.height * fy1).toInt().coerceIn(y0 + 1, bitmap.height)
        var dark = 0
        var total = 0
        val stepX = max(1, (x1 - x0) / 24)
        val stepY = max(1, (y1 - y0) / 24)
        var y = y0
        while (y < y1) {
            var x = x0
            while (x < x1) {
                val c = bitmap.getPixel(x, y)
                val gray = Color.red(c) * 0.299 + Color.green(c) * 0.587 + Color.blue(c) * 0.114
                if (gray < threshold) dark++
                total++
                x += stepX
            }
            y += stepY
        }
        return if (total == 0) 0.0 else dark.toDouble() / total
    }

    private fun rotateFromExif(bitmap: Bitmap, file: File): Bitmap {
        return try {
            val exif = ExifInterface(file)
            when (exif.rotationDegrees) {
                90, 180, 270 -> {
                    val matrix = android.graphics.Matrix().apply { postRotate(exif.rotationDegrees.toFloat()) }
                    Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                }
                else -> bitmap
            }
        } catch (_: Exception) {
            bitmap
        }
    }
}
