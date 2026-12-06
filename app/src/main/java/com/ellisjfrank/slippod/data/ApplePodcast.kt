package com.ellisjfrank.slippod.data

import android.util.Log
import androidx.lifecycle.ViewModel
import com.ellisjfrank.slippod.ui.UiNotifier
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.IOException
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApplePodcastRepository @Inject constructor() {

    // TODO: throw custom exception at beginning if no internet is available so that user can be notified
    fun search(searchTerm: String): List<ApplePodcastResult> {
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
            return parseApplePodcastResponse(response.body.string())
        } catch (e: Exception) {
            throw Exception("Could not parse apple podcast's api response", e)
        }
    }

    private fun parseApplePodcastResponse(
        response: String,
    ): List<ApplePodcastResult> {
        val json = JSONObject(response)

        val jsonResults = json.getJSONArray("results")
        val results = mutableListOf<ApplePodcastResult>()

        for (index in 0 until jsonResults.length()) {
            val jsonPodcast = jsonResults.getJSONObject(index)
            val name = jsonPodcast.getString("collectionName")
            val url = jsonPodcast.getString("feedUrl")

            Log.d("AddPodcast", "got result with name: $name")

            results.add(
                ApplePodcastResult(name, url)
            )
        }

        return results
    }
}

data class ApplePodcastResult(var name: String = "", var url: String = "")
data class ApplePodcastSearchState(
    val results: List<ApplePodcastResult> = listOf(),
    val isLoading: Boolean = false,
)

@HiltViewModel
class ApplePodcastViewModel @Inject constructor(
    val applePodcastRepository: ApplePodcastRepository,
    val uiNotifier: UiNotifier,
): ViewModel() {
    private val _searchState = MutableStateFlow(ApplePodcastSearchState())
    val searchState = _searchState.asStateFlow()

    fun search(searchTerm: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                _searchState.tryEmit(ApplePodcastSearchState(isLoading = true))
                val results = applePodcastRepository.search(searchTerm)
                _searchState.tryEmit(
                    ApplePodcastSearchState(
                        results,
                        false
                    )
                )
            } catch (e: Exception) {
                uiNotifier.post("Could not search (do you have internet?)")
                Log.e("ApplePodcastViewModel", "Could not execute search: $e")
            }
        }
    }
}