package com.example.ui.main

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.TestRepository
import com.example.ui.ai.AiAssistantScreen
import com.example.ui.ai.AiAssistantViewModel
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.exams.ExamsScreen
import com.example.ui.reports.ReportsScreen
import com.example.ui.scanner.AiScannerViewModel
import com.example.ui.scanner.ExamScannerScreen
import com.example.ui.students.StudentsScreen
import com.example.ui.templates.OpticalFormsScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    userId: String,
    userEmail: String?,
    displayName: String?,
    onSignOut: () -> Unit,
    repository: TestRepository,
    scannerViewModel: AiScannerViewModel
) {
    var selectedTabItem by remember { mutableStateOf(0) }
    var showAi by remember { mutableStateOf(false) }
    val aiAssistantViewModel: AiAssistantViewModel = viewModel()

    val exams by repository.observeExams(userId).collectAsState(initial = emptyList())
    val students by repository.observeStudents(userId).collectAsState(initial = emptyList())
    val results by repository.observeResults(userId).collectAsState(initial = emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (showAi) "AI Öğretmen Asistanı" else "Optik Okuyucu Pro") },
                actions = {
                    IconButton(onClick = { showAi = !showAi }) {
                        Icon(Icons.Default.AutoAwesome, "Yapay zeka asistanı")
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.Default.Logout, "Çıkış yap")
                    }
                }
            )
        },
        bottomBar = {
            if (!showAi) {
                NavigationBar {
                    NavigationBarItem(selectedTabItem == 0, { selectedTabItem = 0 }, { Icon(Icons.Default.Home, null) }, label = { Text("Ana") })
                    NavigationBarItem(selectedTabItem == 1, { selectedTabItem = 1 }, { Icon(Icons.Default.Description, null) }, label = { Text("Sınav") })
                    NavigationBarItem(selectedTabItem == 2, { selectedTabItem = 2 }, { Icon(Icons.Default.People, null) }, label = { Text("Öğrenci") })
                    NavigationBarItem(selectedTabItem == 3, { selectedTabItem = 3 }, { Icon(Icons.Default.CameraAlt, null) }, label = { Text("Tara") })
                    NavigationBarItem(selectedTabItem == 4, { selectedTabItem = 4 }, { Icon(Icons.Default.Print, null) }, label = { Text("Form") })
                    NavigationBarItem(selectedTabItem == 5, { selectedTabItem = 5 }, { Icon(Icons.Default.Assessment, null) }, label = { Text("Rapor") })
                }
            }
        }
    ) { padding ->
        Surface(Modifier.fillMaxSize().padding(padding)) {
            if (showAi) {
                AiAssistantScreen(viewModel = aiAssistantViewModel)
            } else {
                when (selectedTabItem) {
                    0 -> DashboardScreen(
                        exams = exams, students = students, results = results,
                        onNavigateToExams = { selectedTabItem = 1 },
                        onNavigateToStudents = { selectedTabItem = 2 },
                        onNavigateToScanner = { selectedTabItem = 3 },
                        onNavigateToForms = { selectedTabItem = 4 },
                        onNavigateToReports = { selectedTabItem = 5 }
                    )
                    1 -> ExamsScreen(userId, exams, repository)
                    2 -> StudentsScreen(userId, students, repository)
                    3 -> ExamScannerScreen(userId, exams, students, repository, scannerViewModel)
                    4 -> OpticalFormsScreen()
                    5 -> ReportsScreen(results)
                }
            }
        }
    }
}