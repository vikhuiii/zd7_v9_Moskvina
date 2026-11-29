package com.example.zd7_moskvina.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey


enum class Role(val title: String) {
    MINISTRY("Министерство"),
    TEACHER("Преподаватель"),
    STUDENT("Студент");

    val canEditUniversities: Boolean get() = this == MINISTRY
    val canEditStudents: Boolean get() = this == MINISTRY || this == TEACHER
    val canEditTeachers: Boolean get() = this == MINISTRY
}

@Entity(
    tableName = "users",
    indices = [Index(value = ["login"], unique = true), Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val login: String,
    val email: String,
    val password: String, // SHA-256
    val role: String
)

/** Номер колледжа/вуза — первичный ключ, при добавлении растёт на 1 (autoGenerate). */
@Entity(tableName = "universities")
data class UniversityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val region: String,
    val photoUrl: String?,
    val website: String?
)

/** Специальность: номер (code) + название. */
@Entity(tableName = "specialties")
data class SpecialtyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val name: String
)

/** Какие специальности есть в вузе (многие-ко-многим). */
@Entity(
    tableName = "university_specialties",
    primaryKeys = ["universityId", "specialtyId"],
    foreignKeys = [
        ForeignKey(UniversityEntity::class, ["id"], ["universityId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(SpecialtyEntity::class, ["id"], ["specialtyId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("specialtyId")]
)
data class UniversitySpecialty(
    val universityId: Long,
    val specialtyId: Long
)

@Entity(
    tableName = "students",
    foreignKeys = [ForeignKey(UniversityEntity::class, ["id"], ["universityId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("universityId")]
)
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val birthDate: Long, // epoch millis (UTC, полночь)
    val certificateScore: Double,
    val universityId: Long
)

/**
 * Студент ↔ специальность. isBudget = бюджет / внебюджет.
 * Один студент может учиться на нескольких специальностях, но бюджет — только на одной
 * (контролируется в Repository.saveStudent).
 */
@Entity(
    tableName = "enrollments",
    primaryKeys = ["studentId", "specialtyId"],
    foreignKeys = [
        ForeignKey(StudentEntity::class, ["id"], ["studentId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(SpecialtyEntity::class, ["id"], ["specialtyId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("specialtyId")]
)
data class EnrollmentEntity(
    val studentId: Long,
    val specialtyId: Long,
    val isBudget: Boolean
)

@Entity(
    tableName = "teachers",
    foreignKeys = [ForeignKey(UniversityEntity::class, ["id"], ["universityId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("universityId")]
)
data class TeacherEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val universityId: Long
)

/** Преподаватель ↔ специальность + часы в год. */
@Entity(
    tableName = "teacher_specialties",
    primaryKeys = ["teacherId", "specialtyId"],
    foreignKeys = [
        ForeignKey(TeacherEntity::class, ["id"], ["teacherId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(SpecialtyEntity::class, ["id"], ["specialtyId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("specialtyId")]
)
data class TeacherSpecialtyEntity(
    val teacherId: Long,
    val specialtyId: Long,
    val hours: Int
)
