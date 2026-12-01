package com.EllisFrank.slippod

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.datastore.core.DataStore
import androidx.datastore.dataStore
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.EllisFrank.slippod.data.AppDatabase
import com.EllisFrank.slippod.data.AppSettingsRepository
import com.EllisFrank.slippod.data.AppSettingsViewModel
import com.EllisFrank.slippod.data.FileStorageDataSource
import com.EllisFrank.slippod.data.FileStorageRepository
import com.EllisFrank.slippod.data.FileStorageViewModel
import com.EllisFrank.slippod.data.PodcastManager
import com.EllisFrank.slippod.player.SleepTimer
import com.EllisFrank.slippod.player.AudioPlayerService
import com.EllisFrank.slippod.ui.AddPodcast
import com.EllisFrank.slippod.ui.AddPodcastScreen
import com.EllisFrank.slippod.ui.ClearStorage
import com.EllisFrank.slippod.ui.ClearStorageLoading
import com.EllisFrank.slippod.ui.ClearStorageLoadingScreen
import com.EllisFrank.slippod.ui.ClearStorageScreen
import com.EllisFrank.slippod.ui.Description
import com.EllisFrank.slippod.ui.DescriptionScreen
import com.EllisFrank.slippod.ui.Episode
import com.EllisFrank.slippod.ui.EpisodeScreen
import com.EllisFrank.slippod.ui.Home
import com.EllisFrank.slippod.ui.HomeScreen
import com.EllisFrank.slippod.ui.MoveStorage
import com.EllisFrank.slippod.ui.MoveStorageScreen
import com.EllisFrank.slippod.ui.MovingStorage
import com.EllisFrank.slippod.ui.MovingStorageScreen
import com.EllisFrank.slippod.ui.NowPlaying
import com.EllisFrank.slippod.ui.NowPlayingScreen
import com.EllisFrank.slippod.ui.PickStorage
import com.EllisFrank.slippod.ui.PickStorageScreen
import com.EllisFrank.slippod.ui.Podcast
import com.EllisFrank.slippod.ui.PodcastScreen
import com.EllisFrank.slippod.ui.ReallyUnsubscribe
import com.EllisFrank.slippod.ui.ReallyUnsubscribeScreen
import com.EllisFrank.slippod.ui.SearchForPodcast
import com.EllisFrank.slippod.ui.SearchForPodcastScreen
import com.EllisFrank.slippod.ui.Settings
import com.EllisFrank.slippod.ui.SettingsScreen
import com.EllisFrank.slippod.ui.SleepTimer
import com.EllisFrank.slippod.ui.SleepTimerScreen
import com.EllisFrank.slippod.ui.Storage
import com.EllisFrank.slippod.ui.StorageScreen
import com.EllisFrank.slippod.ui.Subscriptions
import com.EllisFrank.slippod.ui.SubscriptionsScreen
import com.EllisFrank.slippod.ui.theme.SlipPodTheme
import com.google.common.util.concurrent.MoreExecutors
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking


const val CHANNEL_ID = "channel_id"
const val CHANNEL_NAME = "channel_name"

@HiltAndroidApp
class SlipPod: Application() {

}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var mediaController: MediaController? = null

//    private val appSettingsViewModel: AppSettingsViewModel by viewModels()
    private val fileStorageViewModel: FileStorageViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val context: Context = this

        val db =
            Room.databaseBuilder<AppDatabase>(context, "appDatabase")
                .setDriver(AndroidSQLiteDriver())
                .build()

        // App settings and the podcast manager needs to be fully initialized before the UI can be used
        runBlocking {
            PodcastManager.initializePodcastManager(db.podcastsDao())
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
                        entry<AddPodcastScreen> { AddPodcast(backStack, context) }
                        entry<PodcastScreen> { key ->
                            Podcast(key.podcastUrl, backStack, context)
                        }
                        entry<EpisodeScreen> { key ->
                            Episode(key.podcastUrl, key.episodeIndex, mediaController, context)
                        }
                        entry<NowPlayingScreen> { NowPlaying(mediaController) }
                        entry<SettingsScreen> { Settings(backStack) }
                        entry<PickStorageScreen> { PickStorage(backStack, context) }
                        entry<MoveStorageScreen> { key ->
                            MoveStorage(backStack, key.newDir)
                        }
                        entry<MovingStorageScreen> { key ->
                            MovingStorage(backStack, key.filesCopiedFlow, key.totalFiles)
                        }
                        entry<StorageScreen> { Storage(backStack) }
                        entry<ClearStorageScreen> { ClearStorage(backStack, fileStorageViewModel) }
                        entry<ClearStorageLoadingScreen> { key ->
                            ClearStorageLoading(backStack, key.filesDeletedFlow, key.totalFiles)
                        }
                        entry<SearchForPodcastScreen> { SearchForPodcast(backStack, context) }
                        entry<ReallyUnsubscribeScreen> { key ->
                            ReallyUnsubscribe(key.podcastUrl, backStack, context)
                        }
                        entry<DescriptionScreen> { key ->
                            Description(key.podcast)
                        }
                        entry<SleepTimerScreen> { SleepTimer(context) }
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
                mediaController = controllerFuture.get()
                SleepTimer.mediaController = mediaController
            },
            MoreExecutors.directExecutor(),
        )
    }

    override fun onStop() {
        runBlocking {
            PodcastManager.saveToDatabase()
            fileStorageViewModel.onStop()
        }

        super.onStop()
    }
}