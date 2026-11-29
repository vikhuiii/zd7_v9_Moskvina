@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMotionApi::class)

package com.example.zd7_moskvina.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.constraintlayout.compose.ExperimentalMotionApi
import androidx.constraintlayout.compose.MotionLayout
import androidx.constraintlayout.compose.MotionScene
import coil.compose.AsyncImage
import com.example.zd7_moskvina.data.Op
import com.example.zd7_moskvina.data.REGIONS
import com.example.zd7_moskvina.data.Role
import com.example.zd7_moskvina.data.SpecialtyEntity
import com.example.zd7_moskvina.data.UniversityEntity
import com.example.zd7_moskvina.data.faviconUrl

// Сцена MotionLayout: заголовок «выезжает» вверх, статистика проявляется
private const val HEADER_SCENE = """
{
  ConstraintSets: {
    start: {
      title: {
        width: 'wrap', height: 'wrap',
        start: ['parent', 'start', 16],
        top: ['parent', 'top', 40]
      },
      stats: {
        width: 'wrap', height: 'wrap',
        start: ['parent', 'start', 16],
        top: ['title', 'bottom', 8],
        alpha: 0
      }
    },
    end: {
      title: {
        width: 'wrap', height: 'wrap',
        start: ['parent', 'start', 16],
        top: ['parent', 'top', 14]
      },
      stats: {
        width: 'wrap', height: 'wrap',
        start: ['parent', 'start', 16],
        top: ['title', 'bottom', 8],
        alpha: 1
      }
    }
  },
  Transitions: {
    default: { from: 'start', to: 'end' }
  }
}
"""

@Composable
fun HomeScreen(vm: AppViewModel, role: Role, onOpen: (Long) -> Unit) {
    val list by vm.homeList.collectAsState()
    val allUnis by vm.universities.collectAsState()
    val students by vm.studentRows.collectAsState()
    val query by vm.query.collectAsState()
    val byName by vm.searchByName.collectAsState()
    val status by vm.apiStatus.collectAsState()
    val specialties by vm.specialties.collectAsState()
    val uniSpecs by vm.uniSpecRows.collectAsState()

    var grouped by remember { mutableStateOf(true) }
    var editor by remember { mutableStateOf<Editor<UniversityEntity>?>(null) }
    var deleting by remember { mutableStateOf<UniversityEntity?>(null) }
    val canEdit = role.canEditUniversities

    Box(Modifier.fillMaxWidth()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                StatsHeader(
                    unis = allUnis.size,
                    students = students.size,
                    regions = allUnis.map { it.region }.distinct().size
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { vm.onQuery(it) },
                        label = { Text(if (byName) "Поиск по названию вуза (API)" else "Поиск по специальности") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(selected = byName, onClick = { vm.setSearchByName(true) }, label = { Text("По названию") })
                        FilterChip(selected = !byName, onClick = { vm.setSearchByName(false) }, label = { Text("По специальности") })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Группировать по областям")
                        Switch(checked = grouped, onCheckedChange = { grouped = it })
                    }
                    status?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            if (list.isNotEmpty()) {
                item {
                    key(list.size) { UniversityCarousel(list.take(12), onOpen) }
                }
            }
            if (grouped) {
                val groups = list.groupBy { it.region }.toSortedMap()
                for ((region, group) in groups) {
                    item(key = "h_$region") {
                        Text(
                            "$region (${group.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    items(group, key = { it.id }) { u ->
                        UniversityCard(u, canEdit, onOpen, onEdit = { editor = Editor(u) }, onDelete = { deleting = u })
                    }
                }
            } else {
                items(list, key = { it.id }) { u ->
                    UniversityCard(u, canEdit, onOpen, onEdit = { editor = Editor(u) }, onDelete = { deleting = u })
                }
            }
            if (list.isEmpty()) {
                item { Text("Ничего не найдено", modifier = Modifier.padding(16.dp)) }
            }
        }

        if (canEdit) {
            FloatingActionButton(
                onClick = { editor = Editor(null) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            ) { Icon(Icons.Default.Add, "Добавить вуз") }
        }
    }

    editor?.let { e ->
        val linked = remember(e, uniSpecs) {
            uniSpecs.filter { it.universityId == e.item?.id }.map { it.specialtyId }.toSet()
        }
        UniversityDialog(vm, e.item, specialties, linked) { editor = null }
    }
    deleting?.let { u ->
        ConfirmDialog(
            text = "Удалить «${u.name}» вместе со студентами и преподавателями?",
            onConfirm = { vm.deleteUniversity(u) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun StatsHeader(unis: Int, students: Int, regions: Int) {
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { expanded = true }
    val progress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(900),
        label = "headerProgress"
    )
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        MotionLayout(
            motionScene = MotionScene(content = HEADER_SCENE),
            progress = progress,
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            Text(
                "Университеты Беларуси",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.layoutId("title")
            )
            Text(
                "Вузов: $unis  •  Областей: $regions  •  Студентов: $students",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.layoutId("stats")
            )
        }
    }
}

@Composable
private fun UniversityCarousel(items: List<UniversityEntity>, onOpen: (Long) -> Unit) {
    val listState = rememberLazyListState()
    LazyRow(
        state = listState,
        flingBehavior = rememberSnapFlingBehavior(lazyListState = listState),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
    ) {
        items(items, key = { it.id }) { u ->
            Column(
                modifier = Modifier
                    .width(170.dp)
                    .height(170.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .clickable { onOpen(u.id) }
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AsyncImage(
                    model = u.photoUrl,
                    contentDescription = u.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(64.dp)
                )
                Text(
                    u.name,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun UniversityCard(
    u: UniversityEntity,
    canEdit: Boolean,
    onOpen: (Long) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(onClick = { onOpen(u.id) }, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AsyncImage(
                model = u.photoUrl,
                contentDescription = u.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(6.dp)
            )
            Column(Modifier.weight(1f)) {
                Text(u.name, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(u.region, u.website).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canEdit) {
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "Изменить") }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Удалить") }
            }
        }
    }
}

@Composable
private fun UniversityDialog(
    vm: AppViewModel,
    existing: UniversityEntity?,
    specialties: List<SpecialtyEntity>,
    linkedIds: Set<Long>,
    onClose: () -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var region by remember { mutableStateOf(existing?.region ?: "") }
    var website by remember { mutableStateOf(existing?.website ?: "") }
    var photo by remember { mutableStateOf(existing?.photoUrl ?: "") }
    var selected by remember { mutableStateOf(linkedIds) }
    var newCode by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (existing == null) "Новый вуз" else "Изменить вуз") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Название") }, modifier = Modifier.fillMaxWidth())
                DropdownField(
                    label = "Область",
                    selectedText = region.ifBlank { null },
                    items = REGIONS,
                    itemText = { it },
                    onSelect = { region = it }
                )
                OutlinedTextField(website, { website = it }, label = { Text("Сайт (домен, например bsu.by)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(photo, { photo = it }, label = { Text("Фото (URL, необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Text("Специальности вуза", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                specialties.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = s.id in selected,
                            onCheckedChange = { on -> selected = if (on) selected + s.id else selected - s.id }
                        )
                        Text("${s.code} ${s.name}", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Text("Новая специальность", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                OutlinedTextField(newCode, { newCode = it }, label = { Text("Номер (1-40 01 01)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(newName, { newName = it }, label = { Text("Название") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = {
                    vm.addSpecialty(newCode, newName) { r ->
                        when (r) {
                            is Op.Ok -> { newCode = ""; newName = ""; error = null }
                            is Op.Error -> error = r.message
                        }
                    }
                }) { Text("Добавить специальность") }

                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val site = website.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/')
                val photoUrl = photo.trim().ifEmpty { if (site.isNotEmpty()) faviconUrl(site) else "" }.ifEmpty { null }
                val u = UniversityEntity(
                    id = existing?.id ?: 0,
                    name = name.trim(),
                    region = region.trim(),
                    photoUrl = photoUrl,
                    website = site.ifEmpty { null }
                )
                vm.saveUniversity(u, selected) { r ->
                    when (r) {
                        is Op.Ok -> onClose()
                        is Op.Error -> error = r.message
                    }
                }
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Отмена") } }
    )
}

