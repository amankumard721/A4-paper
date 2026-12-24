package com.a4sizepaper.typing.texttopdf

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.a4sizepaper.typing.texttopdf.data.LekhakDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@HiltAndroidApp
class LekhakApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // PDF tools can run before any reader is opened; without this the font and glyph
        // tables fail to load once and stay broken for the rest of the process.
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(this)
    }
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): LekhakDatabase =
        Room.databaseBuilder(context, LekhakDatabase::class.java, "lekhak.db").build()
}
