package com.example.omr

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

data class OmrReadResult(
    val answers: List<Char?>,
    val correct: Int,
    val wrong: Int,
    val blank: Int,
    val net: Double,
    val score: Double,
    val confidence: Double,
    val warnings: List<String> = emptyList()
)

object OmrReader {
    private const val OUT_W = 1000
    private const val OUT_H = 1414
    private const val MIN_FILL = 0.16
    private const val CLEAR_MARGIN = 0.035

    fun read(
        source: Bitmap,
        questionCount: Int,
        optionCount: Int,
        answerKey: List<Char>,
        negativePerWrong: Double = 0.25
    ): OmrReadResult {
        require(questionCount in 1..100)
        require(optionCount in 2..5)
        val normalized = normalize(source)
        val aligned = tryPerspectiveAlign(normalized)
        val answers = ArrayList<Char?>(questionCount)
        val confidences = ArrayList<Double>()
        val warnings = mutableListOf<String>()
        val rows = ceil(questionCount / 2.0).toInt()

        for (q in 0 until questionCount) {
            val column = if (q < rows) 0 else 1
            val row = if (column == 0) q else q - rows
            val xBase = if (column == 0) 0.16 else 0.56
            val xSpan = 0.28
            val y = 0.235 + (if (rows == 1) 0.0 else row.toDouble() / (rows - 1)) * 0.68
            val scores = DoubleArray(optionCount)
            for (option in 0 until optionCount) {
                val x = xBase + (if (optionCount == 1) 0.0 else option.toDouble() / (optionCount - 1)) * xSpan
                scores[option] = fillRatio(aligned, x, y)
            }
            val order = scores.indices.sortedByDescending { scores[it] }
            val best = order.first()
            val second = if (order.size > 1) scores[order[1]] else 0.0
            val bestScore = scores[best]
            val margin = bestScore - second
            when {
                bestScore < MIN_FILL -> answers += null
                margin < CLEAR_MARGIN -> {
                    answers += null
                    warnings += "Soru ${q + 1}: çift/kararsız işaret"
                }
                else -> {
                    answers += ('A'.code + best).toChar()
                    confidences += min(1.0, 0.45 + margin * 5.0 + bestScore * 0.35)
                }
            }
        }

        var correct = 0
        var wrong = 0
        var blank = 0
        val usableKey = answerKey.take(questionCount)
        for (i in 0 until questionCount) {
            val answer = answers[i]
            val expected = usableKey.getOrNull(i)
            when {
                answer == null || expected == null -> blank++
                answer == expected -> correct++
                else -> wrong++
            }
        }
        val net = correct - wrong * negativePerWrong
        val score = max(0.0, net / questionCount * 100.0)
        val confidence = if (confidences.isEmpty()) 0.0 else confidences.average()
        if (usableKey.size < questionCount) warnings += "Cevap anahtarı soru sayısından kısa."
        if (confidence < 0.62) warnings += "Okuma güveni düşük; formu yeniden ve daha aydınlık ortamda okutun."
        return OmrReadResult(answers, correct, wrong, blank, net, score, confidence, warnings.distinct())
    }

    private fun normalize(source: Bitmap): Bitmap {
        val scale = min(1.0, OUT_W.toDouble() / source.width.toDouble())
        val w = max(1, (source.width * scale).toInt())
        val h = max(1, (source.height * scale).toInt())
        return if (w == source.width && h == source.height) source else Bitmap.createScaledBitmap(source, w, h, true)
    }

    private fun tryPerspectiveAlign(bitmap: Bitmap): Bitmap {
        val points = listOf(
            findMarker(bitmap, true, true),
            findMarker(bitmap, false, true),
            findMarker(bitmap, false, false),
            findMarker(bitmap, true, false)
        )
        if (points.any { it == null }) return Bitmap.createScaledBitmap(bitmap, OUT_W, OUT_H, true)
        val src = points.map { it!! }
        val dst = listOf(P(40f, 40f), P((OUT_W - 40).toFloat(), 40f), P((OUT_W - 40).toFloat(), (OUT_H - 40).toFloat()), P(40f, (OUT_H - 40).toFloat()))
        return warp(bitmap, dst, src)
    }

    private fun findMarker(b: Bitmap, left: Boolean, top: Boolean): P? {
        val xStart = if (left) 0 else (b.width * 0.70).toInt()
        val xEnd = if (left) (b.width * 0.30).toInt() else b.width
        val yStart = if (top) 0 else (b.height * 0.70).toInt()
        val yEnd = if (top) (b.height * 0.30).toInt() else b.height
        val size = max(18, min(b.width, b.height) / 28)
        var best: P? = null
        var bestScore = 0.0
        val step = max(5, size / 5)
        var y = yStart + size
        while (y < yEnd - size) {
            var x = xStart + size
            while (x < xEnd - size) {
                val score = darkness(b, x - size / 2, y - size / 2, x + size / 2, y + size / 2)
                if (score > bestScore) { bestScore = score; best = P(x.toFloat(), y.toFloat()) }
                x += step
            }
            y += step
        }
        return if (bestScore >= 0.72) best else null
    }

    private fun fillRatio(b: Bitmap, fx: Double, fy: Double): Double {
        val cx = (b.width * fx).toInt()
        val cy = (b.height * fy).toInt()
        val radius = max(5, min(b.width, b.height) / 120)
        return darkness(b, cx - radius, cy - radius, cx + radius, cy + radius)
    }

    private fun darkness(b: Bitmap, l: Int, t: Int, r: Int, bot: Int): Double {
        val x0 = l.coerceIn(0, b.width - 1)
        val y0 = t.coerceIn(0, b.height - 1)
        val x1 = r.coerceIn(x0 + 1, b.width)
        val y1 = bot.coerceIn(y0 + 1, b.height)
        var dark = 0
        var total = 0
        val sx = max(1, (x1 - x0) / 16)
        val sy = max(1, (y1 - y0) / 16)
        var y = y0
        while (y < y1) {
            var x = x0
            while (x < x1) {
                val c = b.getPixel(x, y)
                val gray = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
                if (gray < 145) dark++
                total++
                x += sx
            }
            y += sy
        }
        return if (total == 0) 0.0 else dark.toDouble() / total
    }

    private data class P(val x: Float, val y: Float)

    private fun warp(source: Bitmap, dst: List<P>, src: List<P>): Bitmap {
        val h = homography(dst, src)
        val out = Bitmap.createBitmap(OUT_W, OUT_H, Bitmap.Config.ARGB_8888)
        for (y in 0 until OUT_H) {
            for (x in 0 until OUT_W) {
                val den = h[6] * x + h[7] * y + 1.0
                val sx = (h[0] * x + h[1] * y + h[2]) / den
                val sy = (h[3] * x + h[4] * y + h[5]) / den
                val ix = sx.toInt().coerceIn(0, source.width - 1)
                val iy = sy.toInt().coerceIn(0, source.height - 1)
                out.setPixel(x, y, source.getPixel(ix, iy))
            }
        }
        return out
    }

    private fun homography(a: List<P>, b: List<P>): DoubleArray {
        val m = Array(8) { DoubleArray(9) }
        for (i in 0..3) {
            val x = a[i].x.toDouble(); val y = a[i].y.toDouble()
            val u = b[i].x.toDouble(); val v = b[i].y.toDouble()
            val r = i * 2
            m[r][0] = x; m[r][1] = y; m[r][2] = 1.0
            m[r][6] = -u * x; m[r][7] = -u * y; m[r][8] = u
            m[r + 1][3] = x; m[r + 1][4] = y; m[r + 1][5] = 1.0
            m[r + 1][6] = -v * x; m[r + 1][7] = -v * y; m[r + 1][8] = v
        }
        for (i in 0 until 8) {
            var pivot = i
            for (r in i + 1 until 8) if (abs(m[r][i]) > abs(m[pivot][i])) pivot = r
            val tmp = m[i]; m[i] = m[pivot]; m[pivot] = tmp
            val div = m[i][i].takeIf { abs(it) > 1e-10 } ?: 1e-10
            for (c in i until 9) m[i][c] /= div
            for (r in 0 until 8) if (r != i) {
                val f = m[r][i]
                for (c in i until 9) m[r][c] -= f * m[i][c]
            }
        }
        return DoubleArray(8) { m[it][8] }
    }
}