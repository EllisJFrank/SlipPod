package com.ellisjfrank.slippod.data

import android.util.Log
import androidx.concurrent.futures.await
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Operation
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import jakarta.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class BackgroundDownloaderTest {
    @Test
    fun canStartBackgroundService() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext

        val request = OneTimeWorkRequestBuilder<BackgroundDownloader>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()

        val result = WorkManager.getInstance(appContext)
            .enqueue(request)
            .result
            .get()

        assertEquals(Operation.SUCCESS, result)
    }

}