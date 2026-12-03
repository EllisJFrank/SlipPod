package com.EllisFrank.slippod.ui

import android.util.Log
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.EllisFrank.slippod.data.PodcastRepository
import com.EllisFrank.slippod.data.PodcastState
import com.EllisFrank.slippod.data.PodcastViewModel
import com.EllisFrank.slippod.data.PodcastsRepository
import com.EllisFrank.slippod.data.PodcastsViewModel
import com.EllisFrank.slippod.ui.commonui.ListButton
import com.EllisFrank.slippod.ui.commonui.ListScreen
import kotlinx.serialization.Serializable

@Serializable
data object SubscriptionsScreen : NavKey

@Composable
fun Subscriptions(
    backStack: NavBackStack<NavKey>,
    podcastsViewModel: PodcastsViewModel = viewModel()
) {
    val podcastsState by podcastsViewModel.podcastsState.collectAsStateWithLifecycle()

    ListScreen("Subscriptions") {
        LazyColumn() {
            items(items = podcastsState.subscribedPodcasts.values.toList()) { podcastViewModel ->
                val podcastState by podcastViewModel.podcastState.collectAsStateWithLifecycle()
                ListButton(podcastState?.rssChannel?.title.orEmpty()) {
                    backStack.add(PodcastScreen(podcastState?.url.orEmpty()))
                }
            }
        }
    }
}