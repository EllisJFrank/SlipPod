package com.ellisjfrank.slippod.ui

import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.ellisjfrank.slippod.data.PodcastsViewModel
import com.ellisjfrank.slippod.ui.commonui.EscapableListRow
import com.ellisjfrank.slippod.ui.commonui.ListButton
import com.ellisjfrank.slippod.ui.commonui.ListScreen
import com.ellisjfrank.slippod.ui.commonui.ListText
import com.ellisjfrank.slippod.ui.commonui.ListTextScrollable
import kotlinx.serialization.Serializable

@Serializable
data class PodcastScreen(var podcastUrl: String): NavKey {
}

@Composable
fun Podcast(
    podcastUrl: String,
    backStack: NavBackStack<NavKey>,
    podcastsViewModel: PodcastsViewModel = viewModel()
) {
    val podcastsState by podcastsViewModel.podcastsState.collectAsStateWithLifecycle()
    val podcastViewModel = remember { podcastsState.subscribedPodcasts[podcastUrl] } ?: return
    val podcastState by podcastViewModel.podcastState.collectAsStateWithLifecycle()

    ListScreen(podcastState.rssChannel?.title.orEmpty()) {
        if (podcastState.isLoading) {
            ListText("Loading...")
            return@ListScreen
        }

        ListButton("Description") {
            backStack.add(DescriptionScreen(podcastState.url.orEmpty()))
        }

        ListButton("Unsubscribe") {
            backStack.add(ReallyUnsubscribeScreen(podcastState.url.orEmpty()))
        }

        ListButton("Refresh") {
            podcastViewModel.refresh()
        }

        ListButton("Episodes") {
            backStack.add(EpisodesScreen(podcastUrl))
        }
    }
}

@Serializable
data class EpisodesScreen(
    val podcastUrl: String,
): NavKey

@Composable
fun Episodes(
    podcastUrl: String,
    backStack: NavBackStack<NavKey>,
    podcastsViewModel: PodcastsViewModel = viewModel()
) {
    val podcastsState by podcastsViewModel.podcastsState.collectAsStateWithLifecycle()
    val podcastViewModel = remember { podcastsState.subscribedPodcasts[podcastUrl] } ?: return
    val podcastState by podcastViewModel.podcastState.collectAsStateWithLifecycle()

    ListScreen(podcastState?.rssChannel?.title.orEmpty()) {
        LazyColumn {
            items(podcastState?.rssChannel?.items.orEmpty().size) { index ->
                val episode = podcastState?.rssChannel?.items[index]

                ListButton(episode?.title.orEmpty()) {
                    backStack.add(EpisodeScreen(podcastState?.url.orEmpty(), index))
                }
            }
        }
    }
}

@Serializable
data class ReallyUnsubscribeScreen(var podcastUrl: String): NavKey

@Composable
fun ReallyUnsubscribe(
    podcastUrl: String,
    backStack: NavBackStack<NavKey>,
    podcastsViewModel: PodcastsViewModel = viewModel()
) {
    ListScreen("Really unsubscribe?") {
        ListButton("No") {
            backStack.removeAt(backStack.lastIndex)
        }
        ListButton("Yes") {
            backStack.removeAt(backStack.lastIndex)
            backStack.removeAt(backStack.lastIndex)
            podcastsViewModel.unsubscribe(podcastUrl)
        }
    }
}

@Serializable
data class DescriptionScreen(var podcastUrl: String): NavKey

@Composable
fun Description(
    url: String,
    podcastsViewModel: PodcastsViewModel = viewModel()
) {
    val podcastsState by podcastsViewModel.podcastsState.collectAsStateWithLifecycle()
    val podcastViewModel = podcastsState.subscribedPodcasts[url] ?: return
    val podcastState by podcastViewModel.podcastState.collectAsStateWithLifecycle()

    ListScreen(podcastState.rssChannel?.title.orEmpty()) {
        val description = podcastState
            .rssChannel
            ?.description
            .orEmpty()
            // TODO: actually parse the HTML
            .replace("<p>", "")
            .replace("</p>", "")
            .replace("<br>", "")
        ListTextScrollable(description)
    }
}