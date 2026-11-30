@file:UseContextualSerialization(Podcast::class)

package com.EllisFrank.slippod.ui

import android.content.Context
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
fun Podcast(podcastUrl: String, backStack: NavBackStack<NavKey>, context: Context) {
    val podcast = PodcastManager.getPodcast(podcastUrl) ?: return

    ListScreen(podcast.getTitle().orEmpty()) {
        ListButton("Unsubscribe") {
            backStack.add(ReallyUnsubscribeScreen(podcast.url))
        }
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

@Serializable
data class ReallyUnsubscribeScreen(var podcastUrl: String): NavKey

@Composable
fun ReallyUnsubscribe(podcastUrl: String, backStack: NavBackStack<NavKey>, context: Context) {
    ListScreen("Really unsubscribe?") {
        ListButton("No") {
            backStack.removeAt(backStack.lastIndex)
        }
        ListButton("Yes") {
            backStack.removeAt(backStack.lastIndex)
            backStack.removeAt(backStack.lastIndex)
            try {
                PodcastManager.unsubscribe(podcastUrl, context)
            } catch (e: Exception) {
                showMessage("Could not unsubscribe", context)
                throw Exception("Could not unsubscribe from podcast with url $podcastUrl", e)
            }
        }
    }
}