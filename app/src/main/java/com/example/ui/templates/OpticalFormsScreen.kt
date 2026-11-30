package com.example.ui.templates

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpticalFormsScreen() {
    var selectedTemplate by remember { mutableStateOf("20 Soru (4 Şıklı)") }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Yazdırılabilir Optik Formlar") })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Optik Form Şablonu Seçin",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Öğrencileriniz için sınav uygulamalarında kullanabileceğiniz standart optik cevap kağıdı şablonları.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                FormTemplateCard(
                    title = "20 Soru (4 Şıklı - A, B, C, D)",
                    description = "Hızlı kamera taraması için optimize edilmiş standart test formu.",
                    onPrint = { selectedTemplate = "20 Soru (4 Şıklı)" }
                )
            }

            item {
                FormTemplateCard(
                    title = "50 Soru (5 Şıklı - A, B, C, D, E)",
                    description = "Lise ve üniversite sınavları için tam boy optik form şablonu.",
                    onPrint = { selectedTemplate = "50 Soru (5 Şıklı)" }
                )
            }

            item {
                FormTemplateCard(
                    title = "10 Soru (Doğru / Yanlış)",
                    description = "Kısa sınavlar ve quizler için pratik değerlendirme formu.",
                    onPrint = { selectedTemplate = "10 Soru (D/Y)" }
                )
            }
        }
    }
}

@Composable
fun FormTemplateCard(
    title: String,
    description: String,
    onPrint: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onPrint,
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(imageVector = Icons.Default.Print, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Formu Görüntüle / Yazdır")
            }
        }
    }
}
