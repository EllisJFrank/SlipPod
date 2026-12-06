package com.ellisjfrank.slippod.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import androidx.lifecycle.ViewModel
import com.ellisjfrank.slippod.ui.UiNotifier
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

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

// TODO: rename all "Podcasts" classes to "Subscriptions" to avoid confusion between "Podcast" classes and "Podcasts" classes
@Singleton
class PodcastsRepository @Inject constructor(
    @ApplicationContext val context: Context,
    val fileStorageRepository: FileStorageRepository,
) {
    // Map of podcast URLs to their repository
    val podcastRepositoriesCache: MutableMap<String, PodcastRepository> = mutableMapOf()

    class PodcastAlreadyAddedException(
        message: String? = null,
        cause: Throwable? = null,
    ): Exception(message, cause)

    // Returns the name of the podcast
    suspend fun subscribe(url: String): String {
        val subscribedPodcasts = context.subscribedPodcastsDataStore.data.firstOrNull()
            ?: throw IllegalStateException("could not get subscribed podcasts from data store")

        if (subscribedPodcasts.podcastUrls.contains(url)) {
            throw PodcastAlreadyAddedException()
        }


        // Building the podcast repo makes it actually request the rss feed and save it.
        // Without this, podcasts can be added without any internet, but will only show
        // up after internet is available and the state is updated by other causes.
        val podcastRepo = PodcastRepository(url, fileStorageRepository, context)

        context.subscribedPodcastsDataStore.updateData { subscribedPodcasts ->
            val newPodcastUrls = subscribedPodcasts.podcastUrls.toMutableList()
            newPodcastUrls.add(url)
            subscribedPodcasts.copy(podcastUrls = newPodcastUrls)
        }

        return podcastRepo.rssChannel.title.orEmpty()
    }

    suspend fun unsubscribe(url: String) {
        context.subscribedPodcastsDataStore.updateData { subscribedPodcasts ->
            val newPodcastUrls = subscribedPodcasts.podcastUrls.toMutableList()

            val podcast = PodcastRepository(url, fileStorageRepository, context)

            podcast.clearPodcastFiles()
            newPodcastUrls.remove(url)
            subscribedPodcasts.copy(podcastUrls = newPodcastUrls)
        }
    }

    suspend fun getSubscribedPodcasts(): Map<String, PodcastRepository> {
        val podcasts = mutableMapOf<String, PodcastRepository>()

        for (url in getSubscribedPodcastsUrls()) {
            val podcast = getPodcastRepository(url)
            podcasts[url] = podcast
        }

        return podcasts
    }

    suspend fun getPodcastRepository(url: String): PodcastRepository {
        if (!getSubscribedPodcastsUrls().contains(url)) {
            throw IllegalArgumentException("no subscribed podcasts with url: $url")
        }

        val cachedPodcastRepository = podcastRepositoriesCache[url]
        if (cachedPodcastRepository != null) {
            return cachedPodcastRepository
        }

        val podcastRepository = PodcastRepository(url, fileStorageRepository, context)
        podcastRepositoriesCache[url] = podcastRepository

        return podcastRepositoriesCache[url]!!
    }

    suspend fun getSubscribedPodcastsUrls(): List<String> {
        return context.subscribedPodcastsDataStore.data.first().podcastUrls
    }
}

class PodcastsState(
    val subscribedPodcasts: Map<String, PodcastViewModel> = mapOf(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class PodcastsViewModel @Inject constructor(
    private val podcastsRepository: PodcastsRepository,
    private val uiNotifier: UiNotifier,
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
            uiNotifier.post("Adding podcast")
            try {
                val title = podcastsRepository.subscribe(url)
                uiNotifier.post("Added $title")
            } catch (_: PodcastsRepository.PodcastAlreadyAddedException) {
                uiNotifier.post("Podcast already added")
            } catch (e: Exception) {
                uiNotifier.post("Could not add podcast (do you have wifi?)")
                Log.e("PodcastsViewModel", "Could not add podcast: $e")
            }

            updateState()
        }
    }

    fun unsubscribe(url: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                podcastsRepository.unsubscribe(url)
                uiNotifier.post("Unsubscribed")
            } catch (e: Exception) {
                uiNotifier.post("Could not unsubscribe")
                Log.e("PodcastsViewModel", "could not unsubscribe: $e")
            }

            updateState()
        }
    }

    private suspend fun updateState() {
        val subscribedPodcasts = mutableMapOf<String, PodcastViewModel>()
        try {
            for ((url, podcastRepository) in podcastsRepository.getSubscribedPodcasts().entries) {
                subscribedPodcasts[url] = PodcastViewModel(podcastRepository, uiNotifier)
            }
        } catch (e: Exception) {
            Log.e("PodcastsViewModel", "could not update state: $e")
        }
        
        _podcastsState.emit(PodcastsState(subscribedPodcasts, false))
    }
}