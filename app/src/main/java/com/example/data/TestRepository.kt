package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class TestRepository(context: Context) {
    private val dbId = context.getString(R.string.firestore_database_id)
    private val firestore = FirebaseFirestore.getInstance(dbId)

    fun observeExams(userId: String): Flow<List<Exam>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val listener = firestore.collection("users")
            .document(userId)
            .collection("exams")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("TestRepository", "Error observing exams", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val exams = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Exam::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(exams)
            }
        awaitClose { listener.remove() }
    }

    suspend fun addExam(userId: String, exam: Exam): Result<Unit> {
        return try {
            val docRef = firestore.collection("users").document(userId).collection("exams").document()
            val newExam = exam.copy(userId = userId, id = docRef.id)
            docRef.set(newExam).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteExam(userId: String, examId: String): Result<Unit> {
        return try {
            firestore.collection("users").document(userId).collection("exams").document(examId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeStudents(userId: String): Flow<List<Student>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val listener = firestore.collection("users")
            .document(userId)
            .collection("students")
            .orderBy("name")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("TestRepository", "Error observing students", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val students = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Student::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(students)
            }
        awaitClose { listener.remove() }
    }

    suspend fun addStudent(userId: String, student: Student): Result<Unit> {
        return try {
            val docRef = firestore.collection("users").document(userId).collection("students").document()
            val newStudent = student.copy(userId = userId, id = docRef.id)
            docRef.set(newStudent).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteStudent(userId: String, studentId: String): Result<Unit> {
        return try {
            firestore.collection("users").document(userId).collection("students").document(studentId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeResults(userId: String): Flow<List<ExamResult>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val listener = firestore.collection("users")
            .document(userId)
            .collection("results")
            .orderBy("gradedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("TestRepository", "Error observing results", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val results = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(ExamResult::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(results)
            }
        awaitClose { listener.remove() }
    }

    suspend fun saveResult(userId: String, result: ExamResult): Result<Unit> {
        return try {
            val docRef = firestore.collection("users").document(userId).collection("results").document()
            val newResult = result.copy(userId = userId, id = docRef.id)
            docRef.set(newResult).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
