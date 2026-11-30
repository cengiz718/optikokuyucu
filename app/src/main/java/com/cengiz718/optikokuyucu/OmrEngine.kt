package com.cengiz718.optikokuyucu

import android.graphics.Bitmap
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import java.io.File
import kotlin.math.max
import kotlin.math.min

object OmrEngine {
    private const val OPTIONS = 5
    private const val DARK_PIXEL = 125
    private const val FILL_THRESHOLD = 0.18
    private const val MIN_MARGIN = 0.035

    fun read(file: File, questionCount: Int, answerKey: String): OmrResult {
        require(questionCount in listOf(20, 40, 50, 60))
        val source = android.graphics.BitmapFactory.decodeFile(file.absolutePath) ?: error("Fotoğraf okunamadı.")
        val bitmap = rotateFromExif(source, file)
        val normalized = cropPage(bitmap)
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
                    scores[option] = darkness(normalized, x0 + optionWidth * 0.28, y0 + rowHeight * 0.20,
                        x0 + optionWidth * 0.72, y0 + rowHeight * 0.80)
                }
                val order = scores.indices.sortedByDescending { scores[it] }
                val best = order[0]
                val second = scores[order[1]]
                val bestScore = scores[best]
                val margin = bestScore - second
                if (bestScore >= FILL_THRESHOLD && margin >= MIN_MARGIN) {
                    detected[question] = ('A'.code + best).toChar()
                    confidence += min(1.0, bestScore + margin)
                }
            }
        }

        val key = answerKey.filter { it in "ABCDE" }.take(questionCount)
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
        val w = bitmap.width; val h = bitmap.height
        val l = (w * 0.035).toInt(); val t = (h * 0.035).toInt()
        val r = (w * 0.965).toInt(); val b = (h * 0.965).toInt()
        return Bitmap.createBitmap(bitmap, l, t, r - l, b - t)
    }

    private fun darkness(bitmap: Bitmap, fx0: Double, fy0: Double, fx1: Double, fy1: Double): Double {
        val x0 = (bitmap.width * fx0).toInt().coerceIn(0, bitmap.width - 1)
        val y0 = (bitmap.height * fy0).toInt().coerceIn(0, bitmap.height - 1)
        val x1 = (bitmap.width * fx1).toInt().coerceIn(x0 + 1, bitmap.width)
        val y1 = (bitmap.height * fy1).toInt().coerceIn(y0 + 1, bitmap.height)
        var dark = 0; var total = 0
        val stepX = max(1, (x1 - x0) / 20); val stepY = max(1, (y1 - y0) / 20)
        var y = y0
        while (y < y1) {
            var x = x0
            while (x < x1) {
                val c = bitmap.getPixel(x, y)
                val gray = Color.red(c) * 0.299 + Color.green(c) * 0.587 + Color.blue(c) * 0.114
                if (gray < DARK_PIXEL) dark++
                total++; x += stepX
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
        } catch (_: Exception) { bitmap }
    }
}
