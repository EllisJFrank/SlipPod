package com.ellisjfrank.slippod.ui

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.ellisjfrank.slippod.data.ApplePodcastViewModel
import com.ellisjfrank.slippod.data.PodcastsViewModel
import com.ellisjfrank.slippod.ui.commonui.ListButton
import com.ellisjfrank.slippod.ui.commonui.ListScreen
import com.ellisjfrank.slippod.ui.commonui.ListText
import com.ellisjfrank.slippod.ui.commonui.ListTextField
import kotlinx.serialization.Serializable

@Serializable
data object AddPodcastScreen : NavKey

@Composable
fun AddPodcast(
    backStack: NavBackStack<NavKey>,
) {
    ListScreen("Add Podcast") {
        ListButton("Search Online") {
            backStack.add(SearchForPodcastScreen)
        }
        ListButton("Add Via RSS URL") {
            backStack.add(AddViaRssUrlScreen)
        }
    }
}

@Serializable
data object AddViaRssUrlScreen: NavKey

@Composable
fun AddViaRssUrl(
    podcastsViewModel: PodcastsViewModel = viewModel()
) {
    ListScreen("Add Via RSS Url") {
        val state = rememberTextFieldState()
        ListText("Enter the RSS Url")
        ListTextField(
            state = state,
            onKeyboardAction = { performDefaultAction ->
                podcastsViewModel.subscribe(state.text.toString())
                performDefaultAction()
            }
        )
    }
}

@Serializable
data object SearchForPodcastScreen: NavKey

@Composable
fun SearchForPodcast(
    podcastsViewModel: PodcastsViewModel = viewModel(),
    applePodcastViewModel: ApplePodcastViewModel = viewModel(),
) {
    ListScreen("Search For Podcast") {
        val state = rememberTextFieldState()
        ListTextField(
            state = state,
            onKeyboardAction = { performDefaultAction ->
                applePodcastViewModel.search(state.text.toString())
                performDefaultAction()
            }
        )

        // TODO: add loading indicator

        val searchState by applePodcastViewModel.searchState.collectAsStateWithLifecycle()

        if (searchState.isLoading) {
            ListText("Loading...")
            return@ListScreen
        }

        LazyColumn() {
            items(searchState.results) { result ->
                ListButton(result.name) {
                    podcastsViewModel.subscribe(result.url)
                }
            }
        }
    }
}
