package com.example.zd7_moskvina.data

import android.content.Context

data class Session(val login: String, val role: Role)

/** Shared Preferences: хранит, кто вошёл и в каком режиме. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    fun save(s: Session) {
        sp.edit().putString("login", s.login).putString("role", s.role.name).apply()
    }

    fun load(): Session? {
        val login = sp.getString("login", null) ?: return null
        val role = sp.getString("role", null)?.let { r -> Role.entries.firstOrNull { it.name == r } } ?: return null
        return Session(login, role)
    }

    fun clear() {
        sp.edit().clear().apply()
    }
}
