package com.ellisjfrank.slippod.player

import android.content.Intent
import android.content.ServiceConnection
import android.util.Log
import androidx.annotation.OptIn
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.listenTo
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import com.ellisjfrank.slippod.data.RecentlyPlayedItem
import com.ellisjfrank.slippod.data.RecentlyPlayedRepository
import com.ellisjfrank.slippod.data.RecentlyPlayedViewModel
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.Executor

@AndroidEntryPoint
class AudioPlayerService: MediaSessionService() {
    var mediaSession: MediaSession? = null
    var positionSavingJob: Job? = null

    @Inject lateinit var recentlyPlayedRepository: RecentlyPlayedRepository

    override fun onCreate() {
        super.onCreate()

        val player = ExoPlayer.Builder(this).build()
        mediaSession = MediaSession.Builder(this, player).build()

        // TODO: fix the spaghetti
        // This launches a coroutine that listens to player events
        // If the media session has started playing, it launches the position saving job,
        // Otherwise, it cancels it
        CoroutineScope(Dispatchers.Main).launch {
            mediaSession?.player?.listenTo(Player.EVENT_IS_PLAYING_CHANGED) {
                Log.d(this::class.simpleName, "Listener received playback state changed event")
                if (mediaSession?.player?.isPlaying ?: false) {
                    Log.d(this::class.simpleName, "Starting/restarting position saving job")
                    positionSavingJob?.cancel()
                    positionSavingJob = CoroutineScope(Dispatchers.Main).launch {
                        positionSavingJob()
                    }
                    Log.d(this::class.simpleName, "Launched position saving job")
                } else {
                    Log.d(this::class.simpleName, "Cancelling position saving job")
                    positionSavingJob?.cancel()
                }
            }
        }
    }

    suspend fun positionSavingJob() = coroutineScope {
        while(true) {
            delay(10000)
            saveCurrentItemToRecentlyPlayed()
            ensureActive()
        }
    }

    override fun onDestroy() {
        mediaSession?.player?.release()
        mediaSession?.release()

        mediaSession = null

        super.onDestroy()
    }

    fun saveCurrentItemToRecentlyPlayed() {
        val uri = mediaSession?.player?.currentMediaItem?.mediaId ?: return
        val name = mediaSession?.player?.mediaMetadata?.title?.toString() ?: return
        val currentPosition = mediaSession?.player?.currentPosition ?: return

        Log.d("AudioPlayerService", "saving current item to recently listened")

        CoroutineScope(Dispatchers.IO).launch {
            try {
                recentlyPlayedRepository.addItem(uri, name, currentPosition)
            } catch (e: Exception) {
                Log.e("AudioPlayerService", "failed to save recently played item: $e")
            }
        }
    }

    override fun onGetSession(controllerInfo: androidx.media3.session.MediaSession.ControllerInfo): androidx.media3.session.MediaSession? {
        return mediaSession
    }
}