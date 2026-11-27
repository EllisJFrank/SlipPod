package com.EllisFrank.slippod.ui

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.EllisFrank.slippod.data.PodcastManager
import com.EllisFrank.slippod.ui.commonui.ListButton
import com.EllisFrank.slippod.ui.commonui.ListScreen
import kotlinx.serialization.Serializable

@Serializable
data object AddPodcastScreen : NavKey

@Composable
fun AddPodcast(backstack: NavBackStack<NavKey>, context: Context, modifier: Modifier = Modifier) {
    ListScreen("Add Podcast") {
        ListButton("Search Online", onClick = {})
        ListButton("Add Via RSS URL", onClick = {
            PodcastManager.subscribe("https://rss.buzzsprout.com/813801.rss", context)
        })
    }
}