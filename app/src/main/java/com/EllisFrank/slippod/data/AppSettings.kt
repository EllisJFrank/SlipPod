package com.EllisFrank.slippod.data

import android.content.Context
import android.util.Log
import androidx.compose.runtime.IntState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.copyToRecursively
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityComponent
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlinx.coroutines.runBlocking

@Serializable
data class AppSettings(
    val storageDirectory: String?
) {
    companion object {
        val default = AppSettings(
            storageDirectory = null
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
        dirs.sortBy { it.usableSpace }

        CoroutineScope(Dispatchers.Main).launch {
            setStorageDirectory(dirs[dirs.lastIndex].absolutePath)
        }
    }

    fun appSettingsFlow(): Flow<AppSettings> =
        context.settingsDataStore.data

    // TODO: convert to state flow
    fun getStorageDirectory(): String? {
        // Yes it blocks the thread, but everytime this function is called,
        // storageDirectory is needed immediately
        val dir = runBlocking {
            return@runBlocking context.settingsDataStore.data.firstOrNull()?.storageDirectory
        }

        return dir
    }

    suspend fun setStorageDirectory(
        newDir: String,
    ) {
        context.settingsDataStore.updateData { appSettings ->
            appSettings.copy(storageDirectory = newDir)
        }
    }
}

@HiltViewModel
class AppSettingsViewModel @Inject constructor(
    private val appSettingsRepository: AppSettingsRepository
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
            appSettingsRepository.setStorageDirectory(newDir)
        }
    }
}

