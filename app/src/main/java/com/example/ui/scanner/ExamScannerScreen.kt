package com.example.ui.scanner

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Exam
import com.example.data.Student
import com.example.data.TestRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamScannerScreen(
    userId: String,
    exams: List<Exam>,
    students: List<Student>,
    repository: TestRepository,
    viewModel: AiScannerViewModel
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var selectedExam by remember { mutableStateOf<Exam?>(null) }
    var selectedStudent by remember { mutableStateOf<Student?>(null) }
    var manualAnswers by remember { mutableStateOf("") }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showCameraView by remember { mutableStateOf(false) }
    var examExpanded by remember { mutableStateOf(false) }
    var studentExpanded by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            capturedBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
        }
    }

    if (showCameraView) {
        CameraCaptureView(
            onImageCaptured = { bitmap -> capturedBitmap = bitmap; showCameraView = false },
            onClose = { showCameraView = false }
        )
        return
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Optik Form Tarama") }) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Offline OMR okuyucu", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Kamera görüntüsü cihaz üzerinde hizalanır ve işaretler cevap anahtarıyla karşılaştırılır. İnternet gerekmez.")
                }
            }

            ExposedDropdownMenuBox(examExpanded, { examExpanded = it }) {
                OutlinedTextField(
                    value = selectedExam?.let { "${it.title} • ${it.totalQuestions} soru • ${it.optionCount} şık" } ?: "",
                    onValueChange = {}, readOnly = true, label = { Text("Sınav") },
                    placeholder = { Text("Sınav seçin") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(examExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor()
                )
                ExposedDropdownMenu(examExpanded, { examExpanded = false }) {
                    exams.forEach { exam ->
                        DropdownMenuItem(
                            text = { Text("${exam.title} (${exam.totalQuestions} soru)") },
                            onClick = { selectedExam = exam; examExpanded = false }
                        )
                    }
                }
            }

            ExposedDropdownMenuBox(studentExpanded, { studentExpanded = it }) {
                OutlinedTextField(
                    value = selectedStudent?.let { "${it.name} (${it.studentNumber})" } ?: "",
                    onValueChange = {}, readOnly = true, label = { Text("Öğrenci") },
                    placeholder = { Text("Öğrenci seçin") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(studentExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor()
                )
                ExposedDropdownMenu(studentExpanded, { studentExpanded = false }) {
                    students.forEach { student ->
                        DropdownMenuItem(
                            text = { Text("${student.name} • ${student.studentNumber}") },
                            onClick = { selectedStudent = student; studentExpanded = false }
                        )
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { showCameraView = true }, Modifier.weight(1f)) {
                    Icon(Icons.Default.CameraAlt, null); Spacer(Modifier.width(6.dp)); Text("Kamera")
                }
                OutlinedButton(onClick = { imagePickerLauncher.launch(ActivityResultContracts.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.weight(1f)) {
                    Icon(Icons.Default.PhotoLibrary, null); Spacer(Modifier.width(6.dp)); Text("Galeri")
                }
            }

            if (capturedBitmap != null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Image(bitmap = capturedBitmap!!.asImageBitmap(), contentDescription = "Optik form önizleme", modifier = Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(10.dp)))
                        TextButton(onClick = { capturedBitmap = null }) {
                            Icon(Icons.Default.DeleteSweep, null); Spacer(Modifier.width(4.dp)); Text("Görüntüyü temizle")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = manualAnswers,
                onValueChange = { manualAnswers = it },
                label = { Text("Manuel cevaplar (yedek yöntem)") },
                placeholder = { Text("A,B,C,D,E,...") },
                supportingText = { Text("Kamera kullanılamazsa cevapları virgülle girerek değerlendirebilirsiniz.") },
                modifier = Modifier.fillMaxWidth()
            )

            when (val state = uiState) {
                ScanUiState.Scanning -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Form analiz ediliyor…")
                }
                is ScanUiState.Success -> {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Okuma tamamlandı", fontWeight = FontWeight.Bold)
                            }
                            Text("Puan: %.2f • Net: %.2f".format(state.result.score, state.result.net), fontWeight = FontWeight.Bold)
                            Text("Doğru: ${state.result.correctCount} • Yanlış: ${state.result.incorrectCount} • Boş: ${state.result.emptyCount}")
                            Text("Güven: %d".format((state.result.confidence * 100).toInt()))
                            state.warnings.forEach { Text("• ${it}", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
                is ScanUiState.Error -> Text("Hata: ${state.message}", color = MaterialTheme.colorScheme.error)
                ScanUiState.Idle -> Unit
            }

            Button(
                onClick = {
                    val exam = selectedExam
                    val student = selectedStudent
                    if (exam != null && student != null) {
                        viewModel.gradeExamPaper(userId, exam, student, capturedBitmap, manualAnswers.ifBlank { null }, repository) {}
                    }
                },
                enabled = selectedExam != null && selectedStudent != null && (capturedBitmap != null || manualAnswers.isNotBlank()) && uiState !is ScanUiState.Scanning,
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) { Text("FORMU OKU VE SONUCU KAYDET", fontWeight = FontWeight.Bold) }
        }
    }
}