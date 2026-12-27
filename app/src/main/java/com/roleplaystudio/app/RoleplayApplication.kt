package com.roleplaystudio.app

import android.app.Application
import com.roleplaystudio.app.data.I18n

class RoleplayApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        I18n.init(this)
    }
}
