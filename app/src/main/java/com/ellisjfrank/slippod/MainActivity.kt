package com.ellisjfrank.slippod

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.hilt.work.HiltWorkerFactory
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.work.Configuration
import com.ellisjfrank.slippod.data.AppSettingsRepository
import com.ellisjfrank.slippod.data.BackgroundDownloader
import com.ellisjfrank.slippod.data.SlipMediaControllerRepo
import com.ellisjfrank.slippod.player.AudioPlayerService
import com.ellisjfrank.slippod.player.SleepTimer
import com.ellisjfrank.slippod.ui.AddPodcast
import com.ellisjfrank.slippod.ui.AddPodcastScreen
import com.ellisjfrank.slippod.ui.AddViaRssUrl
import com.ellisjfrank.slippod.ui.AddViaRssUrlScreen
import com.ellisjfrank.slippod.ui.ClearStorage
import com.ellisjfrank.slippod.ui.ClearStorageLoading
import com.ellisjfrank.slippod.ui.ClearStorageLoadingScreen
import com.ellisjfrank.slippod.ui.ClearStorageScreen
import com.ellisjfrank.slippod.ui.Description
import com.ellisjfrank.slippod.ui.DescriptionScreen
import com.ellisjfrank.slippod.ui.Episode
import com.ellisjfrank.slippod.ui.EpisodeScreen
import com.ellisjfrank.slippod.ui.Episodes
import com.ellisjfrank.slippod.ui.EpisodesScreen
import com.ellisjfrank.slippod.ui.Home
import com.ellisjfrank.slippod.ui.HomeScreen
import com.ellisjfrank.slippod.ui.MoveStorage
import com.ellisjfrank.slippod.ui.MoveStorageScreen
import com.ellisjfrank.slippod.ui.MovingStorage
import com.ellisjfrank.slippod.ui.MovingStorageScreen
import com.ellisjfrank.slippod.ui.NowPlaying
import com.ellisjfrank.slippod.ui.NowPlayingScreen
import com.ellisjfrank.slippod.ui.PickStorage
import com.ellisjfrank.slippod.ui.PickStorageScreen
import com.ellisjfrank.slippod.ui.Podcast
import com.ellisjfrank.slippod.ui.PodcastScreen
import com.ellisjfrank.slippod.ui.ReallyUnsubscribe
import com.ellisjfrank.slippod.ui.ReallyUnsubscribeScreen
import com.ellisjfrank.slippod.ui.RecentlyPlayed
import com.ellisjfrank.slippod.ui.RecentlyPlayedScreen
import com.ellisjfrank.slippod.ui.SearchForPodcast
import com.ellisjfrank.slippod.ui.SearchForPodcastScreen
import com.ellisjfrank.slippod.ui.Settings
import com.ellisjfrank.slippod.ui.SettingsScreen
import com.ellisjfrank.slippod.ui.SleepTimer
import com.ellisjfrank.slippod.ui.SleepTimerScreen
import com.ellisjfrank.slippod.ui.Storage
import com.ellisjfrank.slippod.ui.StorageScreen
import com.ellisjfrank.slippod.ui.Subscriptions
import com.ellisjfrank.slippod.ui.SubscriptionsScreen
import com.ellisjfrank.slippod.ui.theme.SlipPodTheme
import com.google.common.util.concurrent.MoreExecutors
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class SlipPod: Application(), Configuration.Provider {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface HiltWorkerFactoryEntryPoint {
        fun workerFactory(): HiltWorkerFactory
    }

    override val workManagerConfiguration: Configuration =
        Configuration.Builder()
            .setWorkerFactory(EntryPoints.get(this, HiltWorkerFactoryEntryPoint::class.java).workerFactory())
            .build()
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var slipMediaControllerRepo: SlipMediaControllerRepo
    @Inject lateinit var appSettingsRepository: AppSettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val context: Context = this

        createNotificationChannel()

        CoroutineScope(Dispatchers.IO).launch {
            startBackgroundDownloaderIfSet()
        }

        setContent {
            SlipPodTheme {
                val backStack = rememberNavBackStack(HomeScreen)

                NavDisplay(
                    backStack = backStack,
                    onBack = { backStack.removeLastOrNull() },
                    entryProvider = entryProvider {
                        entry<HomeScreen> { Home(backStack) }
                        entry<SubscriptionsScreen> { Subscriptions(backStack) }
                        entry<AddPodcastScreen> { AddPodcast(backStack) }
                        entry<PodcastScreen> { key ->
                            Podcast(key.podcastUrl, backStack)
                        }
                        entry<EpisodeScreen> { key ->
                            Episode(key.podcastUrl, key.episodeIndex, context)
                        }
                        entry<NowPlayingScreen> { NowPlaying() }
                        entry<SettingsScreen> { Settings(backStack) }
                        entry<PickStorageScreen> { PickStorage(backStack, context) }
                        entry<MoveStorageScreen> { key ->
                            MoveStorage(backStack, key.newDir)
                        }
                        entry<MovingStorageScreen> { key ->
                            MovingStorage(backStack, key.filesCopiedFlow)
                        }
                        entry<StorageScreen> { Storage(backStack) }
                        entry<ClearStorageScreen> { ClearStorage(backStack) }
                        entry<ClearStorageLoadingScreen> { key ->
                            ClearStorageLoading(backStack, key.deleteAllFilesProgress)
                        }
                        entry<SearchForPodcastScreen> { SearchForPodcast() }
                        entry<ReallyUnsubscribeScreen> { key ->
                            ReallyUnsubscribe(key.podcastUrl, backStack, context)
                        }
                        entry<DescriptionScreen> { key ->
                            Description(key.podcastUrl)
                        }
                        entry<SleepTimerScreen> { SleepTimer() }
                        entry<RecentlyPlayedScreen> { RecentlyPlayed() }
                        entry<AddViaRssUrlScreen> { AddViaRssUrl() }
                        entry<EpisodesScreen> { key ->
                            Episodes(key.podcastUrl, backStack)
                        }
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()

        // Create Media Session
        val sessionToken =
            SessionToken(this, ComponentName(this, AudioPlayerService::class.java))

        val controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture.addListener(
            {
                // MediaController is available here with controllerFuture.get()
                val mediaController = controllerFuture.get()
                slipMediaControllerRepo.setMediaController(mediaController!!)
                SleepTimer.mediaController = mediaController
            },
            MoreExecutors.directExecutor(),
        )
    }

    override fun onStop() {
        slipMediaControllerRepo.shutdown()

        super.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    fun createNotificationChannel() {
        val name = "SlipPod"
        val descriptionText = "SlipPod Notification"
        val importance = NotificationManager.IMPORTANCE_DEFAULT
        val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
            description = descriptionText
        }

        val notificationManager: NotificationManager =
            this.getSystemService(NotificationManager::class.java) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    suspend fun startBackgroundDownloaderIfSet() {
        val settings = appSettingsRepository.appSettingsFlow().firstOrNull()
            ?: throw IllegalStateException("could not get app settings")

        if (settings.downloadInBackground) {
            BackgroundDownloader.startBackgroundDownloader(this)
        }
    }
}

const val CHANNEL_ID = "slippodNotificationChannel"