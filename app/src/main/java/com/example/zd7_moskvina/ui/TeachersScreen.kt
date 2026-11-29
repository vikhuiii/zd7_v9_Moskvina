package com.example.zd7_moskvina.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.zd7_moskvina.data.Op
import com.example.zd7_moskvina.data.Repository
import com.example.zd7_moskvina.data.Role
import com.example.zd7_moskvina.data.TeacherEntity
import com.example.zd7_moskvina.data.TeacherLoadRow
import com.example.zd7_moskvina.data.TeacherRow
import com.example.zd7_moskvina.data.UniSpecRow
import com.example.zd7_moskvina.data.UniversityEntity
import java.util.Locale

@Composable
fun TeachersScreen(vm: AppViewModel, role: Role) {
    val teachers by vm.teacherRows.collectAsState()
    val loads by vm.teacherLoads.collectAsState()
    val unis by vm.universities.collectAsState()
    val uniSpecs by vm.uniSpecRows.collectAsState()

    var q by remember { mutableStateOf("") }
    var editor by remember { mutableStateOf<Editor<TeacherRow>?>(null) }
    var deleting by remember { mutableStateOf<TeacherRow?>(null) }

    val canEdit = role.canEditTeachers
    val byTeacher = remember(loads) { loads.groupBy { it.teacherId } }
    val shown = remember(teachers, q) {
        val t = q.trim().lowercase()
        teachers.filter { it.fullName.lowercase().contains(t) }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                label = { Text("Поиск по ФИО") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(shown, key = { it.id }) { t ->
                    val over = Repository.overtimeHours(t.totalHours)
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.fullName, style = MaterialTheme.typography.titleSmall)
                                Text(t.universityName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                byTeacher[t.id].orEmpty().forEach {
                                    Text(
                                        "• ${it.specialtyName} — ${it.hours} ч",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "Всего: ${t.totalHours} ч/год" +
                                        if (over > 0) "  •  сверх нормы ${over} ч, доплата ${String.format(Locale.US, "%.2f", Repository.overtimeBonus(t.totalHours))} BYN" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (over > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (canEdit) {
                                IconButton(onClick = { editor = Editor(t) }) { Icon(Icons.Default.Edit, "Изменить") }
                                IconButton(onClick = { deleting = t }) { Icon(Icons.Default.Delete, "Удалить") }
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
            ) { Icon(Icons.Default.Add, "Добавить преподавателя") }
        }
    }

    editor?.let { e ->
        TeacherDialog(
            vm = vm,
            existing = e.item,
            existingLoads = e.item?.let { byTeacher[it.id] }.orEmpty(),
            universities = unis,
            uniSpecs = uniSpecs,
            onClose = { editor = null }
        )
    }
    deleting?.let { t ->
        ConfirmDialog(
            text = "Удалить преподавателя «${t.fullName}»?",
            onConfirm = { vm.deleteTeacher(t.id) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun TeacherDialog(
    vm: AppViewModel,
    existing: TeacherRow?,
    existingLoads: List<TeacherLoadRow>,
    universities: List<UniversityEntity>,
    uniSpecs: List<UniSpecRow>,
    onClose: () -> Unit
) {
    var name by remember { mutableStateOf(existing?.fullName ?: "") }
    var uni by remember { mutableStateOf(universities.firstOrNull { it.id == existing?.universityId }) }
    val hours = remember {
        mutableStateMapOf<Long, String>().apply {
            existingLoads.forEach { put(it.specialtyId, it.hours.toString()) }
        }
    }
    var error by remember { mutableStateOf<String?>(null) }

    val available = uniSpecs.filter { it.universityId == uni?.id }
    val total = hours.values.sumOf { it.toIntOrNull() ?: 0 }
    val over = Repository.overtimeHours(total)

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (existing == null) "Новый преподаватель" else "Изменить преподавателя") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("ФИО") }, modifier = Modifier.fillMaxWidth())
                DropdownField(
                    label = "Университет",
                    selectedText = uni?.name,
                    items = universities,
                    itemText = { it.name },
                    onSelect = {
                        if (it.id != uni?.id) hours.clear()
                        uni = it
                    }
                )
                Text("Специальности и часы в год", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                if (uni == null) Text("Сначала выберите университет", style = MaterialTheme.typography.bodySmall)
                available.forEach { s ->
                    val on = hours.containsKey(s.specialtyId)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = on,
                            onCheckedChange = { c -> if (c) hours[s.specialtyId] = "" else hours.remove(s.specialtyId) }
                        )
                        Text("${s.code} ${s.name}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        if (on) {
                            OutlinedTextField(
                                value = hours[s.specialtyId].orEmpty(),
                                onValueChange = { v -> hours[s.specialtyId] = v.filter { ch -> ch.isDigit() }.take(4) },
                                label = { Text("ч") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.width(90.dp)
                            )
                        }
                    }
                }
                Text(
                    "Итого: $total ч (норма ${Repository.MAX_HOURS})" +
                        if (over > 0) " — доплата ${String.format(Locale.US, "%.2f", Repository.overtimeBonus(total))} BYN" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (over > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val u = uni
                if (u == null) {
                    error = "Выберите университет"
                } else {
                    val loads = hours.mapValues { it.value.toIntOrNull() ?: 0 }
                    vm.saveTeacher(
                        TeacherEntity(id = existing?.id ?: 0, fullName = name.trim(), universityId = u.id),
                        loads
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
