package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class TestRepository(context: Context) {
    private val dbId = context.getString(R.string.firestore_database_id)
    private val firestore = FirebaseFirestore.getInstance(dbId)
    private val localResults = LocalResultStore(context)

    fun observeExams(userId: String): Flow<List<Exam>> = callbackFlow {
        if (userId.isBlank()) { trySend(emptyList()); awaitClose {}; return@callbackFlow }
        val listener = firestore.collection("users").document(userId).collection("exams")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) { Log.w("TestRepository", "Exams offline/error", error); trySend(emptyList()); return@addSnapshotListener }
                trySend(snapshot?.documents?.mapNotNull { d -> d.toObject(Exam::class.java)?.copy(id = d.id) } ?: emptyList())
            }
        awaitClose { listener.remove() }
    }

    suspend fun addExam(userId: String, exam: Exam): Result<Unit> = runCatching {
        firestore.collection("users").document(userId).collection("exams").document().set(exam.copy(userId = userId)).await()
    }

    suspend fun deleteExam(userId: String, examId: String): Result<Unit> = runCatching {
        firestore.collection("users").document(userId).collection("exams").document(examId).delete().await()
    }

    fun observeStudents(userId: String): Flow<List<Student>> = callbackFlow {
        if (userId.isBlank()) { trySend(emptyList()); awaitClose {}; return@callbackFlow }
        val listener = firestore.collection("users").document(userId).collection("students")
            .orderBy("name")
            .addSnapshotListener { snapshot, error ->
                if (error != null) { Log.w("TestRepository", "Students offline/error", error); trySend(emptyList()); return@addSnapshotListener }
                trySend(snapshot?.documents?.mapNotNull { d -> d.toObject(Student::class.java)?.copy(id = d.id) } ?: emptyList())
            }
        awaitClose { listener.remove() }
    }

    suspend fun addStudent(userId: String, student: Student): Result<Unit> = runCatching {
        firestore.collection("users").document(userId).collection("students").document().set(student.copy(userId = userId)).await()
    }

    suspend fun deleteStudent(userId: String, studentId: String): Result<Unit> = runCatching {
        firestore.collection("users").document(userId).collection("students").document(studentId).delete().await()
    }

    fun observeResults(userId: String): Flow<List<ExamResult>> = callbackFlow {
        val localJob = launch {
            localResults.results.collectLatest { all ->
                trySend(all.filter { it.userId == userId })
            }
        }
        if (userId.isBlank()) {
            awaitClose { localJob.cancel() }
            return@callbackFlow
        }

        val listener = firestore.collection("users").document(userId).collection("results")
            .orderBy("gradedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("TestRepository", "Results offline; local cache is active.", error)
                    return@addSnapshotListener
                }
                val cloud = snapshot?.documents?.mapNotNull { d ->
                    d.toObject(ExamResult::class.java)?.copy(id = d.id)
                } ?: emptyList()
                localResults.mergeCloud(cloud)
                launch {
                    localResults.results.value.filter { it.userId == userId }.forEach { cached ->
                        runCatching {
                            firestore.collection("users").document(userId).collection("results")
                                .document(cached.id).set(cached).await()
                        }
                    }
                }
            }
        awaitClose { listener.remove(); localJob.cancel() }
    }

    suspend fun saveResult(userId: String, result: ExamResult): Result<Unit> {
        val docRef = firestore.collection("users").document(userId).collection("results").document()
        val local = localResults.save(result.copy(userId = userId, id = docRef.id))
        return try {
            docRef.set(local).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w("TestRepository", "Result saved locally; cloud sync pending.", e)
            Result.success(Unit)
        }
    }
}