package com.ellisjfrank.slippod.data

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ellisjfrank.slippod.ui.UiNotifier
import com.prof18.rssparser.RssParser
import com.prof18.rssparser.model.RssChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.IOException
import java.security.MessageDigest

class PodcastDataSource (
    private val podcastUrl: String,
    private val fileStorageRepository: FileStorageRepository,
) {
    class HttpException(message: String? = null, cause: Throwable? = null) : Exception(message, cause)

    val rssFeedFileName = "rssfeed.xml"
    val podcastIdentifier = PodcastIdentifier(podcastUrl)

    suspend fun getRssXml(): String {
        var rssXml = getRssXmlFromStorage()
        if (rssXml == null) {
            rssXml = fetchRssXml()
        }

        return rssXml
    }

    // returns null if file doesn't exist
    suspend fun getRssXmlFromStorage(): String? {
        try {
            return fileStorageRepository.readFileString(
                OwnedFile(
                    podcastIdentifier.id,
                    rssFeedFileName
                )
            )
        } catch (e: Exception) {
            throw IOException("could not read rss xml file", e)
        }
    }

    suspend fun fetchRssXml(): String {
        val request = Request.Builder().url(podcastUrl).build()
        val response: Response
        try {
            response = OkHttpClient().newCall(request).execute()
        } catch(e: Exception) {
            throw IOException("could not get rss from url", e)
        }

        if (!response.isSuccessful) {
            throw HttpException("response indicated failure with code: $response.code")
        }

        val rssXml = response.body.string()

        saveRssXml(rssXml)

        return rssXml
    }

    suspend fun saveRssXml(xml: String) {
        try {
            fileStorageRepository.writeFile(
                OwnedFile(
                    podcastIdentifier.id,
                    rssFeedFileName,
                ),
                xml.byteInputStream()
            )
        } catch (e: Exception) {
            throw IOException("could not save rss xml", e)
        }
    }

    suspend fun getEpisodeFileState(episodeGuid: String): FileStorageRepository.FileState {
        return fileStorageRepository.getFileState(
            podcastIdentifier.id
        ) { fileName ->
            fileName.contains(episodeGuid)
        }
    }

    suspend fun clearPodcastFiles() {
        try {
            fileStorageRepository.removeFilesWithOwnerTag(podcastIdentifier.id)
        } catch(e: Exception) {
            throw IOException("could not remove all files", e)
        }
    }

    suspend fun downloadToFile(
        url: String,
        fileName: String,
        onBufferWrite: suspend (totalBytes: Int, totalBytesWritten: Int) -> Unit = {_,_->{}},
    ) {
        val request = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", "Mozilla/4.0") // needed, otherwise some links that redirect won't work
            .build()

        val response: Response

        try {
            response = OkHttpClient().newCall(request).execute()
        } catch (e: Exception) {
            throw IOException("could not execute request", e)
        }

        if (!response.isSuccessful) {
            throw HttpException("response indicated failure with code: ${response.code}")
        }

        val contentType = response.headers["content-type"]
            ?: throw HttpException("server did not provide content type")


        val fileExtension = fileExtensionFromContentType(contentType)
        val contentLength = getContentLength(response) ?: 0
        if (contentLength == 0) {
            Log.e("PodcastDataSource", "could not get content length")
        }

        var totalBytesRead = 0
        fileStorageRepository.writeFile(
            OwnedFile(podcastIdentifier.id, "$fileName$fileExtension"),
            response.body.byteStream(),
            onBufferWrite = { bytesRead ->
                totalBytesRead += bytesRead

                onBufferWrite(contentLength, totalBytesRead)
            },
        )
    }

    suspend fun getEpisodeUriIfExists(episodeGuid: String): Uri? {
        val file = fileStorageRepository.getFileIfExists(ownerTag = PodcastIdentifier(podcastUrl).id) { file ->
            Log.d("PodcastDataSource", "checking if file named ${file.name} contains guid ${episodeGuid}")
            file.name.contains(episodeGuid)
        }

        return file?.toUri()
    }

    private fun getContentLength(response: Response): Int? {
        val contentLengthStr = response.headers["content-length"]
        var contentLength: Int? = null
        try {
            contentLength = contentLengthStr.orEmpty().toInt()
        } catch(_: Exception) {
            Log.w(
                "Podcast",
                "could not convert content-length into int, content-length: $contentLengthStr"
            )
        }

        return contentLength
    }

    private fun fileExtensionFromContentType(contentType: String): String {
        val extension = when (contentType) {
            "audio/mpeg" -> ".mp3"
            "audio/m4a" -> ".m4a"
            "audio/aac" -> ".aac"
            "audio/mp4" -> ".mp4"
            "audio/webm" -> ".webm"
            "image/jpeg" -> ".jpeg"
            "image/png" -> ".png"
            else -> throw IllegalStateException("File type not supported 'content-type=$contentType'")
        }

        return extension
    }
}

class PodcastRepository private constructor(
    val url: String,
    // TODO these 2 vars might need a mutex because they get accessed from both IO and Main
    // If suspicious race conditions pop up, this could be the cause
    // I'd rather not use a mutex if I don't have to though
    var cachedRssXml: String,
    var rssChannel: RssChannel,
    val podcastDataSource: PodcastDataSource,
    val context: Context,
) {
    class RssException(message: String? = null, cause: Throwable? = null) : Exception(message, cause)

    // Key: Episode GUID
    private val episodeStates = mutableMapOf<String, MutableStateFlow<EpisodeState>>()
    private val episodeStatesMutex = Mutex()

    companion object {
        suspend operator fun invoke(
            url: String,
            fileStorageRepository: FileStorageRepository,
            context: Context
        ): PodcastRepository {
            val dataSource = PodcastDataSource(url, fileStorageRepository)
            val rssXml = dataSource.getRssXml()
            val rssParser = RssParser()
            val rssChannel = rssParser.parse(rssXml)

            return PodcastRepository(
                url,
                cachedRssXml = rssXml,
                rssChannel,
                podcastDataSource = dataSource,
                context
            )
        }
    }

    suspend fun updateRssChannel() {
        updateChannelFromRSS(podcastDataSource.fetchRssXml())
        Log.d("Podcast", "got rss feed with title: ${rssChannel.title}")
    }

    suspend fun updateChannelFromRSS(xml: String) {
        val rssParser = RssParser()
        try {
            rssChannel = rssParser.parse(xml)
            cachedRssXml = xml
        } catch(e: Throwable) {
            throw RssException("xml was not valid RSS/XML", e)
        }
    }

    suspend fun downloadEpisode(
        index: Int,
    ) {
        val episode = rssChannel.items[index]

        val audioUrl = episode.audio
            ?: throw IllegalStateException("Audio url at index specified is null")

        val episodeGuid = episode.guid
            ?: throw IllegalStateException("episode has no GUID")

        Log.d("Podcast", "Attempting to download episode from url: $audioUrl")

        podcastDataSource.downloadToFile(
            url = audioUrl,
            fileName = episodeGuid,
        ) { totalBytes, totalBytesWritten ->
            episodeStatesMutex.withLock {
                episodeStates[episodeGuid]?.tryEmit(
                    EpisodeState(
                        downloadState = EpisodeDownloadState.DOWNLOADING,
                        downloadProgress = EpisodeDownloadProgress(totalBytes, totalBytesWritten)
                    )
                )
            }
        }

        val fileUri = podcastDataSource.getEpisodeUriIfExists(episodeGuid)
            ?: throw IllegalStateException("could not get file uri")

        episodeStatesMutex.withLock {
            episodeStates[episodeGuid]?.tryEmit(
                EpisodeState(
                    downloadState = EpisodeDownloadState.DOWNLOADED,
                    fileUri = fileUri
                )
            )
        }
    }

    suspend fun clearPodcastFiles() = podcastDataSource.clearPodcastFiles()

    suspend fun getEpisodeState(episodeIndex: Int): StateFlow<EpisodeState> {
        val episodeGuid = rssChannel.items.getOrNull(episodeIndex)?.guid
            ?: throw IllegalArgumentException("no episode with index $episodeIndex or episode is missing guid")

        val episodeState = episodeStatesMutex.withLock {
            if (episodeStates[episodeGuid] == null) {
                episodeStates[episodeGuid] = MutableStateFlow(createEpisodeState(episodeIndex))
            }
            episodeStates[episodeGuid]!!
        }

        return episodeState
    }

    private suspend fun createEpisodeState(episodeIndex: Int): EpisodeState {
        val episodeGuid = rssChannel.items.getOrNull(episodeIndex)?.guid
            ?: throw IllegalArgumentException("no episode with index $episodeIndex or episode is missing guid")

        val fileState = podcastDataSource.getEpisodeFileState(episodeGuid)

        return when (fileState) {
            FileStorageRepository.FileState.EXISTS -> {
                val fileUri = podcastDataSource.getEpisodeUriIfExists(episodeGuid)
                EpisodeState(
                    EpisodeDownloadState.DOWNLOADED,
                    fileUri = fileUri,
                    isLoading = false,
                )
            }
            else -> EpisodeState(isLoading = false)
        }
    }
}

data class EpisodeState(
    val downloadState: EpisodeDownloadState = EpisodeDownloadState.NOT_DOWNLOADED,
    val downloadProgress: EpisodeDownloadProgress = EpisodeDownloadProgress(),
    val fileUri: Uri? = null,
    val isLoading: Boolean = true,
)

data class EpisodeDownloadProgress(var totalBytes: Int = 0, var totalBytesWritten: Int = 0)

enum class EpisodeDownloadState {
    NOT_DOWNLOADED,
    DOWNLOADED,
    DOWNLOADING
}

// Podcasts are identified by the Sha-256 hash of their url
// The reason for using the hash instead of just the url is so that it can be used in filenames
class PodcastIdentifier private constructor(
    val id: String,
) {
    companion object {
        operator fun invoke(url: String): PodcastIdentifier {
            val md = MessageDigest.getInstance("SHA-256")
            val hash = md.digest(url.toByteArray())
            val hashStr = hash.toHexString()

            return PodcastIdentifier(hashStr)
        }
    }
}

data class PodcastState(
    val rssChannel: RssChannel? = null,
    val url: String? = null,
    val isLoading: Boolean = true,
)

class PodcastViewModel(
    private val podcastRepository: PodcastRepository,
    private val uiNotifier: UiNotifier,
): ViewModel() {
    private val _podcastState = MutableStateFlow(PodcastState())
    val podcastState = _podcastState.asStateFlow()

    init {
        CoroutineScope(Dispatchers.IO).launch {
            updateState()
        }
    }

    fun refresh() {
        uiNotifier.post("Refreshing...")
        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            try {
                podcastRepository.updateRssChannel()
                updateState()
                uiNotifier.post("Refreshed")
            } catch (e: Exception) {
                uiNotifier.post("Could not refresh (do you have internet?)")
                Log.e("PodcastViewModel", "could not update rss channel: $e")
            }
        }
    }

    // TODO: possibly move episode logic to it's own EpisodeViewModel
    fun getEpisodeState(episodeIndex: Int): StateFlow<EpisodeState> {
        val episodeState = MutableStateFlow(EpisodeState())

        viewModelScope.launch {
            podcastRepository.getEpisodeState(episodeIndex).collect { blockingEpisodeState ->
                episodeState.tryEmit(blockingEpisodeState)
            }
        }

        return episodeState
    }

    fun downloadEpisode(index: Int) {
        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            try {
                podcastRepository.downloadEpisode(index)
                val title = podcastRepository.rssChannel.items[index].title
                uiNotifier.post("Downloaded $title")
            } catch (e: Exception) {
                uiNotifier.post("Could not download episode (do you have internet?)")
                Log.e("PodcastViewModel", "could not download episode: $e")
            }
        }
    }

    private suspend fun updateState() {
        _podcastState.emit(
            PodcastState(
                podcastRepository.rssChannel,
                podcastRepository.url,
                false,
            )
        )
    }
}