package com.cengiz718.optikokuyucu

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Storage(context: Context) {
    private val prefs = context.getSharedPreferences("omr", Context.MODE_PRIVATE)
    var answerKey: String
        get() = prefs.getString("answer_key", "") ?: ""
        set(value) { prefs.edit().putString("answer_key", value).apply() }
    var questionCount: Int
        get() = prefs.getInt("question_count", 50)
        set(value) { prefs.edit().putInt("question_count", value).apply() }

    fun save(record: ScanRecord) {
        val old = JSONArray(prefs.getString("history", "[]"))
        val out = JSONArray()
        out.put(JSONObject().apply {
            put("id", record.id); put("student", record.studentName); put("exam", record.examName)
            put("questions", record.questionCount); put("correct", record.correct); put("wrong", record.wrong)
            put("blank", record.blank); put("net", record.net); put("score", record.score); put("date", record.date)
        })
        for (i in 0 until minOf(old.length(), 99)) out.put(old.getJSONObject(i))
        prefs.edit().putString("history", out.toString()).apply()
    }

    fun history(): List<ScanRecord> {
        val a = JSONArray(prefs.getString("history", "[]"))
        return buildList {
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                add(ScanRecord(o.getLong("id"), o.getString("student"), o.getString("exam"),
                    o.getInt("questions"), o.getInt("correct"), o.getInt("wrong"), o.getInt("blank"),
                    o.getDouble("net"), o.getDouble("score"), o.getString("date")))
            }
        }
    }
}
