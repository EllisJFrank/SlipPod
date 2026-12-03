package com.EllisFrank.slippod.data

import android.content.Context
import android.util.Log
import androidx.compose.ui.text.LinkAnnotation
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import androidx.lifecycle.ViewModel
import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Insert
import androidx.room3.Query
import com.EllisFrank.slippod.ui.showMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.net.URL

@Serializable
data class SubscribedPodcasts(
    // List of subscribed podcasts identified their url
    val podcastUrls: List<String>
) {
    companion object {
        val default = SubscribedPodcasts(listOf())
    }
}

object SubscribedPodcastsSerializer: Serializer<SubscribedPodcasts> {
    override val defaultValue: SubscribedPodcasts = SubscribedPodcasts.default

    override suspend fun readFrom(input: InputStream): SubscribedPodcasts {
        try {
            return Json.decodeFromString(SubscribedPodcasts.serializer(), input.readBytes().decodeToString())
        } catch (e: Exception) {
            throw CorruptionException("Subscribed podcasts data is corrupted", e)
        }
    }

    override suspend fun writeTo(t: SubscribedPodcasts, output: OutputStream) {
        output.write(
            Json.encodeToString(
                SubscribedPodcasts.serializer(),
                t
            ).encodeToByteArray()
        )
    }
}

val Context.subscribedPodcastsDataStore: DataStore<SubscribedPodcasts> by
dataStore(
    fileName = "subscribedPodcasts.json",
    serializer = SubscribedPodcastsSerializer,
    scope = CoroutineScope(Dispatchers.IO),
)

@Singleton
class PodcastsRepository @Inject constructor(
    @ApplicationContext val context: Context,
    val fileStorageRepository: FileStorageRepository,
) {
    suspend fun subscribe(url: String) {
        val subscribedPodcasts = context.subscribedPodcastsDataStore.data.firstOrNull()
            ?: throw IllegalStateException("could not get subscribed podcasts from data store")

        if (subscribedPodcasts.podcastUrls.contains(url)) {
            showMessage("Podcast already added", context)
            return
        }

        showMessage("Adding Podcast", context)

        try {
            context.subscribedPodcastsDataStore.updateData { subscribedPodcasts ->
                val newPodcastUrls = subscribedPodcasts.podcastUrls.toMutableList()
                newPodcastUrls.add(url)
                subscribedPodcasts.copy(podcastUrls = newPodcastUrls)
            }
        } catch(e: Exception) {
            showMessage("Could not add podcast", context)
            Log.e("PodcastManager", "Could not add podcast: $e}")
        }
    }

    suspend fun unsubscribe(url: String) {
        val subscribedPodcasts = context.subscribedPodcastsDataStore.data.firstOrNull()
            ?: throw IllegalStateException("could not get subscribed podcasts from data store")

        context.subscribedPodcastsDataStore.updateData { subscribedPodcasts ->
            val newPodcastUrls = subscribedPodcasts.podcastUrls.toMutableList()

            val podcast = PodcastRepository(url, fileStorageRepository, context)

            podcast.clearPodcastFiles()
            newPodcastUrls.remove(url)
            subscribedPodcasts.copy(podcastUrls = newPodcastUrls)
        }
    }

    suspend fun getPodcast(podcastUrl: String): PodcastRepository {
        val urls = getSubscribedPodcastsUrls()
        if (!urls.contains(podcastUrl)) {
            throw IllegalArgumentException("not subscribed to podcast with url $podcastUrl")
        }

        return PodcastRepository(podcastUrl, fileStorageRepository, context)
    }

    suspend fun getSubscribedPodcasts(): Map<String, PodcastRepository> {
        val podcasts = mutableMapOf<String, PodcastRepository>()

        for (url in getSubscribedPodcastsUrls()) {
            val podcast = PodcastRepository(url, fileStorageRepository, context)
            podcasts[url] = podcast
        }

        return podcasts
    }

    suspend fun getSubscribedPodcastsUrls(): List<String> {
        return context.subscribedPodcastsDataStore.data.first().podcastUrls
    }
}

class PodcastsState(
    val subscribedPodcasts: Map<String, PodcastViewModel> = mapOf()
)

@HiltViewModel
class PodcastsViewModel @Inject constructor(
    val podcastsRepository: PodcastsRepository
): ViewModel() {
    private val _podcastsState = MutableStateFlow(PodcastsState())
    val podcastsState = _podcastsState.asStateFlow()

    init {
        CoroutineScope(Dispatchers.IO).launch {
            updateState()
        }
    }

    fun subscribe(url: String) {
        CoroutineScope(Dispatchers.IO).launch {
            podcastsRepository.subscribe(url)
            updateState()
        }
    }

    fun unsubscribe(url: String) {
        CoroutineScope(Dispatchers.IO).launch {
            podcastsRepository.unsubscribe(url)
            updateState()
        }
    }

    private suspend fun updateState() {
        val subscribedPodcasts = mutableMapOf<String, PodcastViewModel>()

        for ((url, podcastRepository) in podcastsRepository.getSubscribedPodcasts().entries) {
            subscribedPodcasts[url] = PodcastViewModel(podcastRepository)
        }

        _podcastsState.emit(PodcastsState(subscribedPodcasts))
    }
}