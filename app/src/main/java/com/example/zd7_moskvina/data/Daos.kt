package com.example.zd7_moskvina.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

// ---------- Результаты запросов (POJO) ----------

data class StudentRow(
    val id: Long,
    val fullName: String,
    val birthDate: Long,
    val certificateScore: Double,
    val universityId: Long,
    val universityName: String
)

data class EnrollmentRow(
    val studentId: Long,
    val specialtyId: Long,
    val code: String,
    val specialtyName: String,
    val isBudget: Boolean
)

data class SpecialtyStat(
    val specialtyId: Long,
    val code: String,
    val name: String,
    val studentCount: Int
)

data class UniSpecRow(
    val universityId: Long,
    val specialtyId: Long,
    val code: String,
    val name: String
)

data class BudgetCandidate(val id: Long, val score: Double)

data class TeacherRow(
    val id: Long,
    val fullName: String,
    val universityId: Long,
    val universityName: String,
    val totalHours: Int
)

data class TeacherLoadRow(
    val teacherId: Long,
    val specialtyId: Long,
    val specialtyName: String,
    val hours: Int
)

// ---------- DAO ----------

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(u: UserEntity): Long

    @Query("SELECT * FROM users WHERE login = :login LIMIT 1")
    suspend fun byLogin(login: String): UserEntity?

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun byEmail(email: String): UserEntity?

    @Query("SELECT COUNT(*) FROM users")
    suspend fun count(): Int
}

@Dao
interface UniversityDao {
    @Insert
    suspend fun insert(u: UniversityEntity): Long

    @Update
    suspend fun update(u: UniversityEntity)

    @Delete
    suspend fun delete(u: UniversityEntity)

    @Query("SELECT * FROM universities ORDER BY region, name")
    fun observeAll(): Flow<List<UniversityEntity>>

    @Query("SELECT COUNT(*) FROM universities")
    suspend fun count(): Int

    @Query("SELECT * FROM universities WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): UniversityEntity?

    @Query("SELECT * FROM universities WHERE website = :site LIMIT 1")
    suspend fun getByWebsite(site: String): UniversityEntity?

    // --- специальности ---
    @Insert
    suspend fun insertSpecialty(s: SpecialtyEntity): Long

    @Query("SELECT * FROM specialties ORDER BY code")
    fun observeSpecialties(): Flow<List<SpecialtyEntity>>

    @Query("SELECT COUNT(*) FROM specialties WHERE code = :code")
    suspend fun specialtyCodeCount(code: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLinks(links: List<UniversitySpecialty>)

    @Query("DELETE FROM university_specialties WHERE universityId = :uid")
    suspend fun clearLinks(uid: Long)

    @Query("SELECT specialtyId FROM university_specialties WHERE universityId = :uid")
    suspend fun linkedSpecialtyIds(uid: Long): List<Long>

    @Query(
        "SELECT us.universityId AS universityId, s.id AS specialtyId, s.code AS code, s.name AS name " +
            "FROM university_specialties us JOIN specialties s ON s.id = us.specialtyId ORDER BY s.code"
    )
    fun observeUniSpecRows(): Flow<List<UniSpecRow>>

    /** Группировка: сколько студентов на каждой специальности конкретного вуза. */
    @Query(
        "SELECT s.id AS specialtyId, s.code AS code, s.name AS name, COUNT(DISTINCT e.studentId) AS studentCount " +
            "FROM university_specialties us " +
            "JOIN specialties s ON s.id = us.specialtyId " +
            "LEFT JOIN students st ON st.universityId = us.universityId " +
            "LEFT JOIN enrollments e ON e.studentId = st.id AND e.specialtyId = s.id " +
            "WHERE us.universityId = :uid GROUP BY s.id ORDER BY s.code"
    )
    fun observeSpecialtyStats(uid: Long): Flow<List<SpecialtyStat>>
}

@Dao
interface StudentDao {
    @Insert
    suspend fun insert(s: StudentEntity): Long

    @Update
    suspend fun update(s: StudentEntity)

    @Query("DELETE FROM students WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM students")
    suspend fun count(): Int

    @Query(
        "SELECT st.id AS id, st.fullName AS fullName, st.birthDate AS birthDate, " +
            "st.certificateScore AS certificateScore, st.universityId AS universityId, u.name AS universityName " +
            "FROM students st JOIN universities u ON u.id = st.universityId ORDER BY st.fullName"
    )
    fun observeRows(): Flow<List<StudentRow>>

    @Query(
        "SELECT e.studentId AS studentId, e.specialtyId AS specialtyId, s.code AS code, " +
            "s.name AS specialtyName, e.isBudget AS isBudget " +
            "FROM enrollments e JOIN specialties s ON s.id = e.specialtyId ORDER BY s.code"
    )
    fun observeEnrollments(): Flow<List<EnrollmentRow>>

    @Insert
    suspend fun insertEnrollments(list: List<EnrollmentEntity>)

    @Query("DELETE FROM enrollments WHERE studentId = :id")
    suspend fun clearEnrollments(id: Long)

    @Query(
        "SELECT COUNT(*) FROM enrollments e JOIN students st ON st.id = e.studentId " +
            "WHERE e.isBudget = 1 AND st.universityId = :uid AND st.id != :excludeId"
    )
    suspend fun budgetCount(uid: Long, excludeId: Long): Int

    @Query(
        "SELECT COUNT(*) FROM enrollments e JOIN students st ON st.id = e.studentId " +
            "WHERE e.isBudget = 1 AND st.universityId = :uid"
    )
    fun observeBudgetCount(uid: Long): Flow<Int>

    @Query(
        "SELECT st.id AS id, st.certificateScore AS score FROM enrollments e " +
            "JOIN students st ON st.id = e.studentId " +
            "WHERE e.isBudget = 1 AND st.universityId = :uid AND st.id != :excludeId " +
            "ORDER BY st.certificateScore ASC LIMIT 1"
    )
    suspend fun lowestBudget(uid: Long, excludeId: Long): BudgetCandidate?

    @Query("UPDATE enrollments SET isBudget = 0 WHERE studentId = :id")
    suspend fun revokeBudget(id: Long)

    @Query(
        "DELETE FROM enrollments WHERE specialtyId IN (:ids) AND " +
            "studentId IN (SELECT id FROM students WHERE universityId = :uid)"
    )
    suspend fun deleteEnrollmentsForSpecialties(uid: Long, ids: List<Long>)
}

@Dao
interface TeacherDao {
    @Insert
    suspend fun insert(t: TeacherEntity): Long

    @Update
    suspend fun update(t: TeacherEntity)

    @Query("DELETE FROM teachers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query(
        "SELECT t.id AS id, t.fullName AS fullName, t.universityId AS universityId, u.name AS universityName, " +
            "COALESCE(SUM(ts.hours), 0) AS totalHours " +
            "FROM teachers t JOIN universities u ON u.id = t.universityId " +
            "LEFT JOIN teacher_specialties ts ON ts.teacherId = t.id " +
            "GROUP BY t.id ORDER BY t.fullName"
    )
    fun observeRows(): Flow<List<TeacherRow>>

    @Query(
        "SELECT ts.teacherId AS teacherId, ts.specialtyId AS specialtyId, s.name AS specialtyName, ts.hours AS hours " +
            "FROM teacher_specialties ts JOIN specialties s ON s.id = ts.specialtyId ORDER BY s.code"
    )
    fun observeLoads(): Flow<List<TeacherLoadRow>>

    @Insert
    suspend fun insertLoads(list: List<TeacherSpecialtyEntity>)

    @Query("DELETE FROM teacher_specialties WHERE teacherId = :id")
    suspend fun clearLoads(id: Long)

    @Query(
        "DELETE FROM teacher_specialties WHERE specialtyId IN (:ids) AND " +
            "teacherId IN (SELECT id FROM teachers WHERE universityId = :uid)"
    )
    suspend fun deleteLoadsForSpecialties(uid: Long, ids: List<Long>)
}
