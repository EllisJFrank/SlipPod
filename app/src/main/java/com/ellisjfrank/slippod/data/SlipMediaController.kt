package com.ellisjfrank.slippod.data

import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.listenTo
import androidx.media3.session.MediaController
import com.ellisjfrank.slippod.ui.UiNotifier
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.net.UnknownHostException
import javax.inject.Inject

// Wrapper around MediaController to add additional features
@Singleton
class SlipMediaControllerRepo @Inject constructor(
    val recentlyPlayedRepository: RecentlyPlayedRepository,
    val uiNotifier: UiNotifier,
) {
    private var mediaController: MediaController? = null

    fun play() {
        mediaController?.play()
    }

    fun setMedia(uri: Uri) {
        addCurrentItemToRecentlyListened()

        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setMediaId(uri.toString())
            .build()
        mediaController?.setMediaItem(mediaItem)

        val recentlyPlayedItem = recentlyPlayedRepository
           .recentlyPlayedState
           .value
           .recentlyPlayedItems
           .filter { item -> item.uri == uri.toString() }
           .getOrNull(0)
           ?: return

        Log.d("SlipMediaController", "found recently played item with name ${recentlyPlayedItem.name} and position ${recentlyPlayedItem.positionMs / 1000}")

        // the seekTo command is only available once it starts playing,
        // so a coroutine is launched that waits until it's playing, then
        // seeks to the desired position.
        CoroutineScope(Dispatchers.Main + SupervisorJob()).launch {
            mediaController?.listenTo(Player.EVENT_PLAYBACK_STATE_CHANGED) {
                ensureActive()
                if (mediaController?.isPlaying == true) {
                    mediaController?.seekTo(recentlyPlayedItem.positionMs)
                    cancel()
                }
            }
        }

        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            recentlyPlayedRepository.removeItemByUri(uri.toString())
        }
    }

    fun shutdown() {
        mediaController?.release()
    }

    fun pause() {
        mediaController?.pause()
    }

    // This function is only to be used with UI playback controls, not for playing or pausing media
    fun getMediaController(): MediaController? {
        return mediaController
    }

    fun setMediaController(newMediaController: MediaController) {
        mediaController = newMediaController


        CoroutineScope(Dispatchers.Main).launch {
            mediaController?.listenTo(Player.EVENT_PLAYER_ERROR) {
                val error = mediaController?.playerError ?: return@listenTo
                when (error.cause?.cause) {
                    is UnknownHostException -> {
                        uiNotifier.post("Could not stream podcast (do you have internet?)")
                    }
                    else -> {
                        uiNotifier.post("Player error")
                        Log.e("SlipMediaControllerRepo", "player error: $error")
                    }
                }
            }
        }
    }

    private fun addCurrentItemToRecentlyListened() {
        val uri = mediaController?.currentMediaItem?.mediaId ?: return
        val name = mediaController?.mediaMetadata?.title?.toString() ?: return
        val positionMs = mediaController?.currentPosition ?: 0

        CoroutineScope(Dispatchers.IO).launch {
            recentlyPlayedRepository.addItem(uri, name, positionMs)
        }
    }
}

@HiltViewModel
class SlipMediaControllerVM @Inject constructor(
    val slipMediaControllerRepo: SlipMediaControllerRepo,
): ViewModel() {
    fun setMedia(uri: Uri) = slipMediaControllerRepo.setMedia(uri)

    fun play() = slipMediaControllerRepo.play()

    fun pause() = slipMediaControllerRepo.pause()

    fun getMediaController() = slipMediaControllerRepo.getMediaController()
}