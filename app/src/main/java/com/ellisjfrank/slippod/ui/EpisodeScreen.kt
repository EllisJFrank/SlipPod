package com.ellisjfrank.slippod.ui

import android.content.Context
import android.text.format.Formatter
import androidx.media3.session.MediaController
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.navigation3.runtime.NavKey
import com.ellisjfrank.slippod.data.EpisodeDownloadState
import com.ellisjfrank.slippod.data.PodcastsViewModel
import com.ellisjfrank.slippod.data.RecentlyPlayedViewModel
import com.ellisjfrank.slippod.data.SlipMediaControllerVM
import com.ellisjfrank.slippod.ui.commonui.ListButton
import com.ellisjfrank.slippod.ui.commonui.ListScreen
import com.ellisjfrank.slippod.ui.commonui.ListText
import kotlinx.serialization.Serializable

@Serializable
data class EpisodeScreen(var podcastUrl: String, var episodeIndex: Int): NavKey {}

@Composable
fun Episode(
    podcastUrl: String,
    episodeIndex: Int,
    context: Context,
    podcastsViewModel: PodcastsViewModel = viewModel(),
    mediaControllerVM: SlipMediaControllerVM = viewModel()
) {
    val podcastsState by podcastsViewModel.podcastsState.collectAsStateWithLifecycle()
    val podcastViewModel = remember { podcastsState.subscribedPodcasts[podcastUrl] } ?: return
    val podcastState by podcastViewModel.podcastState.collectAsStateWithLifecycle()
    val episode = podcastState?.rssChannel?.items[episodeIndex]

    val episodeStateFlow = remember { podcastViewModel.getEpisodeState(episodeIndex) }
    val episodeState by episodeStateFlow.collectAsStateWithLifecycle()

    ListScreen(episode?.title.orEmpty()) {

        if (episodeState.downloadState == EpisodeDownloadState.DOWNLOADED) {
            ListButton("Play") {
                val uri = episodeState.fileUri
                    ?: throw IllegalStateException("episode file doesn't exist")

                mediaControllerVM.setMedia(uri)
                mediaControllerVM.play()
            }
        } else {
            ListButton("Stream") {
                val uri = episode?.audio?.toUri()
                    ?: throw IllegalStateException("episode has no audio uri")

                mediaControllerVM.setMedia(uri)
                mediaControllerVM.play()
            }

            if (episodeState.downloadState == EpisodeDownloadState.NOT_DOWNLOADED) {
                ListButton("Download") {
                    podcastViewModel.downloadEpisode(episodeIndex)
                }
            }

            if (episodeState.downloadState == EpisodeDownloadState.DOWNLOADING) {
                val totalBytesString = Formatter.formatFileSize(
                    context,
                    episodeState.downloadProgress.totalBytes.toLong()
                )

                val totalBytesWrittenString = Formatter.formatFileSize(
                    context,
                    episodeState.downloadProgress.totalBytesWritten.toLong()
                )

                ListText("Downloaded $totalBytesWrittenString out of $totalBytesString")
            }
        }
    }
}