package com.khaleejilens.di

import android.content.Context
import androidx.room.Room
import com.khaleejilens.data.db.KhaleejiDatabase
import com.khaleejilens.data.db.CorrectionDao
import com.khaleejilens.data.db.HistoryDao
import com.khaleejilens.data.db.WordDao
import com.khaleejilens.data.provider.HttpProviders
import com.khaleejilens.data.provider.ProviderRegistry
import com.khaleejilens.data.settings.KeyVault
import com.khaleejilens.ocr.OcrEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): KhaleejiDatabase =
        Room.databaseBuilder(context, KhaleejiDatabase::class.java, KhaleejiDatabase.NAME)
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun correctionDao(db: KhaleejiDatabase): CorrectionDao = db.correctionDao()

    @Provides
    fun wordDao(db: KhaleejiDatabase): WordDao = db.wordDao()

    @Provides
    fun historyDao(db: KhaleejiDatabase): HistoryDao = db.historyDao()

    @Provides
    @Singleton
    fun keyVault(): KeyVault = KeyVault()

    @Provides
    @Singleton
    fun httpClient(): OkHttpClient = HttpProviders.defaultClient()

    @Provides
    @Singleton
    fun httpProviders(client: OkHttpClient): HttpProviders = HttpProviders(client)

    @Provides
    @Singleton
    fun providerRegistry(providers: HttpProviders): ProviderRegistry = ProviderRegistry(providers)

    @Provides
    @Singleton
    fun ocrEngine(): OcrEngine = OcrEngine()
}
