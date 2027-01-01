package com.kindafox.app

import android.app.Application
import com.kindafox.app.data.RuntimeLog

class KindaFoxApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        RuntimeLog.init(this)
        RuntimeLog.log("app", "KindaFox started")
    }
}
