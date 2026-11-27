package com.EllisFrank.slippod.ui

import android.content.Context
import androidx.media3.session.MediaController
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.navigation3.runtime.NavKey
import com.EllisFrank.slippod.data.PodcastManager
import com.EllisFrank.slippod.ui.commonui.ListButton
import com.EllisFrank.slippod.ui.commonui.ListScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data class EpisodeScreen(var podcastUrl: String, var episodeIndex: Int): NavKey {}

@Composable
fun Episode(podcastUrl: String, episodeIndex: Int, mediaController: MediaController?, context: Context, modifier: Modifier = Modifier) {
    val podcast = PodcastManager.getPodcast(podcastUrl)
        ?: throw IllegalArgumentException("podcast with url $podcastUrl doesn't exist")
    val episode = podcast.getEpisode(episodeIndex)
        ?: throw IllegalArgumentException("podcast with index $episodeIndex doesn't exist")

    ListScreen(episode.title.orEmpty()) {
        if (podcast.isEpisodeDownloaded(episodeIndex)) {
            ListButton("Play") {
                val fileName = podcast.getEpisodeFileName(episodeIndex)
                val uri = File(context.filesDir, fileName).toUri()
                val mediaItem = MediaItem.Builder().setUri(uri).build()

                mediaController?.setMediaItem(mediaItem)
                mediaController?.play()
            }
        } else {
            ListButton("Stream") {
                val uri = episode.audio?.toUri()
                val mediaItem = MediaItem.Builder().setUri(uri).build()

                mediaController?.setMediaItem(mediaItem)
                mediaController?.play()
            }

            var progress = remember { mutableFloatStateOf(0f) }

            ListButton("Download") {
                showMessage("Downloading ${episode.title.orEmpty()}", context)

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        podcast.downloadEpisode(episodeIndex, progress, context)
                    } catch (e: Exception) {
                        Log.e(
                            "Episode Screen",
                            "Could not download episode: ${e.message.orEmpty()}"
                        )
                        showMessage("Could not download episode", context)
                    }
                }
            }
            if (progress.floatValue > 0f) {
                ListButton("${progress.floatValue.toInt()}%") {}
            }
        }
    }
}