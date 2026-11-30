package com.example.data

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

@IgnoreExtraProperties
data class Exam(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "",
    val date: String = "",
    val totalQuestions: Int = 20,
    val answerKey: String = "", // e.g. "A,B,C,D,E,A,B,C,D,E,..."
    @ServerTimestamp val createdAt: Date? = null
)

@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val studentNumber: String = "",
    val className: String = "",
    @ServerTimestamp val createdAt: Date? = null
)

@IgnoreExtraProperties
data class ExamResult(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examId: String = "",
    val examTitle: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentNumber: String = "",
    val score: Double = 0.0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val emptyCount: Int = 0,
    val studentAnswers: String = "", // e.g. "A,B,C,X,E..."
    @ServerTimestamp val gradedAt: Date? = null
)
