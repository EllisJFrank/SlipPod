package com.ellisjfrank.slippod.ui

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.ellisjfrank.slippod.data.PodcastsViewModel
import com.ellisjfrank.slippod.ui.commonui.ListButton
import com.ellisjfrank.slippod.ui.commonui.ListScreen
import com.ellisjfrank.slippod.ui.commonui.ListText
import kotlinx.serialization.Serializable

@Serializable
data object SubscriptionsScreen : NavKey

@Composable
fun Subscriptions(
    backStack: NavBackStack<NavKey>,
    podcastsViewModel: PodcastsViewModel = viewModel()
) {
    val podcastsState by podcastsViewModel.podcastsState.collectAsStateWithLifecycle()

    // TODO: Might be better to do this in the repository when subscriptions are added
    val subscriptionsSorted = podcastsState.subscribedPodcasts.values.toList().sortedBy { it.podcastState.value?.rssChannel?.title }


    ListScreen("Subscriptions") {
        if (podcastsState.isLoading) {
            ListText("Loading...")
            return@ListScreen
        }

        LazyColumn() {
            items(items = subscriptionsSorted) { podcastViewModel ->
                val podcastState by podcastViewModel.podcastState.collectAsStateWithLifecycle()
                ListButton(podcastState?.rssChannel?.title.orEmpty()) {
                    backStack.add(PodcastScreen(podcastState?.url.orEmpty()))
                }
            }
        }
    }
}