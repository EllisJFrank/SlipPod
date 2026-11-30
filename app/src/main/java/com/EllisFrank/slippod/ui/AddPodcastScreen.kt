package com.EllisFrank.slippod.ui

import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.EllisFrank.slippod.data.PodcastManager
import com.EllisFrank.slippod.ui.commonui.ListButton
import com.EllisFrank.slippod.ui.commonui.ListRow
import com.EllisFrank.slippod.ui.commonui.ListScreen
import com.EllisFrank.slippod.ui.commonui.ListText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.IOException
import org.json.JSONException
import org.json.JSONObject
import java.io.Serial
import java.util.IllegalFormatException

@Serializable
data object AddPodcastScreen : NavKey

@Composable
fun AddPodcast(backStack: NavBackStack<NavKey>, context: Context) {
    ListScreen("Add Podcast") {
        ListButton("Search Online") {
            backStack.add(SearchForPodcastScreen)
        }
        ListButton("Add Via RSS URL") {
            PodcastManager.subscribe("https://rss.buzzsprout.com/813801.rss", context)
        }
    }
}

@Serializable
data object SearchForPodcastScreen: NavKey

@Composable
fun SearchForPodcast(backStack: NavBackStack<NavKey>, context: Context) {
    ListScreen("Search For Podcast") {
        val searchResults = remember {
            mutableStateListOf<ApplePodcastResult>()
        }

        ListRow {

            val state = rememberTextFieldState()
            TextField(
                state = state,
                lineLimits = TextFieldLineLimits.SingleLine,
                onKeyboardAction = { performDefaultAction ->
                    // clunky way of clearing searchResults if there were previous results
                    // without this, new searches would show on top of previous ones
                    searchResults.removeIf { true }

                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            searchApplePodcasts(state.text.toString(), searchResults)
                        } catch(e: Exception) {
                            showMessage("Search unsuccessful", context)
                            Log.e(
                                "AddPodcast",
                                "Could not search for podcast: ${e.message}"
                            )
                        }
                    }
                    performDefaultAction()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
            )
        }

        LazyColumn() {
            items(searchResults) { result ->
                ListButton(result.name) {
                    PodcastManager.subscribe(result.url, context)
                }
            }
        }
    }
}

private fun searchApplePodcasts(
    searchTerm: String,
    searchResults: SnapshotStateList<ApplePodcastResult>
) {
    val httpCompatibleSearchTerm = searchTerm.replace(" ", "+")
    val url = "https://itunes.apple.com/search?entity=podcast&term=$httpCompatibleSearchTerm"
    val request = Request.Builder().url(url).build()
    val response: Response

    try {
        response = OkHttpClient().newCall(request).execute()
    } catch(e: Exception) {
        throw IOException("Could not execute http request", e)
    }

    if (!response.isSuccessful) {
        throw IOException("response indicated failure with code: ${response.code}")
    }

    try {
        parseApplePodcastResponse(response.body.string(), searchResults)
    } catch (e: Exception) {
        throw Exception("Could not parse apple podcast's api response", e)
    }
}

private data class ApplePodcastResult(var name: String, var url: String)

private fun parseApplePodcastResponse(
    response: String,
    results: SnapshotStateList<ApplePodcastResult>
) {
    val json = JSONObject(response)

    val jsonResults = json.getJSONArray("results")

    for (index in 0 until jsonResults.length()) {
        val jsonPodcast = jsonResults.getJSONObject(index)
        val name = jsonPodcast.getString("collectionName")
        val url = jsonPodcast.getString("feedUrl")

        Log.d("AddPodcast", "got result with name: $name")

        results.add(
            ApplePodcastResult(name, url)
        )
    }
}