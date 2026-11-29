package com.example.zd7_moskvina.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.zd7_moskvina.data.Role
import com.example.zd7_moskvina.data.Validators

@Composable
fun AuthScreen(vm: AppViewModel) {
    val error by vm.authError.collectAsState()
    val ready by vm.ready.collectAsState()

    var tab by remember { mutableIntStateOf(0) }
    var login by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(Role.STUDENT) }
    var submitted by remember { mutableStateOf(false) }

    val isRegister = tab == 1
    val loginErr = if (submitted) Validators.login(login) else null
    val emailErr = if (submitted && isRegister) Validators.email(email) else null
    val passErr = if (submitted) {
        if (isRegister) Validators.password(password) else if (password.isEmpty()) "Введите пароль" else null
    } else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Spacer(Modifier.height(32.dp))
        Text("Университеты Беларуси", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Text("База данных вузов, студентов и преподавателей", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))

        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0; submitted = false; vm.clearAuthError() }, text = { Text("Вход") })
            Tab(selected = tab == 1, onClick = { tab = 1; submitted = false; vm.clearAuthError() }, text = { Text("Регистрация") })
        }

        OutlinedTextField(
            value = login,
            onValueChange = { login = it },
            label = { Text("Логин") },
            singleLine = true,
            isError = loginErr != null,
            supportingText = { loginErr?.let { Text(it) } },
            modifier = Modifier.fillMaxWidth()
        )
        if (isRegister) {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Почта") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                isError = emailErr != null,
                supportingText = { emailErr?.let { Text(it) } },
                modifier = Modifier.fillMaxWidth()
            )
        }
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Пароль") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            isError = passErr != null,
            supportingText = { passErr?.let { Text(it) } },
            modifier = Modifier.fillMaxWidth()
        )

        Text("Режим работы", style = MaterialTheme.typography.labelLarge, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Role.entries.forEach { r ->
                FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.title) })
            }
        }

        ErrorText(error)

        Button(
            enabled = ready,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                submitted = true
                val ok = Validators.login(login) == null &&
                    (!isRegister || Validators.email(email) == null) &&
                    (if (isRegister) Validators.password(password) == null else password.isNotEmpty())
                if (ok) {
                    if (isRegister) vm.register(login, email, password, role) else vm.login(login, password, role)
                }
            }
        ) { Text(if (isRegister) "Зарегистрироваться" else "Войти") }

        Spacer(Modifier.height(8.dp))
        Text(
            "Демо-доступ:\nadmin / Admin123 (Министерство)\nteacher1 / Teacher123 (Преподаватель)\nstudent1 / Student123 (Студент)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
