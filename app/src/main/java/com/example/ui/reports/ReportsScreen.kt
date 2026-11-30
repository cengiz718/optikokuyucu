package com.example.ui.reports

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ExamResult
import com.example.data.local.ExamResultEntity
import com.example.utils.CsvExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(results: List<ExamResult>) {
    val context = LocalContext.current
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Sonuçlar ve Analiz") },
            actions = {
                if (results.isNotEmpty()) {
                    IconButton(onClick = {
                        CsvExporter.exportAndShareResults(context, results.map {
                            ExamResultEntity(
                                examTitle = it.examTitle,
                                examDate = it.gradedAt?.toString() ?: "",
                                score = it.score,
                                studentIdentifier = "${it.studentName} (${it.studentNumber})"
                            )
                        })
                    }) { Icon(Icons.Default.Share, "CSV dışa aktar") }
                }
            }
        )
    }) { padding ->
        if (results.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Assessment, null, Modifier.size(64.dp))
                    Text("Henüz sonuç yok.")
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Genel özet", fontWeight = FontWeight.Bold)
                            val avg = results.map { it.score }.average()
                            val avgNet = results.map { it.net }.average()
                            Text("Kayıt: ${results.size} • Ortalama puan: %.2f • Ortalama net: %.2f".format(avg, avgNet))
                        }
                    }
                }
                items(results) { result ->
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(result.examTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${result.studentName} • ${result.studentNumber}")
                                }
                                Text("%.1f".format(result.score), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            }
                            Text("Doğru: ${result.correctCount} • Yanlış: ${result.incorrectCount} • Boş: ${result.emptyCount} • Net: %.2f".format(result.net))
                            if (result.confidence > 0) {
                                Text("OMR güveni: %d%%".format((result.confidence * 100).toInt()), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("Cevaplar: ${result.studentAnswers}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}