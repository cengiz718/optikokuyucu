package com.example.ui.exams

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Exam
import com.example.data.TestRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamsScreen(userId: String, exams: List<Exam>, repository: TestRepository) {
    var showAddDialog by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var totalQuestions by remember { mutableStateOf("20") }
    var optionCount by remember { mutableStateOf("5") }
    var negative by remember { mutableStateOf("0.25") }
    var answerKey by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Sınav & Cevap Anahtarı") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                title = ""; subject = ""; totalQuestions = "20"; optionCount = "5"; negative = "0.25"; answerKey = ""
                showAddDialog = true
            }) { Icon(Icons.Default.Add, "Sınav ekle") }
        }
    ) { padding ->
        if (exams.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Description, null, Modifier.size(64.dp))
                    Text("Henüz sınav oluşturulmadı.")
                    Button(onClick = { showAddDialog = true }) { Text("İlk sınavı oluştur") }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(exams) { exam ->
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${exam.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${exam.subject} • ${exam.totalQuestions} soru • ${exam.optionCount} şık")
                                }
                                IconButton(onClick = { scope.launch { repository.deleteExam(userId, exam.id) } }) {
                                    Icon(Icons.Default.Delete, "Sil", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            Text("Anahtar: ${exam.answerKey}")
                            Text("Yanlış katsayısı: ${exam.negativePerWrong} • Net = doğru − yanlış × katsayı")
                        }
                    }
                }
            }
        }

        if (showAddDialog) {
            val qCount = totalQuestions.toIntOrNull()?.coerceIn(1, 100) ?: 20
            val options = optionCount.toIntOrNull()?.coerceIn(2, 5) ?: 5
            val keyLength = answerKey.uppercase().filter { it in "ABCDE" }.length
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Yeni Sınav") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        OutlinedTextField(title, { title = it }, label = { Text("Sınav adı") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(subject, { subject = it }, label = { Text("Ders") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(totalQuestions, { totalQuestions = it.filter(Char::isDigit) }, label = { Text("Soru") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(optionCount, { optionCount = it.filter(Char::isDigit) }, label = { Text("Şık 2-5") }, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(negative, { negative = it }, label = { Text("Yanlış katsayısı") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            answerKey,
                            { answerKey = it.uppercase().filter { c -> c in "ABCDE," } },
                            label = { Text("Cevap anahtarı") },
                            supportingText = { Text("Geçerli uzunluk: ${qCount} • mevcut: ${keyLength}") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = title.isNotBlank() && keyLength == qCount && answerKey.filter { it in "ABCDE" }.all { it.code - 'A'.code < options },
                        onClick = {
                            scope.launch {
                                repository.addExam(
                                    userId,
                                    Exam(
                                        title = title.trim(),
                                        subject = subject.trim(),
                                        totalQuestions = qCount,
                                        optionCount = options,
                                        negativePerWrong = negative.toDoubleOrNull()?.coerceIn(0.0, 1.0) ?: 0.25,
                                        answerKey = answerKey.filter { it in "ABCDE" }.take(qCount)
                                    )
                                )
                                showAddDialog = false
                            }
                        }
                    ) { Text("Kaydet") }
                },
                dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("İptal") } }
            )
        }
    }
}