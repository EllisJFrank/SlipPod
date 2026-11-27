package com.EllisFrank.slippod

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.EllisFrank.slippod.player.AudioPlayerService
import com.EllisFrank.slippod.ui.AddPodcast
import com.EllisFrank.slippod.ui.AddPodcastScreen
import com.EllisFrank.slippod.ui.Episode
import com.EllisFrank.slippod.ui.EpisodeScreen
import com.EllisFrank.slippod.ui.Home
import com.EllisFrank.slippod.ui.HomeScreen
import com.EllisFrank.slippod.ui.NowPlaying
import com.EllisFrank.slippod.ui.NowPlayingScreen
import com.EllisFrank.slippod.ui.Podcast
import com.EllisFrank.slippod.ui.PodcastScreen
import com.EllisFrank.slippod.ui.Subscriptions
import com.EllisFrank.slippod.ui.SubscriptionsScreen
import com.EllisFrank.slippod.ui.theme.SlipPodTheme
import com.google.common.util.concurrent.MoreExecutors


const val CHANNEL_ID = "channel_id"
const val CHANNEL_NAME = "channel_name"

class MainActivity : ComponentActivity() {
    private var mediaController: MediaController? = null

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
                        entry<AddPodcastScreen> { AddPodcast(backStack, context) }
                        entry<PodcastScreen> { key ->
                            Podcast(key.podcastUrl, backStack)
                        }
                        entry<EpisodeScreen> { key ->
                            Episode(key.podcastUrl, key.episodeIndex, mediaController, context)
                        }
                        entry<NowPlayingScreen> { NowPlaying(context, mediaController) }
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val sessionToken =
            SessionToken(this, ComponentName(this, AudioPlayerService::class.java))

        val controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture.addListener(
            {
                // MediaController is available here with controllerFuture.get()
                mediaController = controllerFuture.get()
            },
            MoreExecutors.directExecutor(),
        )
    }
}