package com.EllisFrank.slippod.ui

import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.EllisFrank.slippod.data.ApplePodcastResult
import com.EllisFrank.slippod.data.ApplePodcastViewModel
import com.EllisFrank.slippod.data.PodcastsViewModel
import com.EllisFrank.slippod.ui.commonui.ListButton
import com.EllisFrank.slippod.ui.commonui.ListRow
import com.EllisFrank.slippod.ui.commonui.ListScreen
import com.EllisFrank.slippod.ui.commonui.ListTextField
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.IOException
import org.json.JSONObject

@Serializable
data object AddPodcastScreen : NavKey

@Composable
fun AddPodcast(
    backStack: NavBackStack<NavKey>,
    podcastsViewModel: PodcastsViewModel = viewModel(),
) {
    ListScreen("Add Podcast") {
        ListButton("Search Online") {
            backStack.add(SearchForPodcastScreen)
        }
        ListButton("Add Via RSS URL") {
            podcastsViewModel.subscribe("https://rss.buzzsprout.com/813801.rss")
        }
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

        val searchResults by applePodcastViewModel.searchState.collectAsStateWithLifecycle()

        LazyColumn() {
            items(searchResults) { result ->
                ListButton(result.name) {
                    podcastsViewModel.subscribe(result.url)
                }
            }
        }
    }
}
