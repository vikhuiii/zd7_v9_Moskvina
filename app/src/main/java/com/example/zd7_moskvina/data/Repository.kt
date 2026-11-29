package com.example.zd7_moskvina.data

import androidx.room.withTransaction
import com.example.zd7_moskvina.data.AppDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

sealed class Op {
    data class Ok(val message: String? = null) : Op()
    data class Error(val message: String) : Op()
}

class Repository(private val db: AppDatabase, private val api: UniversityApi) {

    companion object {
        const val MAX_BUDGET = 50          // мест на бюджете в одном вузе
        const val GROUP_SIZE = 15          // человек в группе
        const val MAX_HOURS = 1440         // часов в год на преподавателя
        const val OVERTIME_RATE_BYN = 12.0 // доплата за 1 час сверх нормы

        fun groupsFor(students: Int): Int = (students + GROUP_SIZE - 1) / GROUP_SIZE
        fun overtimeHours(total: Int): Int = if (total > MAX_HOURS) total - MAX_HOURS else 0
        fun overtimeBonus(total: Int): Double = overtimeHours(total) * OVERTIME_RATE_BYN
    }

    private val users = db.userDao()
    private val unis = db.universityDao()
    private val students = db.studentDao()
    private val teachers = db.teacherDao()

    // ---------- потоки данных ----------
    val universities = unis.observeAll()
    val specialties = unis.observeSpecialties()
    val uniSpecRows = unis.observeUniSpecRows()
    val studentRows = students.observeRows()
    val enrollments = students.observeEnrollments()
    val teacherRows = teachers.observeRows()
    val teacherLoads = teachers.observeLoads()
    fun specialtyStats(uid: Long) = unis.observeSpecialtyStats(uid)
    fun budgetCount(uid: Long) = students.observeBudgetCount(uid)

    // ---------- начальные данные ----------
    suspend fun seedIfEmpty() {
        if (unis.count() == 0) Seeder.seed(db)
    }

    // ---------- авторизация ----------
    suspend fun register(login: String, email: String, password: String, role: Role): Op {
        if (users.byLogin(login) != null) return Op.Error("Такой логин уже занят")
        if (users.byEmail(email) != null) return Op.Error("Эта почта уже зарегистрирована")
        users.insert(UserEntity(login = login, email = email, password = sha256(password), role = role.name))
        return Op.Ok()
    }

    suspend fun login(login: String, password: String, role: Role): UserEntity? {
        val u = users.byLogin(login) ?: return null
        return if (u.password == sha256(password) && u.role == role.name) u else null
    }

    // ---------- API ----------
    suspend fun syncFromApi(name: String?): Op = withContext(Dispatchers.IO) {
        try {
            val list = api.search("Belarus", name)
            var added = 0
            for (d in list) {
                val title = d.name?.trim().orEmpty()
                if (title.isEmpty()) continue
                val domain = d.domains?.firstOrNull()?.trim()?.lowercase()?.removePrefix("www.")
                    ?: d.webPages?.firstOrNull()?.let { hostOf(it) }
                val exists = (domain != null && unis.getByWebsite(domain) != null) || unis.getByName(title) != null
                if (exists) continue
                val region = d.stateProvince?.trim()?.takeIf { it.isNotEmpty() } ?: guessRegion(title)
                unis.insert(
                    UniversityEntity(
                        name = title,
                        region = region,
                        photoUrl = domain?.let { faviconUrl(it) },
                        website = domain
                    )
                )
                added++
            }
            Op.Ok(if (added > 0) "Из API добавлено вузов: $added" else "API: новых вузов нет (найдено ${list.size})")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Op.Error("API недоступно, используется локальная база")
        }
    }

    private fun hostOf(url: String): String? =
        runCatching { java.net.URI(url).host }.getOrNull()?.removePrefix("www.")

    /** В API почти всегда нет области — определяем по названию. */
    private fun guessRegion(name: String): String {
        val n = name.lowercase()
        return when {
            "brest" in n -> "Брестская область"
            "gomel" in n || "homel" in n -> "Гомельская область"
            "grodno" in n || "hrodna" in n -> "Гродненская область"
            "vitebsk" in n || "viciebsk" in n -> "Витебская область"
            "mogilev" in n || "mahilyow" in n || "mogilyov" in n -> "Могилёвская область"
            else -> "г. Минск"
        }
    }

    // ---------- университеты ----------
    suspend fun saveUniversity(u: UniversityEntity, specialtyIds: Set<Long>): Op {
        if (u.name.isBlank()) return Op.Error("Введите название вуза")
        if (u.region.isBlank()) return Op.Error("Выберите область")
        db.withTransaction {
            val id = if (u.id == 0L) unis.insert(u) else { unis.update(u); u.id }
            val removed = unis.linkedSpecialtyIds(id).filter { it !in specialtyIds }
            if (removed.isNotEmpty()) {
                // убранная специальность -> убираем и записи студентов/нагрузку преподавателей
                students.deleteEnrollmentsForSpecialties(id, removed)
                teachers.deleteLoadsForSpecialties(id, removed)
            }
            unis.clearLinks(id)
            unis.insertLinks(specialtyIds.map { UniversitySpecialty(id, it) })
        }
        return Op.Ok()
    }

    suspend fun deleteUniversity(u: UniversityEntity): Op {
        unis.delete(u)
        return Op.Ok("Вуз удалён")
    }

    suspend fun addSpecialty(code: String, name: String): Op {
        if (code.isBlank() || name.isBlank()) return Op.Error("Введите номер и название специальности")
        if (unis.specialtyCodeCount(code.trim()) > 0) return Op.Error("Специальность с таким номером уже есть")
        unis.insertSpecialty(SpecialtyEntity(code = code.trim(), name = name.trim()))
        return Op.Ok()
    }

    // ---------- студенты ----------
    suspend fun saveStudent(student: StudentEntity, specialtyIds: Set<Long>, budgetSpecialtyId: Long?): Op {
        Validators.fullName(student.fullName)?.let { return Op.Error(it) }
        if (student.universityId == 0L) return Op.Error("Выберите университет")
        Validators.birthDateError(student.birthDate)?.let { return Op.Error(it) }
        if (student.certificateScore < 1.0 || student.certificateScore > 10.0) {
            return Op.Error("Балл аттестата — от 1,0 до 10,0")
        }
        if (specialtyIds.isEmpty()) return Op.Error("Выберите хотя бы одну специальность")
        if (budgetSpecialtyId != null && budgetSpecialtyId !in specialtyIds) {
            return Op.Error("Бюджет можно выбрать только среди выбранных специальностей")
        }
        val allowed = unis.linkedSpecialtyIds(student.universityId).toSet()
        if (!allowed.containsAll(specialtyIds)) return Op.Error("В этом вузе нет выбранной специальности")

        return db.withTransaction {
            val id = if (student.id == 0L) students.insert(student) else { students.update(student); student.id }
            students.clearEnrollments(id)

            var budgetId = budgetSpecialtyId
            var note: String? = null
            if (budgetId != null) {
                // Правило: максимум 50 бюджетных мест, их занимают студенты с наивысшим баллом
                if (students.budgetCount(student.universityId, id) >= MAX_BUDGET) {
                    val lowest = students.lowestBudget(student.universityId, id)
                    if (lowest != null && student.certificateScore > lowest.score) {
                        students.revokeBudget(lowest.id)
                        note = "Бюджет заполнен (${MAX_BUDGET}): студент с баллом ${fmt(lowest.score)} переведён на внебюджет"
                    } else {
                        budgetId = null
                        note = "Бюджетных мест нет (${MAX_BUDGET}), балл не выше проходного — записан на внебюджет"
                    }
                }
            }
            students.insertEnrollments(specialtyIds.map { EnrollmentEntity(id, it, it == budgetId) })
            Op.Ok(note)
        }
    }

    suspend fun deleteStudent(id: Long): Op {
        students.deleteById(id)
        return Op.Ok("Студент удалён")
    }

    // ---------- преподаватели ----------
    suspend fun saveTeacher(teacher: TeacherEntity, loads: Map<Long, Int>): Op {
        Validators.fullName(teacher.fullName)?.let { return Op.Error(it) }
        if (teacher.universityId == 0L) return Op.Error("Выберите университет")
        if (loads.isEmpty()) return Op.Error("Выберите хотя бы одну специальность")
        if (loads.values.any { it <= 0 }) return Op.Error("Укажите часы (больше 0) для каждой специальности")
        val allowed = unis.linkedSpecialtyIds(teacher.universityId).toSet()
        if (!allowed.containsAll(loads.keys)) return Op.Error("В этом вузе нет выбранной специальности")

        db.withTransaction {
            val id = if (teacher.id == 0L) teachers.insert(teacher) else { teachers.update(teacher); teacher.id }
            teachers.clearLoads(id)
            teachers.insertLoads(loads.map { (spec, h) -> TeacherSpecialtyEntity(id, spec, h) })
        }
        val total = loads.values.sum()
        return if (total > MAX_HOURS) {
            Op.Ok("Нагрузка $total ч больше нормы $MAX_HOURS ч: доплата ${money(overtimeBonus(total))} BYN")
        } else Op.Ok()
    }

    suspend fun deleteTeacher(id: Long): Op {
        teachers.deleteById(id)
        return Op.Ok("Преподаватель удалён")
    }

    private fun fmt(d: Double) = String.format(Locale.US, "%.1f", d)
    private fun money(d: Double) = String.format(Locale.US, "%.2f", d)
}
