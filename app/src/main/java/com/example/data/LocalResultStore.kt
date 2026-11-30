package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class LocalResultStore(context: Context) {
    private val prefs = context.getSharedPreferences("optik_local_results", Context.MODE_PRIVATE)
    private val _results = MutableStateFlow(load())
    val results: StateFlow<List<ExamResult>> = _results.asStateFlow()

    fun save(result: ExamResult): ExamResult {
        val normalized = if (result.id.isBlank()) result.copy(id = "local-${UUID.randomUUID()}") else result
        val next = (_results.value.filterNot { it.id == normalized.id } + normalized)
            .sortedByDescending { it.gradedAt?.time ?: 0L }
        _results.value = next
        persist(next)
        return normalized
    }

    fun mergeCloud(cloud: List<ExamResult>) {
        val byId = LinkedHashMap<String, ExamResult>()
        _results.value.forEach { byId[it.id] = it }
        cloud.forEach { byId[it.id] = it }
        val next = byId.values.sortedByDescending { it.gradedAt?.time ?: 0L }
        _results.value = next
        persist(next)
    }

    private fun load(): List<ExamResult> = try {
        val array = JSONArray(prefs.getString("results", "[]"))
        buildList {
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                add(ExamResult(
                    id = o.optString("id"), userId = o.optString("userId"), examId = o.optString("examId"),
                    examTitle = o.optString("examTitle"), studentId = o.optString("studentId"),
                    studentName = o.optString("studentName"), studentNumber = o.optString("studentNumber"),
                    score = o.optDouble("score"), correctCount = o.optInt("correctCount"),
                    incorrectCount = o.optInt("incorrectCount"), emptyCount = o.optInt("emptyCount"),
                    net = o.optDouble("net"), confidence = o.optDouble("confidence"),
                    studentAnswers = o.optString("studentAnswers")
                ))
            }
        }
    } catch (_: Exception) { emptyList() }

    private fun persist(results: List<ExamResult>) {
        val array = JSONArray()
        results.take(500).forEach { r ->
            array.put(JSONObject().apply {
                put("id", r.id); put("userId", r.userId); put("examId", r.examId)
                put("examTitle", r.examTitle); put("studentId", r.studentId)
                put("studentName", r.studentName); put("studentNumber", r.studentNumber)
                put("score", r.score); put("correctCount", r.correctCount)
                put("incorrectCount", r.incorrectCount); put("emptyCount", r.emptyCount)
                put("net", r.net); put("confidence", r.confidence); put("studentAnswers", r.studentAnswers)
            })
        }
        prefs.edit().putString("results", array.toString()).apply()
    }
}