package com.EllisFrank.slippod.ui

import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.EllisFrank.slippod.data.PodcastManager
import com.EllisFrank.slippod.ui.commonui.ListButton
import com.EllisFrank.slippod.ui.commonui.ListRow
import com.EllisFrank.slippod.ui.commonui.ListScreen
import com.EllisFrank.slippod.ui.commonui.ListTextEntry
import kotlinx.serialization.Serializable

@Serializable
data object AddPodcastScreen : NavKey

@Composable
fun AddPodcast(backStack: NavBackStack<NavKey>, context: Context) {
    ListScreen("Add Podcast") {
        ListButton("Search Online") {

        }
        ListButton("Add Via RSS URL") {
            PodcastManager.subscribe("https://rss.buzzsprout.com/813801.rss", context)
        }
    }
}

@Serializable
data object SearchForPodcastScreen: NavKey

@Composable
fun SearchForPodcast(backStack: NavBackStack<NavKey>) {
    ListRow {
        TextField(
            state = rememberTextFieldState("Enter Search"),
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        )
    }
}