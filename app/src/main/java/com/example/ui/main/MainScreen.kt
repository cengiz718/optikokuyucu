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
    val aiAssistantViewModel: AiAssistantViewModel = viewModel()

    val exams by repository.observeExams(userId).collectAsState(initial = emptyList())
    val students by repository.observeStudents(userId).collectAsState(initial = emptyList())
    val results by repository.observeResults(userId).collectAsState(initial = emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Test Plus - Öğretmen Portalı") },
                actions = {
                    IconButton(onClick = onSignOut) {
                        Icon(imageVector = Icons.Default.Logout, contentDescription = "Çıkış Yap")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTabItem == 0,
                    onClick = { selectedTabItem = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Ana Sayfa") },
                    label = { Text("Ana Sayfa") }
                )
                NavigationBarItem(
                    selected = selectedTabItem == 1,
                    onClick = { selectedTabItem = 1 },
                    icon = { Icon(Icons.Default.Description, contentDescription = "Sınavlar") },
                    label = { Text("Sınavlar") }
                )
                NavigationBarItem(
                    selected = selectedTabItem == 2,
                    onClick = { selectedTabItem = 2 },
                    icon = { Icon(Icons.Default.People, contentDescription = "Öğrenciler") },
                    label = { Text("Öğrenciler") }
                )
                NavigationBarItem(
                    selected = selectedTabItem == 3,
                    onClick = { selectedTabItem = 3 },
                    icon = { Icon(Icons.Default.CameraAlt, contentDescription = "Tarayıcı") },
                    label = { Text("Tarayıcı") }
                )
                NavigationBarItem(
                    selected = selectedTabItem == 4,
                    onClick = { selectedTabItem = 4 },
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = "Yapay Zeka") },
                    label = { Text("Yapay Zeka") }
                )
                NavigationBarItem(
                    selected = selectedTabItem == 5,
                    onClick = { selectedTabItem = 5 },
                    icon = { Icon(Icons.Default.Assessment, contentDescription = "Raporlar") },
                    label = { Text("Raporlar") }
                )
            }
        }
    ) { padding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTabItem) {
                0 -> DashboardScreen(
                    exams = exams,
                    students = students,
                    results = results,
                    onNavigateToExams = { selectedTabItem = 1 },
                    onNavigateToStudents = { selectedTabItem = 2 },
                    onNavigateToScanner = { selectedTabItem = 3 },
                    onNavigateToForms = { selectedTabItem = 4 },
                    onNavigateToReports = { selectedTabItem = 5 }
                )
                1 -> ExamsScreen(userId = userId, exams = exams, repository = repository)
                2 -> StudentsScreen(userId = userId, students = students, repository = repository)
                3 -> ExamScannerScreen(
                    userId = userId,
                    exams = exams,
                    students = students,
                    repository = repository,
                    viewModel = scannerViewModel
                )
                4 -> AiAssistantScreen(viewModel = aiAssistantViewModel)
                5 -> ReportsScreen(results = results)
            }
        }
    }
}
