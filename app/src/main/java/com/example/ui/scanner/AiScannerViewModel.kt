package com.example.ui.scanner

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Exam
import com.example.data.ExamResult
import com.example.data.Student
import com.example.data.TestRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiScannerViewModel"

sealed interface ScanUiState {
    data object Idle : ScanUiState
    data object Scanning : ScanUiState
    data class Success(val result: ExamResult) : ScanUiState
    data class Error(val message: String) : ScanUiState
}

class AiScannerViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private val gradingSchema = Schema.obj(
        properties = mapOf(
            "score" to Schema.double(description = "Calculated score out of 100"),
            "correctCount" to Schema.integer(description = "Number of correct answers"),
            "incorrectCount" to Schema.integer(description = "Number of incorrect answers"),
            "emptyCount" to Schema.integer(description = "Number of empty or unattempted answers"),
            "studentAnswers" to Schema.string(description = "Comma separated student answers e.g. A,B,C,D,X")
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = gradingSchema
            }
        )
    }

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
                val promptText = buildString {
                    append("You are an expert optical mark recognition (OMR) exam reader and teacher assistant. ")
                    append("Evaluate the student's exam paper for Exam: '${exam.title}' (Subject: ${exam.subject}). ")
                    append("Total Questions: ${exam.totalQuestions}. ")
                    append("Official Answer Key: ${exam.answerKey}. ")
                    if (!manualAnswers.isNullOrBlank()) {
                        append("Student submitted manual answers: $manualAnswers. ")
                    }
                    if (bitmap != null) {
                        append("Analyze the attached test paper image for student markings corresponding to each question number. ")
                    }
                    append("Grade the exam against the answer key. Calculate the score (0 to 100), correctCount, incorrectCount, emptyCount, and studentAnswers format (e.g. A,B,C,D,X). Return strict JSON matching the schema.")
                }

                val response = withTimeout(60_000L) {
                    if (bitmap != null) {
                        model.generateContent(
                            content {
                                text(promptText)
                                image(bitmap)
                            }
                        )
                    } else {
                        model.generateContent(promptText)
                    }
                }

                val jsonText = response.text ?: throw IllegalStateException("Model returned empty text.")
                val json = JSONObject(jsonText)
                val score = json.optDouble("score", 0.0)
                val correctCount = json.optInt("correctCount", 0)
                val incorrectCount = json.optInt("incorrectCount", 0)
                val emptyCount = json.optInt("emptyCount", 0)
                val studentAnswers = json.optString("studentAnswers", manualAnswers ?: "")

                val examResult = ExamResult(
                    userId = userId,
                    examId = exam.id,
                    examTitle = exam.title,
                    studentId = student.id,
                    studentName = student.name,
                    studentNumber = student.studentNumber,
                    score = score,
                    correctCount = correctCount,
                    incorrectCount = incorrectCount,
                    emptyCount = emptyCount,
                    studentAnswers = studentAnswers
                )

                val saveResult = repository.saveResult(userId, examResult)
                if (saveResult.isSuccess) {
                    _uiState.value = ScanUiState.Success(examResult)
                    onSaved()
                } else {
                    _uiState.value = ScanUiState.Error("Failed to save result to Firestore.")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Grading failed", e)
                _uiState.value = ScanUiState.Error(e.localizedMessage ?: "Exam grading failed.")
            }
        }
    }

    fun resetState() {
        _uiState.value = ScanUiState.Idle
    }
}
