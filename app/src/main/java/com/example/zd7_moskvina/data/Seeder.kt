package com.example.zd7_moskvina.data

import androidx.room.withTransaction
import com.example.zd7_moskvina.data.EnrollmentEntity
import com.example.zd7_moskvina.data.Role
import com.example.zd7_moskvina.data.SpecialtyEntity
import com.example.zd7_moskvina.data.StudentEntity
import com.example.zd7_moskvina.data.TeacherEntity
import com.example.zd7_moskvina.data.TeacherSpecialtyEntity
import com.example.zd7_moskvina.data.UniversityEntity
import com.example.zd7_moskvina.data.UniversitySpecialty
import com.example.zd7_moskvina.data.UserEntity
import com.example.zd7_moskvina.data.faviconUrl
import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random

/** Готовая база: заполняется при первом запуске (если таблицы пустые). */
object Seeder {
    private data class Uni(val name: String, val region: String, val domain: String)

    private val universities = listOf(
        Uni("Белорусский государственный университет", "г. Минск", "bsu.by"),
        Uni("Белорусский национальный технический университет", "г. Минск", "bntu.by"),
        Uni("Белорусский государственный университет информатики и радиоэлектроники", "г. Минск", "bsuir.by"),
        Uni("Белорусский государственный экономический университет", "г. Минск", "bseu.by"),
        Uni("Брестский государственный университет имени А. С. Пушкина", "Брестская область", "brsu.by"),
        Uni("Гродненский государственный университет имени Янки Купалы", "Гродненская область", "grsu.by"),
        Uni("Гомельский государственный университет имени Ф. Скорины", "Гомельская область", "gsu.by"),
        Uni("Витебский государственный университет имени П. М. Машерова", "Витебская область", "vsu.by"),
        Uni("Могилёвский государственный университет имени А. А. Кулешова", "Могилёвская область", "msu.by")
    )

    private val specialties = listOf(
        "1-31 03 01" to "Математика",
        "1-31 03 03" to "Прикладная математика",
        "1-40 01 01" to "Программное обеспечение информационных технологий",
        "1-40 05 01" to "Информационные системы и технологии",
        "1-25 01 07" to "Экономика и управление на предприятии",
        "1-24 01 02" to "Правоведение",
        "1-36 01 01" to "Технология машиностроения",
        "1-23 01 04" to "Психология"
    )

    private val maleSurnames = listOf(
        "Иванов", "Петров", "Сидоров", "Козлов", "Новиков", "Морозов", "Волков", "Лебедев",
        "Ковальчук", "Шевченко", "Мельник", "Борисов", "Жуков", "Захаров", "Тихонов", "Романов"
    )
    private val maleNames = listOf("Александр", "Дмитрий", "Максим", "Андрей", "Иван", "Артём", "Никита", "Егор", "Павел", "Кирилл")
    private val femaleNames = listOf("Анна", "Мария", "Екатерина", "Ольга", "Дарья", "Алина", "Виктория", "Полина", "Ксения", "Елена")
    private val malePatr = listOf("Александрович", "Сергеевич", "Игоревич", "Андреевич", "Викторович")
    private val femalePatr = listOf("Александровна", "Сергеевна", "Игоревна", "Андреевна", "Викторовна")

    private fun fio(r: Random): String {
        val surname = maleSurnames[r.nextInt(maleSurnames.size)]
        return if (r.nextBoolean()) {
            "$surname ${maleNames[r.nextInt(maleNames.size)]} ${malePatr[r.nextInt(malePatr.size)]}"
        } else {
            val fs = if (surname.endsWith("ов") || surname.endsWith("ев") || surname.endsWith("ин")) surname + "а" else surname
            "$fs ${femaleNames[r.nextInt(femaleNames.size)]} ${femalePatr[r.nextInt(femalePatr.size)]}"
        }
    }

    private fun birth(r: Random): Long {
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        c.clear()
        c.set(2001 + r.nextInt(8), r.nextInt(12), 1 + r.nextInt(28))
        return c.timeInMillis
    }

    private data class Person(val name: String, val birth: Long, val score: Double)

    suspend fun seed(db: AppDatabase) {
        db.withTransaction {
            val userDao = db.userDao()
            val uniDao = db.universityDao()
            val studentDao = db.studentDao()
            val teacherDao = db.teacherDao()

            if (userDao.count() == 0) {
                userDao.insert(UserEntity(login = "admin", email = "admin@edu.gov.by", password = sha256("Admin123"), role = Role.MINISTRY.name))
                userDao.insert(UserEntity(login = "teacher1", email = "teacher1@edu.by", password = sha256("Teacher123"), role = Role.TEACHER.name))
                userDao.insert(UserEntity(login = "student1", email = "student1@edu.by", password = sha256("Student123"), role = Role.STUDENT.name))
            }

            val specIds = specialties.map { (code, name) -> uniDao.insertSpecialty(SpecialtyEntity(code = code, name = name)) }

            universities.forEachIndexed { i, u ->
                val uid = uniDao.insert(UniversityEntity(name = u.name, region = u.region, photoUrl = faviconUrl(u.domain), website = u.domain))
                val linked = (0 until 5).map { specIds[(i + it) % specIds.size] }
                uniDao.insertLinks(linked.map { UniversitySpecialty(uid, it) })

                val rnd = Random(100 + i)

                // Студенты. В первом вузе 60 человек -> видно ограничение «50 на бюджет».
                val count = if (i == 0) 60 else 12
                val people = (0 until count).map { Person(fio(rnd), birth(rnd), 5.0 + rnd.nextInt(51) / 10.0) }
                val budgetLimit = if (count >= 50) 50 else count * 2 / 3
                people.sortedByDescending { it.score }.forEachIndexed { rank, p ->
                    val sid = studentDao.insert(StudentEntity(fullName = p.name, birthDate = p.birth, certificateScore = p.score, universityId = uid))
                    val specs = if (rnd.nextBoolean()) listOf(linked[rnd.nextInt(linked.size)]) else linked.shuffled(rnd).take(2)
                    val budgetSpec = if (rank < budgetLimit) specs.first() else null
                    studentDao.insertEnrollments(specs.map { EnrollmentEntity(sid, it, it == budgetSpec) })
                }

                // Преподаватели. У первого — нагрузка 1600 ч (> 1440 -> доплата).
                for (t in 0 until 3) {
                    val tid = teacherDao.insert(TeacherEntity(fullName = fio(rnd), universityId = uid))
                    val specs = listOf(linked[t % linked.size], linked[(t + 1) % linked.size])
                    val hours = if (i == 0 && t == 0) listOf(900, 700) else listOf(300 + rnd.nextInt(5) * 100, 200 + rnd.nextInt(5) * 100)
                    teacherDao.insertLoads(specs.mapIndexed { k, s -> TeacherSpecialtyEntity(tid, s, hours[k]) })
                }
            }
        }
    }
}
