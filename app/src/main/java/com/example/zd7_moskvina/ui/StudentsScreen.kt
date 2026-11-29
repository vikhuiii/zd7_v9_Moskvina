package com.example.zd7_moskvina.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.example.zd7_moskvina.data.EnrollmentRow
import com.example.zd7_moskvina.data.Op
import com.example.zd7_moskvina.data.Role
import com.example.zd7_moskvina.data.StudentEntity
import com.example.zd7_moskvina.data.StudentRow
import com.example.zd7_moskvina.data.UniSpecRow
import com.example.zd7_moskvina.data.UniversityEntity
import com.example.zd7_moskvina.data.Validators
import java.util.Locale

@Composable
fun StudentsScreen(vm: AppViewModel, role: Role) {
    val students by vm.studentRows.collectAsState()
    val enrolls by vm.enrollments.collectAsState()
    val unis by vm.universities.collectAsState()
    val uniSpecs by vm.uniSpecRows.collectAsState()

    var q by remember { mutableStateOf("") }
    var uniFilter by remember { mutableStateOf<UniversityEntity?>(null) }
    var editor by remember { mutableStateOf<Editor<StudentRow>?>(null) }
    var deleting by remember { mutableStateOf<StudentRow?>(null) }

    val canEdit = role.canEditStudents
    val byStudent = remember(enrolls) { enrolls.groupBy { it.studentId } }
    val filterId = uniFilter?.id
    val shown = remember(students, q, filterId) {
        val t = q.trim().lowercase()
        students.filter { (filterId == null || it.universityId == filterId) && it.fullName.lowercase().contains(t) }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    label = { Text("Поиск по ФИО") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownField<UniversityEntity?>(
                    label = "Университет",
                    selectedText = uniFilter?.name ?: "Все",
                    items = listOf<UniversityEntity?>(null) + unis,
                    itemText = { it?.name ?: "Все университеты" },
                    onSelect = { uniFilter = it }
                )
                Text("Найдено: ${shown.size}", style = MaterialTheme.typography.labelMedium)
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(shown, key = { it.id }) { st ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(st.fullName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${Validators.formatDate(st.birthDate)}  •  балл ${String.format(Locale.US, "%.1f", st.certificateScore)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(st.universityName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                byStudent[st.id].orEmpty().forEach {
                                    Text(
                                        "• ${it.code} ${it.specialtyName} — ${if (it.isBudget) "бюджет" else "внебюджет"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (canEdit) {
                                IconButton(onClick = { editor = Editor(st) }) { Icon(Icons.Default.Edit, "Изменить") }
                                IconButton(onClick = { deleting = st }) { Icon(Icons.Default.Delete, "Удалить") }
                            }
                        }
                    }
                }
            }
        }
        if (canEdit) {
            FloatingActionButton(
                onClick = { editor = Editor(null) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            ) { Icon(Icons.Default.Add, "Добавить студента") }
        }
    }

    editor?.let { e ->
        StudentDialog(
            vm = vm,
            existing = e.item,
            existingEnrollments = e.item?.let { byStudent[it.id] }.orEmpty(),
            universities = unis,
            uniSpecs = uniSpecs,
            onClose = { editor = null }
        )
    }
    deleting?.let { st ->
        ConfirmDialog(
            text = "Удалить студента «${st.fullName}»?",
            onConfirm = { vm.deleteStudent(st.id) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun StudentDialog(
    vm: AppViewModel,
    existing: StudentRow?,
    existingEnrollments: List<EnrollmentRow>,
    universities: List<UniversityEntity>,
    uniSpecs: List<UniSpecRow>,
    onClose: () -> Unit
) {
    var name by remember { mutableStateOf(existing?.fullName ?: "") }
    var uni by remember { mutableStateOf(universities.firstOrNull { it.id == existing?.universityId }) }
    var birth by remember { mutableStateOf(existing?.birthDate) }
    var score by remember { mutableStateOf(existing?.certificateScore?.toString() ?: "") }
    var selected by remember { mutableStateOf(existingEnrollments.map { it.specialtyId }.toSet()) }
    var budgetId by remember { mutableStateOf(existingEnrollments.firstOrNull { it.isBudget }?.specialtyId) }
    var error by remember { mutableStateOf<String?>(null) }

    val available = uniSpecs.filter { it.universityId == uni?.id }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (existing == null) "Новый студент" else "Изменить студента") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("ФИО") }, modifier = Modifier.fillMaxWidth())
                DropdownField(
                    label = "Университет",
                    selectedText = uni?.name,
                    items = universities,
                    itemText = { it.name },
                    onSelect = {
                        if (it.id != uni?.id) { selected = emptySet(); budgetId = null }
                        uni = it
                    }
                )
                DateField(value = birth, onChange = { birth = it })
                OutlinedTextField(
                    score, { score = it },
                    label = { Text("Балл аттестата (1–10)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Специальности (бюджет — только на одной)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                if (uni == null) Text("Сначала выберите университет", style = MaterialTheme.typography.bodySmall)
                available.forEach { s ->
                    val on = s.specialtyId in selected
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = on,
                            onCheckedChange = { c ->
                                selected = if (c) selected + s.specialtyId else selected - s.specialtyId
                                if (!c && budgetId == s.specialtyId) budgetId = null
                            }
                        )
                        Text("${s.code} ${s.name}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        if (on) {
                            FilterChip(
                                selected = budgetId == s.specialtyId,
                                onClick = { budgetId = if (budgetId == s.specialtyId) null else s.specialtyId },
                                label = { Text("Бюджет") }
                            )
                        }
                    }
                }
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val u = uni
                val b = birth
                val sc = score.replace(',', '.').toDoubleOrNull()
                when {
                    u == null -> error = "Выберите университет"
                    b == null -> error = "Выберите дату рождения"
                    sc == null -> error = "Введите балл аттестата числом"
                    else -> vm.saveStudent(
                        StudentEntity(
                            id = existing?.id ?: 0,
                            fullName = name.trim(),
                            birthDate = b,
                            certificateScore = sc,
                            universityId = u.id
                        ),
                        selected,
                        budgetId
                    ) { r ->
                        when (r) {
                            is Op.Ok -> onClose()
                            is Op.Error -> error = r.message
                        }
                    }
                }
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Отмена") } }
    )
}
