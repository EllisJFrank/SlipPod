package com.ellisjfrank.slippod.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import androidx.lifecycle.ViewModel
import androidx.media3.common.Player
import com.ellisjfrank.slippod.ui.UiNotifier
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.time.format.DateTimeFormatter
import java.util.logging.Formatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecentlyPlayedRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val _recentlyPlayedState = MutableStateFlow(RecentlyPlayed())
    val recentlyPlayedState = _recentlyPlayedState.asStateFlow()

    init {
        CoroutineScope(Dispatchers.IO).launch {
            context.recentlyPlayedDataStore.data.collect { recentlyPlayed ->
                _recentlyPlayedState.tryEmit(recentlyPlayed)
            }
        }
    }

    suspend fun addItem(uri: String, name: String, positionMs: Long) {
        val item = RecentlyPlayedItem(uri, name, positionMs)
        Log.d("RecentlyPlayedRepository", "adding item with uri $uri, name $name, and position ${positionMs / 1000}")

        context.recentlyPlayedDataStore.updateData { recentlyPlayed ->
            val newList = recentlyPlayed.recentlyPlayedItems.toMutableList()

            val prevItem = newList
                .filter { prevItem -> prevItem.uri == item.uri }
                .getOrNull(0)

            if (prevItem != null) {
                newList.remove(prevItem)
            }

            newList.add(item)
            recentlyPlayed.copy(recentlyPlayedItems = newList)
        }
    }

    suspend fun removeItemByUri(uri: String) {
        context.recentlyPlayedDataStore.updateData { recentlyPlayed ->
            val newList = recentlyPlayed.recentlyPlayedItems.toMutableList()

            val itemToDelete = newList
                .filter { prevItem -> prevItem.uri == uri }
                .getOrNull(0)

            if (itemToDelete != null) newList.remove(itemToDelete)

            recentlyPlayed.copy(recentlyPlayedItems = newList)
        }
    }

    suspend fun addCurrentItemToRecentlyListened(player: Player?) {
        player ?: return
        val uri = player.currentMediaItem?.mediaId
            ?: return
        val title = player.mediaMetadata.title
            ?: return
        val currentTime = player.currentPosition

        Log.d("RecentlyPlayedViewModel", "Adding item with name $title and uri $uri to recently played")

        addItem(
            uri,
            title.toString(),
            currentTime
        )
    }
}

@HiltViewModel
class RecentlyPlayedViewModel @Inject constructor(
    private val recentlyPlayedRepository: RecentlyPlayedRepository
): ViewModel() {
    val uiState = recentlyPlayedRepository.recentlyPlayedState
}

@Serializable
data class RecentlyPlayed (
    val recentlyPlayedItems: List<RecentlyPlayedItem> = listOf()
) {
}

object RecentlyPlayedSerializer: Serializer<RecentlyPlayed> {
    override val defaultValue: RecentlyPlayed = RecentlyPlayed()

    override suspend fun readFrom(input: InputStream): RecentlyPlayed =
        try {
            Json.decodeFromString(RecentlyPlayed.serializer(), input.readBytes().decodeToString())
        } catch (e: Exception) {
            throw CorruptionException("playlist storage is corrupted", e)
        }

    override suspend fun writeTo(t: RecentlyPlayed, output: OutputStream) =
        output.write(Json.encodeToString(RecentlyPlayed.serializer(), t).encodeToByteArray())
}

val Context.recentlyPlayedDataStore: DataStore<RecentlyPlayed> by
dataStore(
    "recentlyPlayed.json",
    serializer = RecentlyPlayedSerializer,
    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
)

@Serializable
class RecentlyPlayedItem(
    val uri: String,
    val name: String,
    val positionMs: Long,
)