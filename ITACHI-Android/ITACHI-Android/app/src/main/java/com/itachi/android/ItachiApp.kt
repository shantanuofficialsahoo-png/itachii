package com.itachi.android

import android.app.Application
import com.itachi.android.service.ItachiKernel

class ItachiApp : Application() {
    lateinit var kernel: ItachiKernel
        private set

    override fun onCreate() {
        super.onCreate()
        kernel = ItachiKernel(this)
    }
}
