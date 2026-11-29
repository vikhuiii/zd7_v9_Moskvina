package com.example.zd7_moskvina.data

import android.util.Patterns
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

val REGIONS = listOf(
    "г. Минск", "Брестская область", "Витебская область", "Гомельская область",
    "Гродненская область", "Минская область", "Могилёвская область"
)

fun sha256(s: String): String =
    MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

object Validators {
    private val LOGIN = Regex("^[A-Za-z0-9_]{3,20}$")
    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

    const val MIN_AGE = 15
    const val MAX_AGE = 60

    fun login(v: String): String? =
        if (LOGIN.matches(v)) null else "Логин: 3–20 символов, латиница, цифры, «_»"

    fun email(v: String): String? =
        if (Patterns.EMAIL_ADDRESS.matcher(v).matches()) null else "Некорректная почта"

    fun password(v: String): String? = when {
        v.length < 6 -> "Пароль: минимум 6 символов"
        v.none { it.isLetter() } || v.none { it.isDigit() } -> "Пароль должен содержать буквы и цифры"
        else -> null
    }

    fun fullName(v: String): String? =
        if (v.trim().split(Regex("\\s+")).size >= 2) null else "Введите ФИО (фамилия и имя)"

    // ---- даты (ограничение для DatePicker: возраст 15..60 лет) ----
    private fun shiftedYears(years: Int): Long {
        val c = Calendar.getInstance(UTC)
        c.add(Calendar.YEAR, years)
        return c.timeInMillis
    }

    fun maxBirthMs(): Long = shiftedYears(-MIN_AGE)
    fun minBirthMs(): Long = shiftedYears(-MAX_AGE)
    fun defaultBirthMs(): Long = shiftedYears(-20)

    fun birthYearRange(): IntRange {
        val c = Calendar.getInstance(UTC)
        c.timeInMillis = minBirthMs()
        val from = c.get(Calendar.YEAR)
        c.timeInMillis = maxBirthMs()
        return from..c.get(Calendar.YEAR)
    }

    fun birthDateError(ms: Long): String? =
        if (ms in minBirthMs()..maxBirthMs()) null
        else "Дата рождения: возраст от $MIN_AGE до $MAX_AGE лет"

    fun formatDate(ms: Long): String =
        SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply { timeZone = UTC }.format(Date(ms))
}
