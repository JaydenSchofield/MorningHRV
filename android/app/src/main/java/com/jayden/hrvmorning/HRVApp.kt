package com.jayden.hrvmorning

import android.app.Application
import com.jayden.hrvmorning.data.db.HRVDatabase

class HRVApp : Application() {

    // Lazy initialization of database
    val database: HRVDatabase by lazy {
        HRVDatabase.getDatabase(this)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: HRVApp
            private set
    }
}
