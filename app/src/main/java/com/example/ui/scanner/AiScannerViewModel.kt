package com.example.ui.scanner

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Exam
import com.example.data.ExamResult
import com.example.data.Student
import com.example.data.TestRepository
import com.example.omr.OmrReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ScanUiState {
    data object Idle : ScanUiState
    data object Scanning : ScanUiState
    data class Success(val result: ExamResult, val warnings: List<String>) : ScanUiState
    data class Error(val message: String) : ScanUiState
}

class AiScannerViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    fun gradeExamPaper(
        userId: String,
        exam: Exam,
        student: Student,
        bitmap: Bitmap?,
        manualAnswers: String?,
        repository: TestRepository,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.value = ScanUiState.Scanning
            try {
                val result = withContext(Dispatchers.Default) {
                    val key = exam.normalizedKey()
                    if (bitmap != null) {
                        OmrReader.read(
                            source = bitmap,
                            questionCount = exam.totalQuestions,
                            optionCount = exam.optionCount.coerceIn(2, 5),
                            answerKey = key,
                            negativePerWrong = exam.negativePerWrong
                        )
                    } else {
                        val answers = parseAnswers(manualAnswers.orEmpty(), exam.totalQuestions, exam.optionCount)
                        val correct = answers.indices.count { answers[it] != null && answers[it] == key.getOrNull(it) }
                        val wrong = answers.indices.count { answers[it] != null && key.getOrNull(it) != null && answers[it] != key[it] }
                        val blank = exam.totalQuestions - correct - wrong
                        val net = correct - wrong * exam.negativePerWrong
                        val score = (net / exam.totalQuestions * 100.0).coerceAtLeast(0.0)
                        com.example.omr.OmrReadResult(answers, correct, wrong, blank, net, score, 1.0)
                    }
                }

                val examResult = ExamResult(
                    userId = userId,
                    examId = exam.id,
                    examTitle = exam.title,
                    studentId = student.id,
                    studentName = student.name,
                    studentNumber = student.studentNumber,
                    score = result.score,
                    correctCount = result.correct,
                    incorrectCount = result.wrong,
                    emptyCount = result.blank,
                    net = result.net,
                    confidence = result.confidence,
                    studentAnswers = result.answers.joinToString(",") { it?.toString() ?: "X" }
                )

                val saved = repository.saveResult(userId, examResult)
                if (saved.isSuccess) {
                    _uiState.value = ScanUiState.Success(examResult, result.warnings)
                    onSaved()
                } else {
                    _uiState.value = ScanUiState.Error(saved.exceptionOrNull()?.localizedMessage ?: "Sonuç kaydedilemedi.")
                }
            } catch (e: Exception) {
                _uiState.value = ScanUiState.Error(e.localizedMessage ?: "Optik form okunamadı.")
            }
        }
    }

    fun resetState() {
        _uiState.value = ScanUiState.Idle
    }

    private fun parseAnswers(raw: String, count: Int, optionCount: Int): List<Char?> {
        val cleaned = raw.uppercase()
            .filter { it in "ABCDE,X;" || it == ',' }
            .replace(';', ',')
        val tokens = cleaned.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        return (0 until count).map { i ->
            val token = tokens.getOrNull(i) ?: return@map null
            val c = token.firstOrNull() ?: return@map null
            if (c in "ABCDE" && c.code - 'A'.code < optionCount) c else null
        }
    }
}