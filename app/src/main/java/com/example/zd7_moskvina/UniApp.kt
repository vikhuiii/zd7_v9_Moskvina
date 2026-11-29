package com.example.zd7_moskvina

import android.app.Application
import com.example.zd7_moskvina.data.ApiFactory
import com.example.zd7_moskvina.data.AppDatabase
import com.example.zd7_moskvina.data.Prefs
import com.example.zd7_moskvina.data.Repository


class UniApp : Application() {
    lateinit var repository: Repository
        private set
    lateinit var prefs: Prefs
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        repository = Repository(AppDatabase.build(this), ApiFactory.api)
    }
}