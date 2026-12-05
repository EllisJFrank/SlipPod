package com.ellisjfrank.slippod.data

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.ellisjfrank.slippod.CHANNEL_ID
import com.ellisjfrank.slippod.MainActivity
import com.ellisjfrank.slippod.R
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.sql.ResultSetMetaData
import java.util.concurrent.TimeUnit
import kotlin.jvm.java

const val NOTIFICATION_ID = 1

@HiltWorker
class BackgroundDownloader @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    val podcastsRepository: PodcastsRepository,
): CoroutineWorker(appContext, workerParams) {
    val logTag = this::class.simpleName!!

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return ForegroundInfo(
            NOTIFICATION_ID, createNotification()
        )
    }

    private fun createNotification(): Notification {
        // Create an explicit intent for an Activity in your app.
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent: PendingIntent =
            PendingIntent.getActivity(applicationContext, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("SlipPod")
            .setContentText("Downloading podcasts in background")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(false)
            .build()

        return notification
    }

    override suspend fun doWork(): Result {
        setForeground(getForegroundInfo())


        return withContext(Dispatchers.IO) {
            Log.d(this::class.simpleName, "Running background downloader on IO thread")

            val subscribedPodcasts = podcastsRepository.getSubscribedPodcasts()

            // TODO: make this a user settable setting in AppSettings
            val episodesToDownload = 10

            try {
                for (podcast in subscribedPodcasts.values) {
                    Log.d(this::class.simpleName, "Downloading episodes for: ${podcast.rssChannel.title}")

                    for (episodeIndex in podcast.rssChannel.items.indices) {
                        if (episodeIndex > episodesToDownload) {
                            break
                        }

                        val episodeState = podcast.getEpisodeState(episodeIndex).firstOrNull()
                            ?: error("could not get episode state")

                        if (episodeState.downloadState == EpisodeDownloadState.NOT_DOWNLOADED) {
                            podcast.downloadEpisode(episodeIndex)
                        }
                    }
                }

                Result.success()
            } catch(e: Exception) {
                Log.e(this::class.simpleName, "could not execute background download: $e")
                Result.failure()
            }
        }
    }

    companion object {
        fun startBackgroundDownloader(context: Context) {
            Log.d("BackgroundDownloader", "starting background downloader (if not already running)")
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    BackgroundDownloader::class.qualifiedName!!,
                    ExistingPeriodicWorkPolicy.KEEP,
                    backgroundDownloaderWork
                )
        }

        fun stopBackgroundDownloader(context: Context) {
            Log.d("BackgroundDownloader", "stopping background downloader")
            WorkManager.getInstance(context)
                .cancelUniqueWork(BackgroundDownloader::class.qualifiedName!!)
        }
    }
}

val constraints = Constraints.Builder()
    .setRequiredNetworkType(NetworkType.UNMETERED)
    .setRequiresBatteryNotLow(true)
    .setRequiresStorageNotLow(true)
    .build()

val backgroundDownloaderWork = PeriodicWorkRequestBuilder<BackgroundDownloader>(
    24, TimeUnit.HOURS
).setConstraints(constraints).build()