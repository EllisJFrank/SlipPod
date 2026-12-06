package com.ellisjfrank.slippod.ui

import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.ellisjfrank.slippod.data.EpisodeDownloadState
import com.ellisjfrank.slippod.data.PodcastsViewModel
import com.ellisjfrank.slippod.ui.commonui.EscapableListRow
import com.ellisjfrank.slippod.ui.commonui.ListButton
import com.ellisjfrank.slippod.ui.commonui.ListScreen
import com.ellisjfrank.slippod.ui.commonui.ListText
import com.ellisjfrank.slippod.ui.commonui.ListTextField
import com.ellisjfrank.slippod.ui.commonui.ListTextScrollable
import com.prof18.rssparser.model.RssItem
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
    podcastsViewModel: PodcastsViewModel = viewModel(),
) {
    val podcastsState by podcastsViewModel.podcastsState.collectAsStateWithLifecycle()
    val podcastViewModel = remember { podcastsState.subscribedPodcasts[podcastUrl] } ?: return
    val podcastState by podcastViewModel.podcastState.collectAsStateWithLifecycle()

    ListScreen(podcastState.rssChannel?.title.orEmpty()) {
        var onlyShowDownloads by remember { mutableStateOf(false) }
        val onlyShowDownloadsText = when (onlyShowDownloads) {
            true -> "On"
            false -> "Off"
        }

        var searchActive by remember { mutableStateOf(false) }

        ListButton("Search") {
            searchActive = !searchActive
        }

        val searchFieldState = rememberTextFieldState()
        // Search term only gets updated on keyboard action, otherwise it can get laggy performing a new search on every key input
        var searchTerm by remember { mutableStateOf("") }

        if (searchActive) {
            ListTextField(
                state = searchFieldState,
                onKeyboardAction = { performDefaultAction ->
                    performDefaultAction()
                    searchTerm = searchFieldState.text.toString()
                    searchActive = true
                }
            )
        }

        ListButton("Only Show Downloads: $onlyShowDownloadsText") {
            onlyShowDownloads = !onlyShowDownloads
        }

        var episodesMap: MutableMap<Int, RssItem> = remember { mutableMapOf() }

        for (index in podcastState.rssChannel?.items.orEmpty().indices) {
            episodesMap[index] = podcastState.rssChannel?.items.orEmpty()[index]
        }

        if (onlyShowDownloads) {
            episodesMap = episodesMap.filter { (index, _) ->
                val episodeState by podcastViewModel.getEpisodeState(index).collectAsStateWithLifecycle()
                episodeState.downloadState == EpisodeDownloadState.DOWNLOADED
            }.toMutableMap()
        }

        if (searchActive) {
            episodesMap = episodesMap.filter { (_, episode) ->
                episode.title.orEmpty().contains(searchTerm, ignoreCase = true)
            }.toMutableMap()
        }

        EscapableListRow(
            contentPadding = PaddingValues(0.dp)
        ) { focusRequester ->
            LazyColumn(
                modifier = Modifier.focusRequester(focusRequester)
            ) {
                items(items = episodesMap.entries.toList()) { (index, episode) ->
                    ListButton(episode.title.orEmpty()) {
                        backStack.add(EpisodeScreen(podcastState.url.orEmpty(), index))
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