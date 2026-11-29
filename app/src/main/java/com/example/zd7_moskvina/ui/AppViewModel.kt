package com.example.zd7_moskvina.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.zd7_moskvina.UniApp
import com.example.zd7_moskvina.data.Op
import com.example.zd7_moskvina.data.Role
import com.example.zd7_moskvina.data.Session
import com.example.zd7_moskvina.data.StudentEntity
import com.example.zd7_moskvina.data.TeacherEntity
import com.example.zd7_moskvina.data.UniversityEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val uniApp = app as UniApp
    private val repo = uniApp.repository
    private val prefs = uniApp.prefs

    // ---------- сессия ----------
    val session = MutableStateFlow(prefs.load())
    val ready = MutableStateFlow(false)
    val authError = MutableStateFlow<String?>(null)
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 16)

    init {
        viewModelScope.launch {
            repo.seedIfEmpty()
            ready.value = true
            syncApi(null, silent = true)
        }
    }

    fun clearAuthError() {
        authError.value = null
    }

    fun login(login: String, password: String, role: Role) {
        viewModelScope.launch {
            val user = repo.login(login.trim(), password, role)
            if (user == null) {
                authError.value = "Неверный логин, пароль или режим"
            } else {
                authError.value = null
                val s = Session(user.login, role)
                prefs.save(s)
                session.value = s
            }
        }
    }

    fun register(login: String, email: String, password: String, role: Role) {
        viewModelScope.launch {
            when (val r = repo.register(login.trim(), email.trim(), password, role)) {
                is Op.Error -> authError.value = r.message
                is Op.Ok -> {
                    authError.value = null
                    val s = Session(login.trim(), role)
                    prefs.save(s)
                    session.value = s
                }
            }
        }
    }

    fun logout() {
        prefs.clear()
        session.value = null
    }

    // ---------- данные ----------
    private fun <T> Flow<T>.state(initial: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)

    val universities = repo.universities.state(emptyList())
    val specialties = repo.specialties.state(emptyList())
    val uniSpecRows = repo.uniSpecRows.state(emptyList())
    val studentRows = repo.studentRows.state(emptyList())
    val enrollments = repo.enrollments.state(emptyList())
    val teacherRows = repo.teacherRows.state(emptyList())
    val teacherLoads = repo.teacherLoads.state(emptyList())

    fun specialtyStats(uid: Long) = repo.specialtyStats(uid)
    fun budgetCount(uid: Long) = repo.budgetCount(uid)

    // ---------- поиск на главной ----------
    val query = MutableStateFlow("")
    val searchByName = MutableStateFlow(true)
    val apiStatus = MutableStateFlow<String?>(null)
    private var apiJob: Job? = null

    val homeList = combine(universities, uniSpecRows, query, searchByName) { unis, rows, q, byName ->
        val t = q.trim().lowercase()
        when {
            t.isEmpty() -> unis
            byName -> unis.filter { it.name.lowercase().contains(t) || (it.website ?: "").lowercase().contains(t) }
            else -> {
                val ids = rows.filter { it.code.lowercase().contains(t) || it.name.lowercase().contains(t) }
                    .map { it.universityId }.toSet()
                unis.filter { it.id in ids }
            }
        }
    }.state(emptyList())

    fun onQuery(q: String) {
        query.value = q
        apiJob?.cancel()
        // поиск по названию: данные берём через API (с задержкой, чтобы не слать запрос на каждую букву)
        if (searchByName.value && q.trim().length >= 3) {
            apiJob = viewModelScope.launch {
                delay(600)
                apiStatus.value = when (val r = repo.syncFromApi(q.trim())) {
                    is Op.Ok -> r.message
                    is Op.Error -> r.message
                }
            }
        } else {
            apiStatus.value = null
        }
    }

    fun setSearchByName(v: Boolean) {
        searchByName.value = v
        apiStatus.value = null
    }

    fun syncApi(name: String?, silent: Boolean) {
        viewModelScope.launch {
            val r = repo.syncFromApi(name)
            if (!silent) {
                messages.tryEmit(
                    when (r) {
                        is Op.Ok -> r.message ?: "Готово"
                        is Op.Error -> r.message
                    }
                )
            }
        }
    }

    // ---------- изменение данных ----------
    private fun exec(onResult: (Op) -> Unit, block: suspend () -> Op) {
        viewModelScope.launch {
            val r = block()
            if (r is Op.Ok) r.message?.let { messages.tryEmit(it) }
            onResult(r)
        }
    }

    fun saveUniversity(u: UniversityEntity, specialtyIds: Set<Long>, onResult: (Op) -> Unit) =
        exec(onResult) { repo.saveUniversity(u, specialtyIds) }

    fun deleteUniversity(u: UniversityEntity) = exec({}) { repo.deleteUniversity(u) }

    fun addSpecialty(code: String, name: String, onResult: (Op) -> Unit) =
        exec(onResult) { repo.addSpecialty(code, name) }

    fun saveStudent(s: StudentEntity, specialtyIds: Set<Long>, budgetId: Long?, onResult: (Op) -> Unit) =
        exec(onResult) { repo.saveStudent(s, specialtyIds, budgetId) }

    fun deleteStudent(id: Long) = exec({}) { repo.deleteStudent(id) }

    fun saveTeacher(t: TeacherEntity, loads: Map<Long, Int>, onResult: (Op) -> Unit) =
        exec(onResult) { repo.saveTeacher(t, loads) }

    fun deleteTeacher(id: Long) = exec({}) { repo.deleteTeacher(id) }
}