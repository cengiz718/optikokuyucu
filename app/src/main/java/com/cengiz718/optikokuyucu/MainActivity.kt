package com.cengiz718.optikokuyucu

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OptikApp() }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun OptikApp() {
        val context = LocalContext.current
        val storage = remember { Storage(context) }
        var screen by remember { mutableStateOf("home") }
        var answerKey by remember { mutableStateOf(storage.answerKey) }
        var questionCount by remember { mutableStateOf(storage.questionCount) }
        var student by remember { mutableStateOf("") }
        var exam by remember { mutableStateOf("") }
        var result by remember { mutableStateOf<OmrResult?>(null) }
        var history by remember { mutableStateOf(storage.history()) }

        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                screen = "scan"
            } else {
                Toast.makeText(context, "Kamera izni verilmedi. Telefon Ayarları > Uygulamalar > Optik Okuyucu > İzinler bölümünden kamerayı açın.", Toast.LENGTH_LONG).show()
            }
        }

        Scaffold(topBar = {
            TopAppBar(title = { Text("Optik Okuyucu") }, actions = {
                IconButton(onClick = { history = storage.history(); screen = "history" }) { Icon(Icons.Default.History, "Geçmiş") }
                IconButton(onClick = { screen = "settings" }) { Icon(Icons.Default.Settings, "Ayarlar") }
            })
        }) { pad ->
            when (screen) {
                "scan" -> ScanScreen(Modifier.padding(pad), questionCount,
                    onBack = { screen = "home" },
                    onResult = { r ->
                        result = r
                        val now = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr")).format(Date())
                        storage.save(ScanRecord(System.currentTimeMillis(), student.ifBlank { "İsimsiz" },
                            exam.ifBlank { "Sınav" }, questionCount, r.correct, r.wrong, r.blank, r.net, r.score, now))
                        history = storage.history()
                        screen = "result"
                    })
                "result" -> ResultScreen(result) { screen = "home" }
                "history" -> HistoryScreen(history, { screen = "home" },
                    { launchCreate("text/csv", "optik_sonuclari.csv") { uri -> context.contentResolver.openOutputStream(uri)?.let { ReportExporter.csv(history, it) } } },
                    { launchCreate("application/pdf", "optik_sonuclari.pdf") { uri -> ReportExporter.pdf(context, history, uri) } })
                "settings" -> SettingsScreen(questionCount,
                    { questionCount = it; storage.questionCount = it },
                    answerKey,
                    { value ->
                        val normalized = value.uppercase(Locale("tr")).filter { ch -> ch in "ABCDE" }
                        answerKey = normalized
                        storage.answerKey = normalized
                    },
                    { screen = "home" })
                else -> HomeScreen(Modifier.padding(pad), student, { student = it }, exam, { exam = it },
                    questionCount, answerKey,
                    onScan = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
                            permission.launch(Manifest.permission.CAMERA)
                        else screen = "scan"
                    },
                    onSettings = { screen = "settings" })
            }
        }
    }

    private var pendingWriter: ((android.net.Uri) -> Unit)? = null

    private fun launchCreate(type: String, name: String, writer: (android.net.Uri) -> Unit) {
        pendingWriter = writer
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            this.type = type
            putExtra(Intent.EXTRA_TITLE, name)
        }, name.hashCode())
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == RESULT_OK) data?.data?.let { pendingWriter?.invoke(it) }
        pendingWriter = null
    }
}

@Composable
private fun HomeScreen(
    modifier: Modifier, student: String, setStudent: (String) -> Unit, exam: String, setExam: (String) -> Unit,
    questionCount: Int, key: String, onScan: () -> Unit, onSettings: () -> Unit
) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Sınav okutmaya hazır", style = MaterialTheme.typography.headlineSmall)
        Text("Standart iki sütunlu A-E optik formu için.")
        OutlinedTextField(student, setStudent, Modifier.fillMaxWidth(), label = { Text("Öğrenci adı") })
        OutlinedTextField(exam, setExam, Modifier.fillMaxWidth(), label = { Text("Sınav adı") })
        Text("Soru: " + questionCount + "  |  Anahtar: " + key.length + "/" + questionCount)
        Button(onClick = onScan, modifier = Modifier.fillMaxWidth(), enabled = key.length >= questionCount) {
            Icon(Icons.Default.CameraAlt, null); Spacer(Modifier.width(8.dp)); Text("FORMU TARA")
        }
        if (key.length < questionCount) Text("Önce cevap anahtarını girin.")
        OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth()) { Text("Cevap anahtarı / ayarlar") }
    }
}

@Composable
private fun ScanScreen(modifier: Modifier, questionCount: Int, onBack: () -> Unit, onResult: (OmrResult) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context).apply {
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        scaleType = PreviewView.ScaleType.FILL_CENTER
    } }
    var capture by remember { mutableStateOf<ImageCapture?>(null) }
    var busy by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(previewView, lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            try {
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setTargetRotation(previewView.display?.rotation ?: android.view.Surface.ROTATION_0)
                    .build()
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
                capture = imageCapture
                cameraError = null
            } catch (e: Exception) {
                cameraError = "Kamera başlatılamadı: " + (e.cause?.message ?: e.message ?: "Bilinmeyen hata")
            }
        }
        future.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            try { future.get().unbindAll() } catch (_: Exception) {}
            capture = null
        }
    }

    Box(modifier.fillMaxSize()) {
        AndroidView({ previewView }, Modifier.fillMaxSize())
        Box(Modifier.fillMaxWidth().height(64.dp).background(Color.Black.copy(alpha = .55f)).align(Alignment.TopCenter).padding(12.dp)) {
            Text("Formu çerçeveye tam yerleştirin • " + questionCount + " soru", color = Color.White)
        }
        cameraError?.let { message ->
            Text(message, color = Color.White, modifier = Modifier.align(Alignment.Center)
                .background(Color.Red.copy(alpha = .85f)).padding(16.dp))
        }
        Button(enabled = !busy && capture != null, onClick = {
            val imageCapture = capture ?: return@Button
            busy = true
            val file = File(context.cacheDir, "scan_" + System.currentTimeMillis() + ".jpg")
            imageCapture.takePicture(
                ImageCapture.OutputFileOptions.Builder(file).build(),
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onError(exc: ImageCaptureException) {
                        busy = false
                        Toast.makeText(context, "Çekim hatası: " + (exc.message ?: ""), Toast.LENGTH_LONG).show()
                    }
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        Thread {
                            try {
                                val r = OmrEngine.read(file, questionCount, Storage(context).answerKey)
                                android.os.Handler(android.os.Looper.getMainLooper()).post { busy = false; onResult(r) }
                            } catch (e: Exception) {
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    busy = false
                                    Toast.makeText(context, e.message ?: "Okuma hatası", Toast.LENGTH_LONG).show()
                                }
                            }
                        }.start()
                    }
                })
        }, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)) {
            Icon(Icons.Default.CameraAlt, null); Spacer(Modifier.width(8.dp)); Text(if (busy) "OKUNUYOR..." else "OKUT")
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(12.dp)) { Text("Geri") }
        if (capture == null && cameraError == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun ResultScreen(r: OmrResult?, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Okuma sonucu", style = MaterialTheme.typography.headlineSmall)
        if (r == null) Text("Sonuç yok.")
        else {
            Text("Doğru: " + r.correct); Text("Yanlış: " + r.wrong); Text("Boş: " + r.blank)
            Text("Net: " + "%.2f".format(r.net)); Text("Puan: " + "%.2f".format(r.score))
            Text("Okuma güveni: " + "%.0f".format(r.confidence * 100) + "%")
            HorizontalDivider()
            Text(r.answers.mapIndexed { i, a -> (i + 1).toString() + ":" + (a ?: "-") }.joinToString("   "))
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Ana sayfa") }
    }
}

@Composable
private fun HistoryScreen(records: List<ScanRecord>, onBack: () -> Unit, onCsv: () -> Unit, onPdf: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Geçmiş sonuçlar", style = MaterialTheme.typography.headlineSmall)
            Row { IconButton(onClick = onCsv) { Icon(Icons.Default.FileDownload, "CSV") }; TextButton(onClick = onPdf) { Text("PDF") } }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(records) { r ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(r.studentName, style = MaterialTheme.typography.titleMedium)
                        Text(r.examName + " • D " + r.correct + " / Y " + r.wrong + " / B " + r.blank +
                            " • Net " + "%.2f".format(r.net) + " • Puan " + "%.2f".format(r.score))
                        Text(r.date, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) { Text("Geri") }
    }
}

@Composable
private fun SettingsScreen(
    count: Int, setCount: (Int) -> Unit, key: String, setKey: (String) -> Unit, onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Optik form ayarları", style = MaterialTheme.typography.headlineSmall)
        Text("Soru sayısı")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(20, 40, 50, 60).forEach { n ->
                Button(onClick = { setCount(n) }) { Text(if (n == count) "✓ " + n else n.toString()) }
            }
        }
        OutlinedTextField(key, setKey, Modifier.fillMaxWidth().height(150.dp), label = { Text("Cevap anahtarı (A-E)") },
            supportingText = { Text("Örnek: ABCDEABCDE... • " + count + " karakter") })
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Kaydet ve geri dön") }
    }
}
