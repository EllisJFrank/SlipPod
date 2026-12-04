package com.ellisjfrank.slippod

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.ellisjfrank.slippod.data.SlipMediaControllerRepo
import com.ellisjfrank.slippod.player.SleepTimer
import com.ellisjfrank.slippod.player.AudioPlayerService
import com.ellisjfrank.slippod.ui.AddPodcast
import com.ellisjfrank.slippod.ui.AddPodcastScreen
import com.ellisjfrank.slippod.ui.ClearStorage
import com.ellisjfrank.slippod.ui.ClearStorageLoading
import com.ellisjfrank.slippod.ui.ClearStorageLoadingScreen
import com.ellisjfrank.slippod.ui.ClearStorageScreen
import com.ellisjfrank.slippod.ui.Description
import com.ellisjfrank.slippod.ui.DescriptionScreen
import com.ellisjfrank.slippod.ui.Episode
import com.ellisjfrank.slippod.ui.EpisodeScreen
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
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class SlipPod: Application() {

}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var slipMediaControllerRepo: SlipMediaControllerRepo

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val context: Context = this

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
                        entry<SleepTimerScreen> { SleepTimer(context) }
                        entry<RecentlyPlayedScreen> { RecentlyPlayed() }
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

    override fun onDestroy() {
        slipMediaControllerRepo.shutdown()

        super.onDestroy()
    }
}