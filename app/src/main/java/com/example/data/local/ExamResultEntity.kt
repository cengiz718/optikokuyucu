package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "past_exam_results")
data class ExamResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val examTitle: String,
    val examDate: String,
    val score: Double,
    val studentIdentifier: String, // student name or student number
    val gradedTimestamp: Long = System.currentTimeMillis()
)
