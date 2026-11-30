package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

/**
 * Local-first repository. Firebase is optional: the app remains usable on devices
 * where google-services.json has not been supplied.
 */
class TestRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dbId = runCatching { appContext.getString(R.string.firestore_database_id) }
        .getOrDefault("")
    private val firestore: FirebaseFirestore? = runCatching {
        if (FirebaseApp.getApps(appContext).isEmpty()) null
        else if (dbId.isBlank()) FirebaseFirestore.getInstance()
        else FirebaseFirestore.getInstance(dbId)
    }.onFailure { Log.w("TestRepository", "Firebase unavailable; local mode enabled.", it) }
        .getOrNull()

    private val prefs = appContext.getSharedPreferences("optik_local_entities", Context.MODE_PRIVATE)
    private val _exams = MutableStateFlow(loadExams())
    private val _students = MutableStateFlow(loadStudents())
    private val localResults = LocalResultStore(appContext)

    fun observeExams(userId: String): Flow<List<Exam>> = callbackFlow {
        val localJob = launch {
            _exams.collectLatest { list -> trySend(list.filter { it.userId == userId }) }
        }
        val db = firestore
        if (db == null || userId == "local-user") {
            awaitClose { localJob.cancel() }
            return@callbackFlow
        }
        val listener = db.collection("users").document(userId).collection("exams")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("TestRepository", "Exams cloud sync unavailable; local data remains active.", error)
                    return@addSnapshotListener
                }
                val cloud = snapshot?.documents?.mapNotNull { d ->
                    d.toObject(Exam::class.java)?.copy(id = d.id, userId = userId)
                }.orEmpty()
                mergeExams(userId, cloud)
            }
        awaitClose { listener.remove(); localJob.cancel() }
    }

    suspend fun addExam(userId: String, exam: Exam): Result<Unit> = runCatching {
        val local = exam.copy(
            id = exam.id.ifBlank { "local-${UUID.randomUUID()}" },
            userId = userId,
            createdAt = exam.createdAt ?: Date()
        )
        _exams.value = (_exams.value.filterNot { it.id == local.id } + local)
        persistExams()
        val db = firestore
        if (db != null && userId != "local-user") {
            runCatching {
                db.collection("users").document(userId).collection("exams")
                    .document(local.id).set(local).await()
            }.onFailure { Log.w("TestRepository", "Exam saved locally; cloud sync failed.", it) }
        }
        Unit
    }

    suspend fun deleteExam(userId: String, examId: String): Result<Unit> = runCatching {
        _exams.value = _exams.value.filterNot { it.id == examId && it.userId == userId }
        persistExams()
        val db = firestore
        if (db != null && userId != "local-user") {
            runCatching {
                db.collection("users").document(userId).collection("exams").document(examId).delete().await()
            }.onFailure { Log.w("TestRepository", "Local exam deleted; cloud delete failed.", it) }
        }
        Unit
    }

    fun observeStudents(userId: String): Flow<List<Student>> = callbackFlow {
        val localJob = launch {
            _students.collectLatest { list -> trySend(list.filter { it.userId == userId }) }
        }
        val db = firestore
        if (db == null || userId == "local-user") {
            awaitClose { localJob.cancel() }
            return@callbackFlow
        }
        val listener = db.collection("users").document(userId).collection("students")
            .orderBy("name")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("TestRepository", "Students cloud sync unavailable; local data remains active.", error)
                    return@addSnapshotListener
                }
                val cloud = snapshot?.documents?.mapNotNull { d ->
                    d.toObject(Student::class.java)?.copy(id = d.id, userId = userId)
                }.orEmpty()
                mergeStudents(userId, cloud)
            }
        awaitClose { listener.remove(); localJob.cancel() }
    }

    suspend fun addStudent(userId: String, student: Student): Result<Unit> = runCatching {
        val local = student.copy(
            id = student.id.ifBlank { "local-${UUID.randomUUID()}" },
            userId = userId,
            createdAt = student.createdAt ?: Date()
        )
        _students.value = (_students.value.filterNot { it.id == local.id } + local)
        persistStudents()
        val db = firestore
        if (db != null && userId != "local-user") {
            runCatching {
                db.collection("users").document(userId).collection("students")
                    .document(local.id).set(local).await()
            }.onFailure { Log.w("TestRepository", "Student saved locally; cloud sync failed.", it) }
        }
        Unit
    }

    suspend fun deleteStudent(userId: String, studentId: String): Result<Unit> = runCatching {
        _students.value = _students.value.filterNot { it.id == studentId && it.userId == userId }
        persistStudents()
        val db = firestore
        if (db != null && userId != "local-user") {
            runCatching {
                db.collection("users").document(userId).collection("students").document(studentId).delete().await()
            }.onFailure { Log.w("TestRepository", "Local student deleted; cloud delete failed.", it) }
        }
        Unit
    }

    fun observeResults(userId: String): Flow<List<ExamResult>> = callbackFlow {
        val localJob = launch {
            localResults.results.collectLatest { all ->
                trySend(all.filter { it.userId == userId })
            }
        }
        val db = firestore
        if (db == null || userId == "local-user") {
            awaitClose { localJob.cancel() }
            return@callbackFlow
        }
        val listener = db.collection("users").document(userId).collection("results")
            .orderBy("gradedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("TestRepository", "Results offline; local cache is active.", error)
                    return@addSnapshotListener
                }
                val cloud = snapshot?.documents?.mapNotNull { d ->
                    d.toObject(ExamResult::class.java)?.copy(id = d.id, userId = userId)
                } ?: emptyList()
                localResults.mergeCloud(cloud)
                launch {
                    localResults.results.value.filter { it.userId == userId }.forEach { cached ->
                        runCatching {
                            db.collection("users").document(userId).collection("results")
                                .document(cached.id).set(cached).await()
                        }
                    }
                }
            }
        awaitClose { listener.remove(); localJob.cancel() }
    }

    suspend fun saveResult(userId: String, result: ExamResult): Result<Unit> {
        val id = result.id.ifBlank { "local-${UUID.randomUUID()}" }
        val local = localResults.save(result.copy(userId = userId, id = id))
        val db = firestore
        if (db == null || userId == "local-user") return Result.success(Unit)
        return try {
            db.collection("users").document(userId).collection("results")
                .document(local.id).set(local).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w("TestRepository", "Result saved locally; cloud sync pending.", e)
            Result.success(Unit)
        }
    }

    private fun mergeExams(userId: String, cloud: List<Exam>) {
        val byId = _exams.value.filterNot { it.userId == userId }.associateBy { it.id }.toMutableMap()
        cloud.forEach { byId[it.id] = it }
        _exams.value = byId.values.toList()
        persistExams()
    }

    private fun mergeStudents(userId: String, cloud: List<Student>) {
        val byId = _students.value.filterNot { it.userId == userId }.associateBy { it.id }.toMutableMap()
        cloud.forEach { byId[it.id] = it }
        _students.value = byId.values.toList()
        persistStudents()
    }

    private fun loadExams(): List<Exam> = runCatching {
        val array = JSONArray(prefs.getString("exams", "[]"))
        buildList {
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                add(Exam(
                    id = o.optString("id"), userId = o.optString("userId"),
                    title = o.optString("title"), subject = o.optString("subject"),
                    date = o.optString("date"), totalQuestions = o.optInt("totalQuestions", 20),
                    optionCount = o.optInt("optionCount", 5),
                    negativePerWrong = o.optDouble("negativePerWrong", 0.25),
                    answerKey = o.optString("answerKey"),
                    createdAt = o.optLong("createdAt").takeIf { it > 0L }?.let { Date(it) }
                ))
            }
        }
    }.getOrDefault(emptyList())

    private fun loadStudents(): List<Student> = runCatching {
        val array = JSONArray(prefs.getString("students", "[]"))
        buildList {
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                add(Student(
                    id = o.optString("id"), userId = o.optString("userId"),
                    name = o.optString("name"), studentNumber = o.optString("studentNumber"),
                    className = o.optString("className"),
                    createdAt = o.optLong("createdAt").takeIf { it > 0L }?.let(::Date)
                ))
            }
        }
    }.getOrDefault(emptyList())

    private fun persistExams() {
        val array = JSONArray()
        _exams.value.forEach { e ->
            array.put(JSONObject().apply {
                put("id", e.id); put("userId", e.userId); put("title", e.title)
                put("subject", e.subject); put("date", e.date); put("totalQuestions", e.totalQuestions)
                put("optionCount", e.optionCount); put("negativePerWrong", e.negativePerWrong)
                put("answerKey", e.answerKey); put("createdAt", e.createdAt?.time ?: 0L)
            })
        }
        prefs.edit().putString("exams", array.toString()).apply()
    }

    private fun persistStudents() {
        val array = JSONArray()
        _students.value.forEach { s ->
            array.put(JSONObject().apply {
                put("id", s.id); put("userId", s.userId); put("name", s.name)
                put("studentNumber", s.studentNumber); put("className", s.className)
                put("createdAt", s.createdAt?.time ?: 0L)
            })
        }
        prefs.edit().putString("students", array.toString()).apply()
    }
}
