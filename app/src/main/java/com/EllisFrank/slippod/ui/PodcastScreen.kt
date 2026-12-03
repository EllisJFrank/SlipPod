package com.EllisFrank.slippod.ui

import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.EllisFrank.slippod.data.PodcastRepository
import com.EllisFrank.slippod.data.PodcastViewModel
import com.EllisFrank.slippod.data.PodcastsRepository
import com.EllisFrank.slippod.data.PodcastsViewModel
import com.EllisFrank.slippod.ui.commonui.EscapableListRow
import com.EllisFrank.slippod.ui.commonui.ListButton
import com.EllisFrank.slippod.ui.commonui.ListScreen
import com.EllisFrank.slippod.ui.commonui.ListTextScrollable
import com.prof18.rssparser.model.RssItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseContextualSerialization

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

    ListScreen(podcastState?.rssChannel?.title.orEmpty()) {
        ListButton("Description") {
            backStack.add(DescriptionScreen(podcastState?.url.orEmpty()))
        }

        ListButton("Unsubscribe") {
            backStack.add(ReallyUnsubscribeScreen(podcastState?.url.orEmpty()))
        }

        ListButton("Refresh") {
            podcastViewModel.refresh()
        }

        EscapableListRow(contentPadding = PaddingValues(0.dp)) { focusRequester ->
            LazyColumn(
                modifier = Modifier.focusRequester(focusRequester)
            ) {
                items(podcastState?.rssChannel?.items.orEmpty().size) { index ->
                    val episode = podcastState?.rssChannel?.items[index]

                    ListButton(episode?.title.orEmpty()) {
                        backStack.add(EpisodeScreen(podcastState?.url.orEmpty(), index))
                    }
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
    context: Context,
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
            showMessage("Unsubscribed", context)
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

    ListScreen(podcastState?.rssChannel?.title.orEmpty()) {
        val description = podcastState
            ?.rssChannel
            ?.description
            .orEmpty()
            // TODO: actually parse the HTML
            .replace("<p>", "")
            .replace("</p>", "")
            .replace("<br>", "")
        ListTextScrollable(description)
    }
}