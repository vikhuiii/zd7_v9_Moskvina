package com.example.zd7_moskvina.ui

import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.zd7_moskvina.data.Repository
import com.example.zd7_moskvina.data.SpecialtyStat
import com.example.zd7_moskvina.data.Validators
import com.squareup.picasso.Picasso
import java.util.Locale

@Composable
fun UniversityDetailScreen(vm: AppViewModel, id: Long, onBack: () -> Unit) {
    val unis by vm.universities.collectAsState()
    val allStudents by vm.studentRows.collectAsState()
    val enrolls by vm.enrollments.collectAsState()
    val allTeachers by vm.teacherRows.collectAsState()
    val loads by vm.teacherLoads.collectAsState()
    val stats by remember(id) { vm.specialtyStats(id) }.collectAsState(initial = emptyList<SpecialtyStat>())
    val budget by remember(id) { vm.budgetCount(id) }.collectAsState(initial = 0)

    val u = unis.firstOrNull { it.id == id }
    if (u == null) {
        if (unis.isNotEmpty()) LaunchedEffect(Unit) { onBack() }
        return
    }

    val students = allStudents.filter { it.universityId == id }
    val teachers = allTeachers.filter { it.universityId == id }
    val byStudent = enrolls.groupBy { it.studentId }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Picasso загрузка через AndroidView (как в задании!)
                    AndroidView(
                        factory = { context ->
                            ImageView(context).apply {
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                Picasso.get()
                                    .load(u.photoUrl)
                                    .placeholder(android.R.drawable.ic_menu_gallery)
                                    .into(this)
                            }
                        },
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(8.dp)
                    )
                    Column {
                        Text(u.name, style = MaterialTheme.typography.titleMedium)
                        Text(u.region, style = MaterialTheme.typography.bodyMedium)
                        u.website?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                        Text("Номер вуза: ${u.id}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Бюджетные места: $budget / ${Repository.MAX_BUDGET}", style = MaterialTheme.typography.titleSmall)
                    LinearProgressIndicator(
                        progress = { (budget.toFloat() / Repository.MAX_BUDGET).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Студентов всего: ${students.size}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item { SectionTitle("Специальности: студенты и группы") }
        if (stats.isEmpty()) item { Text("Специальности не назначены") }
        items(stats, key = { "s${it.specialtyId}" }) { s ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("${s.code} ${s.name}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Студентов: ${s.studentCount}  •  Групп: ${Repository.groupsFor(s.studentCount)} (по ${Repository.GROUP_SIZE} чел.)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        item { SectionTitle("Преподаватели (${teachers.size})") }
        items(teachers, key = { "t${it.id}" }) { t ->
            val over = Repository.overtimeHours(t.totalHours)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(t.fullName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Нагрузка: ${t.totalHours} ч/год" + if (over > 0) " (+$over ч, доплата ${String.format(Locale.US, "%.2f", Repository.overtimeBonus(t.totalHours))} BYN)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (over > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                    val spec = loads.filter { it.teacherId == t.id }.joinToString("; ") { "${it.specialtyName} — ${it.hours} ч" }
                    if (spec.isNotEmpty()) Text(spec, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item { SectionTitle("Студенты (${students.size})") }
        items(students.sortedByDescending { it.certificateScore }, key = { "st${it.id}" }) { st ->
            val rows = byStudent[st.id].orEmpty()
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(st.fullName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${Validators.formatDate(st.birthDate)}  •  балл ${String.format(Locale.US, "%.1f", st.certificateScore)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    rows.forEach {
                        Text(
                            "• ${it.code} ${it.specialtyName} — ${if (it.isBudget) "бюджет" else "внебюджет"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp))
}