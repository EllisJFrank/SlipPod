package com.EllisFrank.slippod.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import com.EllisFrank.slippod.ui.commonui.ListButton
import com.EllisFrank.slippod.ui.commonui.ListScreen
import kotlinx.serialization.Serializable

@Serializable
data object HomeScreen : NavKey

@Composable
fun Home(backStack: NavBackStack<NavKey>, modifier: Modifier = Modifier)  {
    ListScreen("SlipPod") {
        ListButton("Subscriptions") { backStack.add(SubscriptionsScreen) }
        ListButton("Add Podcast") { backStack.add(AddPodcastScreen) }
        ListButton("Now Playing") { backStack.add(NowPlayingScreen) }
        ListButton("Settings") { backStack.add(SettingsScreen) }
    }
}

@Preview
@Composable
fun HomePreview() {
    Home(backStack = rememberNavBackStack())
}