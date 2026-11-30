package com.example.forms

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import kotlin.math.ceil

object FormPdfGenerator {
    fun write(context: Context, uri: Uri, title: String, questionCount: Int, optionCount: Int) {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        drawForm(page.canvas, title, questionCount, optionCount)
        document.finishPage(page)
        context.contentResolver.openOutputStream(uri)?.use { document.writeTo(it) }
            ?: error("PDF dosyası oluşturulamadı.")
        document.close()
    }

    private fun drawForm(canvas: Canvas, title: String, questionCount: Int, optionCount: Int) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 13f }
        val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 18f; typeface = Typeface.DEFAULT_BOLD }
        canvas.drawColor(Color.WHITE)

        val margin = 24f
        val marker = 22f
        p.style = Paint.Style.FILL
        canvas.drawRect(margin, margin, margin + marker, margin + marker, p)
        canvas.drawRect(w - margin - marker, margin, w - margin, margin + marker, p)
        canvas.drawRect(w - margin - marker, h - margin - marker, w - margin, h - margin, p)
        canvas.drawRect(margin, h - margin - marker, margin + marker, h - margin, p)

        canvas.drawText(title, margin + 8, 78f, bold)
        canvas.drawText("Ad Soyad:", margin + 8, 104f, text)
        canvas.drawLine(92f, 106f, 300f, 106f, p)
        canvas.drawText("Öğrenci No:", 320f, 104f, text)
        canvas.drawLine(392f, 106f, 565f, 106f, p)
        canvas.drawText("Soru sayısı: ${questionCount}   Şık: ${"ABCDE".take(optionCount)}", margin + 8, 128f, text)
        canvas.drawText("Her soruda yalnızca bir seçeneği tamamen doldurun.", margin + 8, 148f, text)

        val rows = ceil(questionCount / 2.0).toInt()
        val top = 170f
        val bottom = h - 50f
        val rowGap = if (rows <= 1) 0f else (bottom - top) / (rows - 1)
        val colCenters = listOf(w * 0.29f, w * 0.71f)
        val optionSpan = 84f
        val radius = if (rows >= 25) 6f else 7f

        for (q in 0 until questionCount) {
            val col = if (q < rows) 0 else 1
            val row = if (col == 0) q else q - rows
            val y = top + row * rowGap
            val baseX = colCenters[col] - optionSpan / 2f
            text.textSize = 9f
            canvas.drawText("${q + 1}", baseX - 28f, y + 3f, text)
            for (o in 0 until optionCount) {
                val x = baseX + o * (optionSpan / (optionCount - 1).coerceAtLeast(1))
                p.style = Paint.Style.STROKE
                p.strokeWidth = 1.2f
                canvas.drawCircle(x, y, radius, p)
                text.textSize = 7f
                canvas.drawText(("A".code + o).toChar().toString(), x - 2.3f, y - 9f, text)
            }
            p.style = Paint.Style.FILL
        }
        text.textSize = 7f
        canvas.drawText("OPTIK OKUYUCU PRO • Form kimliği: ${questionCount}-${optionCount}", margin + 8, h - 10f, text)
    }
}