package com.example

import android.app.Application
import com.example.crash.AppCrashHandler

class CayTriThucApplication : Application() {
    override fun onCreate() {
        AppCrashHandler.install(this)
        super.onCreate()
    }
}
