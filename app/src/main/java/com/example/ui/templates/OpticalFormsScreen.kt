package com.example.ui.templates

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.forms.FormPdfGenerator

data class FormTemplate(val title: String, val questions: Int, val options: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpticalFormsScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val templates = listOf(
        FormTemplate("20 soru • 5 şıklı", 20, 5),
        FormTemplate("40 soru • 5 şıklı", 40, 5),
        FormTemplate("50 soru • 5 şıklı", 50, 5),
        FormTemplate("60 soru • 5 şıklı", 60, 5),
        FormTemplate("20 soru • 4 şıklı", 20, 4),
        FormTemplate("50 soru • 4 şıklı", 50, 4),
        FormTemplate("10 soru • 2 şıklı", 10, 2)
    )
    var pending by remember { mutableStateOf<FormTemplate?>(null) }
    val createPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
        val template = pending ?: return@rememberLauncherForActivityResult
        if (uri != null) FormPdfGenerator.write(context, uri, "OPTİK OKUYUCU PRO", template.questions, template.options)
        pending = null
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Yazdırılabilir Optik Formlar") }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Kamera ile uyumlu form", style = MaterialTheme.typography.titleMedium)
                        Text("Bu şablonların köşe işaretleri ve cevap baloncukları uygulamadaki OMR motoruyla aynı koordinat sistemini kullanır.")
                    }
                }
            }
            items(templates) { template ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.PictureAsPdf, null)
                        Column(Modifier.weight(1f)) {
                            Text("${template.title}", style = MaterialTheme.typography.titleMedium)
                            Text("PDF oluştur, kaydet veya yazdır.")
                        }
                        Button(onClick = {
                            pending = template
                            createPdf.launch("optik-form-${template.questions}-${template.options}.pdf")
                        }) {
                            Icon(Icons.Default.Print, null)
                            Spacer(Modifier.width(5.dp))
                            Text("PDF")
                        }
                    }
                }
            }
        }
    }
}