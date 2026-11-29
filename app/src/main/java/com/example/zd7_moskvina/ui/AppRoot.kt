@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.zd7_moskvina.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.zd7_moskvina.data.Repository
import com.example.zd7_moskvina.data.Session

private data class TabItem(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabItem("home", "Вузы", Icons.Default.Home),
    TabItem("students", "Студенты", Icons.Default.Face),
    TabItem("teachers", "Преподаватели", Icons.Default.Person)
)

private fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

private fun titleFor(route: String?): String = when {
    route == "students" -> "Студенты"
    route == "teachers" -> "Преподаватели"
    route?.startsWith("university") == true -> "Университет"
    else -> "Университеты Беларуси"
}

@Composable
fun AppRoot(vm: AppViewModel) {
    val session by vm.session.collectAsState()
    val s = session
    if (s == null) AuthScreen(vm) else MainShell(vm, s)
}

@Composable
private fun MainShell(vm: AppViewModel, session: Session) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val backEntry by nav.currentBackStackEntryAsState()
    val route = backEntry?.destination?.route
    val isDetail = route?.startsWith("university") == true

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(titleFor(route)) },
                navigationIcon = {
                    if (isDetail) {
                        IconButton(onClick = { nav.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                        }
                    }
                },
                actions = {
                    if (route == "home") {
                        IconButton(onClick = { vm.syncApi(null, silent = false) }) {
                            Icon(Icons.Default.Refresh, "Обновить из API")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!isDetail) {
                NavigationBar {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = route == t.route,
                            onClick = { nav.goTab(t.route) },
                            icon = { Icon(t.icon, null) },
                            label = { Text(t.label) }
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") { HomeScreen(vm, session.role) { id -> nav.navigate("university/$id") } }
            composable("students") { StudentsScreen(vm, session.role) }
            composable("teachers") { TeachersScreen(vm, session.role) }
            composable(
                route = "university/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { entry ->
                UniversityDetailScreen(vm, entry.arguments?.getLong("id") ?: 0L) { nav.popBackStack() }
            }
        }
    }
}