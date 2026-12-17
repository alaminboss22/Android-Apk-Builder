package com.example.di

import android.content.Context
import com.example.data.local.MatrixDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.GeminiAiRouter
import com.example.data.remote.OpenAiCompatibleClient
import com.example.data.repository.MatrixRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val database: MatrixDatabase by lazy {
        MatrixDatabase.getInstance(appContext)
    }

    val preferencesRepository: PreferencesRepository by lazy {
        PreferencesRepository(appContext)
    }

    private val geminiRouter: GeminiAiRouter by lazy {
        GeminiAiRouter()
    }

    private val openAiClient: OpenAiCompatibleClient by lazy {
        OpenAiCompatibleClient()
    }

    val firestoreRepository: FirestoreRepository by lazy {
        FirestoreRepository(appContext)
    }

    val matrixRepository: MatrixRepository by lazy {
        MatrixRepository(
            context = appContext,
            conversationDao = database.conversationDao(),
            providerConfigDao = database.providerConfigDao(),
            usageLogDao = database.usageLogDao(),
            geminiRouter = geminiRouter,
            openAiClient = openAiClient,
            firestoreRepository = firestoreRepository
        )
    }
}
