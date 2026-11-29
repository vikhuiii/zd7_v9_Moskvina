package com.example.zd7_moskvina.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserEntity::class,
        UniversityEntity::class,
        SpecialtyEntity::class,
        UniversitySpecialty::class,
        StudentEntity::class,
        EnrollmentEntity::class,
        TeacherEntity::class,
        TeacherSpecialtyEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun universityDao(): UniversityDao
    abstract fun studentDao(): StudentDao
    abstract fun teacherDao(): TeacherDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "universities.db").build()
    }
}