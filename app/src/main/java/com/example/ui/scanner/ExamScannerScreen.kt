package com.example.ui.scanner

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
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

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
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
            onImageCaptured = { bitmap ->
                capturedBitmap = bitmap
                showCameraView = false
            },
            onClose = {
                showCameraView = false
            }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Optik Sınav Tarayıcı & Yapay Zeka Notlandırma") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Exam Dropdown
            ExposedDropdownMenuBox(
                expanded = examExpanded,
                onExpandedChange = { examExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedExam?.title ?: "Sınav Seçin",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Sınav") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = examExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = examExpanded,
                    onDismissRequest = { examExpanded = false }
                ) {
                    exams.forEach { exam ->
                        DropdownMenuItem(
                            text = { Text(exam.title) },
                            onClick = {
                                selectedExam = exam
                                examExpanded = false
                            }
                        )
                    }
                }
            }

            // Student Dropdown
            ExposedDropdownMenuBox(
                expanded = studentExpanded,
                onExpandedChange = { studentExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedStudent?.let { "${it.name} (${it.studentNumber})" } ?: "Öğrenci Seçin",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Öğrenci") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = studentExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = studentExpanded,
                    onDismissRequest = { studentExpanded = false }
                ) {
                    students.forEach { student ->
                        DropdownMenuItem(
                            text = { Text("${student.name} (${student.studentNumber})") },
                            onClick = {
                                selectedStudent = student
                                studentExpanded = false
                            }
                        )
                    }
                }
            }

            // Manual Answers Input
            OutlinedTextField(
                value = manualAnswers,
                onValueChange = { manualAnswers = it },
                label = { Text("Manuel Cevaplar (İsteğe bağlı örn. A,B,C,D...)") },
                modifier = Modifier.fillMaxWidth()
            )

            // CameraX & Gallery Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { showCameraView = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Kamerayı Aç")
                }
                OutlinedButton(
                    onClick = {
                        imagePickerLauncher.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(imageVector = Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Galeri")
                }
            }

            if (capturedBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = capturedBitmap!!.asImageBitmap(),
                        contentDescription = "Çekilen Optik Form",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            when (val state = uiState) {
                is ScanUiState.Scanning -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Gemini AI optik formu tarıyor ve değerlendiriyor...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                is ScanUiState.Success -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "Değerlendirme Başarıyla Tamamlandı!",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text("Öğrenci: ${state.result.studentName}")
                            Text("Puan: %.1f / 100".format(state.result.score), fontWeight = FontWeight.Bold)
                            Text("Doğru: ${state.result.correctCount} | Yanlış: ${state.result.incorrectCount} | Boş: ${state.result.emptyCount}")
                        }
                    }
                }
                is ScanUiState.Error -> {
                    Text(
                        text = "Hata: ${state.message}",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                else -> {}
            }

            Button(
                onClick = {
                    if (selectedExam != null && selectedStudent != null) {
                        viewModel.gradeExamPaper(
                            userId = userId,
                            exam = selectedExam!!,
                            student = selectedStudent!!,
                            bitmap = capturedBitmap,
                            manualAnswers = manualAnswers.ifBlank { null },
                            repository = repository,
                            onSaved = {}
                        )
                    }
                },
                enabled = selectedExam != null && selectedStudent != null && uiState !is ScanUiState.Scanning,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text(
                    text = "Sınav Kağıdını Değerlendir",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
