package com.EllisFrank.slippod.ui

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.EllisFrank.slippod.data.Podcast
import com.EllisFrank.slippod.data.PodcastManager
import com.EllisFrank.slippod.ui.commonui.ListButton
import com.EllisFrank.slippod.ui.commonui.ListScreen
import kotlinx.serialization.Serializable

@Serializable
data object SubscriptionsScreen : NavKey

@Composable
fun Subscriptions(backStack: NavBackStack<NavKey>, modifier: Modifier = Modifier) {
    ListScreen("Subscriptions") {
        LazyColumn() {
            items(items = PodcastManager.getSubscribedPodcasts()) { podcast: Podcast ->
                ListButton(podcast.getTitle().orEmpty()) {
                    backStack.add(PodcastScreen(podcast.url))
                }
            }
        }
    }
}