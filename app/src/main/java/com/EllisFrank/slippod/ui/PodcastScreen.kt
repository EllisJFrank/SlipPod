@file:UseContextualSerialization(Podcast::class)

package com.EllisFrank.slippod.ui

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.EllisFrank.slippod.data.Podcast
import com.EllisFrank.slippod.data.PodcastManager
import com.EllisFrank.slippod.ui.commonui.ListButton
import com.EllisFrank.slippod.ui.commonui.ListScreen
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseContextualSerialization

@Serializable
data class PodcastScreen(var podcastUrl: String): NavKey {
}

@Composable
fun Podcast(podcastUrl: String, backStack: NavBackStack<NavKey>, modifier: Modifier = Modifier) {
    val podcast = PodcastManager.getPodcast(podcastUrl) ?: throw IllegalStateException("podcast with url $podcastUrl doesn't exist")

    ListScreen(podcast.getTitle().orEmpty()) {
        LazyColumn() {

            items(podcast.episodeCount()) { index ->
                val episode = podcast.getEpisode(index)
                    ?: throw IllegalStateException("episode with index: $index doesn't exist")

                val title = episode.title
                    ?: throw IllegalStateException("podcast title is empty")

                ListButton(title) {
                    backStack.add(EpisodeScreen(podcastUrl, index))
                }
            }
        }
    }
}