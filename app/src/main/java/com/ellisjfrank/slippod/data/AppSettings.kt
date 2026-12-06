package com.ellisjfrank.slippod.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ellisjfrank.slippod.ui.UiNotifier
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

// TODO: turn app settings into a map, so that settings can be added and removed without breaking the serialization format
// Another side bonus of that is that the settings screen could be turned into a lazy column that automatically updates with
// new settings when they are added here
@Serializable
data class AppSettings(
    val storageDirectory: String?,
    val downloadInBackground: Boolean,
    val numberOfEpisodesToDownload: Int,
) {
    companion object {
        val default = AppSettings(
            storageDirectory = null,
            downloadInBackground = true,
            numberOfEpisodesToDownload = 20,
        )
    }

}

object AppSettingsSerializer : Serializer<AppSettings> {

    override val defaultValue: AppSettings = AppSettings.default

    override suspend fun readFrom(input: InputStream): AppSettings =
        try {
            Json.decodeFromString(AppSettings.serializer(), input.readBytes().decodeToString())
        } catch (serialization: SerializationException) {
            throw CorruptionException("Unable to read Settings", serialization)
        }

    override suspend fun writeTo(t: AppSettings, output: OutputStream) {
        output.write(Json.encodeToString(AppSettings.serializer(), t).encodeToByteArray())
    }
}

val Context.settingsDataStore: DataStore<AppSettings> by
dataStore(
    fileName = "settings.json",
    serializer = AppSettingsSerializer,
    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
)

@Singleton
class AppSettingsRepository @Inject constructor(@ApplicationContext val context: Context) {
    init {
        val dirs = context.getExternalFilesDirs(null)
        // TODO: switch to using storage manager for getting usable space
        dirs.sortBy { it.usableSpace }

        CoroutineScope(Dispatchers.Main).launch {
            setStorageDirectory(dirs[dirs.lastIndex].absolutePath)
        }
    }

    fun appSettingsFlow(): Flow<AppSettings> =
        context.settingsDataStore.data

    suspend fun getStorageDirectory(): String? {
        return context.settingsDataStore.data.firstOrNull()?.storageDirectory
    }

    suspend fun setStorageDirectory(
        newDir: String,
    ) {
        context.settingsDataStore.updateData { appSettings ->
            appSettings.copy(storageDirectory = newDir)
        }
    }

    suspend fun setDownloadInBackground(
        newValue: Boolean
    ) {
        if (newValue == false) {
            BackgroundDownloader.stopBackgroundDownloader(context)
        } else {
            BackgroundDownloader.startBackgroundDownloader(context)
        }
        context.settingsDataStore.updateData { appSettings ->
            appSettings.copy(downloadInBackground = newValue)
        }
    }

    suspend fun setNumberOfEpisodesToDownload(newValue: Int) {
        context.settingsDataStore.updateData { appSettings ->
            appSettings.copy(numberOfEpisodesToDownload = newValue)
        }
    }
}

@HiltViewModel
class AppSettingsViewModel @Inject constructor(
    private val appSettingsRepository: AppSettingsRepository,
    private val uiNotifier: UiNotifier,
): ViewModel() {

    val appSettings: StateFlow<AppSettings> = appSettingsRepository
        .appSettingsFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings.default
        )


    fun setStorageDirectory(newDir: String) {
        viewModelScope.launch {
            try {
                appSettingsRepository.setStorageDirectory(newDir)
            } catch (e: Exception) {
                uiNotifier.post("Could not set storage directory")
                Log.e("AppSettingsViewModel", "Could not set storage directory: $e")
            }
        }
    }

    fun setDownloadInBackground(newValue: Boolean) {
        viewModelScope.launch {
            try {
                appSettingsRepository.setDownloadInBackground(newValue)
            } catch (e: Exception) {
                uiNotifier.post("Could not set download in background")
                Log.e(this::class.simpleName, "could not set download in background: $e")
            }
        }
    }

    fun setNumberOfEpisodesToDownload(newValue: Int) {
        viewModelScope.launch {
            try {
                appSettingsRepository.setNumberOfEpisodesToDownload(newValue)
            } catch (e: Exception) {
                uiNotifier.post("Could not number of episodes to download")
                Log.e(this::class.simpleName, "could not set number of episodes to download: $e")
            }
        }
    }
}

