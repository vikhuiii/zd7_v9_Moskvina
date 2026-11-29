@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.zd7_moskvina.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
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
import kotlinx.coroutines.launch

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
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var showRules by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }  // ← Добавили диалог подтверждения

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val backEntry by nav.currentBackStackEntryAsState()
    val route = backEntry?.destination?.route
    val isDetail = route?.startsWith("university") == true

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isDetail,
        drawerContent = {
            ModalDrawerSheet {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(session.login, style = MaterialTheme.typography.titleLarge)
                    Text("Режим: ${session.role.title}", style = MaterialTheme.typography.bodyMedium)
                }
                HorizontalDivider()
                tabs.forEach { t ->
                    NavigationDrawerItem(
                        label = { Text(t.label) },
                        icon = { Icon(t.icon, null) },
                        selected = route == t.route,
                        onClick = { scope.launch { drawerState.close() }; nav.goTab(t.route) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
                NavigationDrawerItem(
                    label = { Text("Правила базы") },
                    selected = false,
                    onClick = { scope.launch { drawerState.close() }; showRules = true },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                HorizontalDivider()
                NavigationDrawerItem(
                    label = { Text("Выйти") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        showLogoutDialog = true  // ← Показываем диалог подтверждения
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(titleFor(route)) },
                    navigationIcon = {
                        if (isDetail) {
                            IconButton(onClick = { nav.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                            }
                        } else {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, "Меню")
                            }
                        }
                    },
                    actions = {
                        if (route == "home") {
                            IconButton(onClick = { vm.syncApi(null, silent = false) }) {
                                Icon(Icons.Default.Refresh, "Обновить из API")
                            }
                        }
                        // ← Добавили кнопку выхода в верхнюю панель
                        IconButton(onClick = { showLogoutDialog = true }) {
                            Icon(Icons.Default.ExitToApp, "Выйти")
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

    // Диалог подтверждения выхода
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Выход из системы") },
            text = { Text("Вы уверены, что хотите выйти?") },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    vm.logout()  // ← Вызываем функцию выхода
                }) {
                    Text("Выйти")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (showRules) {
        AlertDialog(
            onDismissRequest = { showRules = false },
            title = { Text("Правила базы") },
            text = {
                Text(
                    "• Бюджет: не более ${Repository.MAX_BUDGET} мест в вузе, занимают студенты с наивысшим баллом аттестата.\n" +
                            "• Студент может учиться на нескольких специальностях, но бюджет — только на одной.\n" +
                            "• Группа — ${Repository.GROUP_SIZE} человек, число групп = студенты / ${Repository.GROUP_SIZE} с округлением вверх.\n" +
                            "• Преподаватель: норма ${Repository.MAX_HOURS} ч/год, сверх нормы — доплата ${Repository.OVERTIME_RATE_BYN.toInt()} BYN за час.\n" +
                            "• Права: Министерство — всё; Преподаватель — студенты; Студент — только просмотр."
                )
            },
            confirmButton = { TextButton(onClick = { showRules = false }) { Text("OK") } }
        )
    }
}