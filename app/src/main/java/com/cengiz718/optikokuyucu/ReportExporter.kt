package com.cengiz718.optikokuyucu

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import java.io.OutputStream

object ReportExporter {
    fun csv(records: List<ScanRecord>, out: OutputStream) {
        out.bufferedWriter().use { w ->
            w.write("Öğrenci;Sınav;Soru;Doğru;Yanlış;Boş;Net;Puan;Tarih\n")
            records.forEach {
                w.write(it.studentName + ";" + it.examName + ";" + it.questionCount + ";" + it.correct + ";" +
                    it.wrong + ";" + it.blank + ";" + "%.2f".format(it.net) + ";" + "%.2f".format(it.score) + ";" + it.date + "\n")
            }
        }
    }

    fun pdf(context: Context, records: List<ScanRecord>, uri: Uri) {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val canvas = page.canvas
        val paint = Paint().apply { textSize = 12f }
        canvas.drawText("OPTİK OKUYUCU - SONUÇ RAPORU", 36f, 48f, paint)
        var y = 78f
        records.take(45).forEach {
            canvas.drawText(it.studentName + " | " + it.examName + " | D:" + it.correct + " Y:" + it.wrong +
                " B:" + it.blank + " Net:" + "%.2f".format(it.net) + " P:" + "%.2f".format(it.score), 36f, y, paint)
            y += 16f
        }
        doc.finishPage(page)
        context.contentResolver.openOutputStream(uri)?.use { doc.writeTo(it) }
        doc.close()
    }
}
