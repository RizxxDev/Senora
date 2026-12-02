package com.sonara.music

import android.app.Application
import com.sonara.music.data.provider.NewPipeBootstrap
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import javax.inject.Inject

@HiltAndroidApp
class SonaraApplication : Application() {

    @Inject
    lateinit var okHttpClient: OkHttpClient

    override fun onCreate() {
        super.onCreate()
        NewPipeBootstrap.init(okHttpClient)
    }
}
