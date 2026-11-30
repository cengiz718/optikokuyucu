package com.cengiz718.optikokuyucu

data class OmrResult(val answers: List<Char?>, val correct: Int, val wrong: Int, val blank: Int, val net: Double, val score: Double, val confidence: Double)
data class ScanRecord(val id: Long, val studentName: String, val examName: String, val questionCount: Int, val correct: Int, val wrong: Int, val blank: Int, val net: Double, val score: Double, val date: String)
