@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMotionApi::class)

package com.example.zd7_moskvina.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.constraintlayout.compose.ExperimentalMotionApi
import androidx.constraintlayout.compose.MotionLayout
import androidx.constraintlayout.compose.MotionScene
import com.example.zd7_moskvina.data.Op
import com.example.zd7_moskvina.data.REGIONS
import com.example.zd7_moskvina.data.Role
import com.example.zd7_moskvina.data.SpecialtyEntity
import com.example.zd7_moskvina.data.UniversityEntity
import com.example.zd7_moskvina.data.faviconUrl

private const val CAROUSEL_SCENE = """
{
  ConstraintSets: {
    start: {
      card: {
        width: 200, height: 150,
        start: ['parent', 'start', 16],
        top: ['parent', 'top', 0],
        rotationY: -15,
        alpha: 0.7
      }
    },
    end: {
      card: {
        width: 200, height: 150,
        start: ['parent', 'start', 16],
        top: ['parent', 'top', 0],
        rotationY: 0,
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

    // Box — корневой контейнер, чтобы FloatingActionButton можно было
    // наложить поверх списка через Modifier.align()
    Box(modifier = Modifier.fillMaxSize()) {

        Column(modifier = Modifier.fillMaxSize()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Университеты Беларуси", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Вузов: ${allUnis.size} • Областей: ${allUnis.map { it.region }.distinct().size} • Студентов: ${students.size}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { vm.onQuery(it) },
                    label = { Text(if (byName) "Поиск по названию вуза" else "Поиск по специальности") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

                status?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (list.isNotEmpty()) {
                UniversityCarousel(list.take(6), onOpen)
                Spacer(modifier = Modifier.height(8.dp))
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (grouped) {
                    val groups = list.groupBy { it.region }.toSortedMap()
                    for ((region, group) in groups) {
                        item(key = "h_$region") {
                            Text(
                                "$region (${group.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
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
        }

        // FloatingActionButton теперь ВНУТРИ Box — align работает
        if (canEdit) {
            FloatingActionButton(
                onClick = { editor = Editor(null) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)   // ← BottomEnd, не End!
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
            text = "Удалить «${u.name}»?",
            onConfirm = { vm.deleteUniversity(u) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun UniversityCarousel(items: List<UniversityEntity>, onOpen: (Long) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier.fillMaxWidth().height(170.dp)
    ) {
        items(items, key = { it.id }) { u ->
            MotionLayout(
                motionScene = MotionScene(content = CAROUSEL_SCENE),
                progress = 1f,
                modifier = Modifier
                    .width(200.dp)
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .clickable { onOpen(u.id) }
            ) {
                Column(
                    modifier = Modifier.layoutId("card").padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        u.name,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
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
            Column(Modifier.weight(1f)) {
                Text(u.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(u.region, u.website).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall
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
                OutlinedTextField(website, { website = it }, label = { Text("Сайт") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(photo, { photo = it }, label = { Text("Фото (URL)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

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
                OutlinedTextField(newCode, { newCode = it }, label = { Text("Номер") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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