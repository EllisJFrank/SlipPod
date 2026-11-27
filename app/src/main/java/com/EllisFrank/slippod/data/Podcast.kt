package com.EllisFrank.slippod.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.ImageBitmap
import com.EllisFrank.slippod.ui.showMessage
import com.prof18.rssparser.RssParser
import com.prof18.rssparser.model.RssChannel
import com.prof18.rssparser.model.RssItem
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.net.URL
import java.security.MessageDigest
import kotlin.text.orEmpty


class Podcast(
    val url: String
) {
    class RssException(message: String? = null, cause: Throwable? = null) : Exception(message, cause)
    class HttpException(message: String? = null, cause: Throwable? = null) : Exception(message, cause)


    var latestRssXml: String? = null
    var rssChannel: RssChannel? = null
    var image: Bitmap? = null
    var imageFileName: String? = null

    // Map of all downloaded episodes, key = GUID, value = filename
    val downloadedEpisodes: MutableMap<String, String> = mutableMapOf()

    suspend fun updateRssChannel() {
        val request = Request.Builder().url(url).build()
        val response: Response
        try {
            response = OkHttpClient().newCall(request).execute()
        } catch(e: Throwable) {
            throw HttpException("Could not execute request for RSS feed", e)
        }

        updateChannelFromRSS(response.body.string())
        Log.d("Podcast", "got rss feed with title: ${rssChannel?.title}")
    }

    private suspend fun updateChannelFromRSS(xml: String) {
        val rssParser = RssParser()
        try {
            rssChannel = rssParser.parse(xml)
            latestRssXml = xml
        } catch(e: Throwable) {
            throw RssException("response was not valid RSS/XML", e)
        }
    }

     fun updateImage(context: Context) {
         rssChannel
             ?: throw IllegalStateException("rssChannel cannot be null")
         val fileName = "${podcastIdentifier()}-coverimage"
         val url = rssChannel?.image?.url
              ?: throw IllegalStateException("rssChannel has no image (or image url")

         val fileNameWithExtension = downloadToFile(URL(url), fileName, context)

         imageFileName = fileNameWithExtension

         image = BitmapFactory.decodeFile("${context.filesDir}/$imageFileName")
             ?: throw IllegalStateException("image could not de decoded into bitmap")
    }


    fun isEpisodeDownloaded(index: Int): Boolean {
        return isEpisodeDownloaded(getGuidFromIndex(index))
    }

    fun isEpisodeDownloaded(guid: String): Boolean {
        return downloadedEpisodes.contains(guid)
    }

    fun getGuidFromIndex(index: Int): String {
        rssChannel
            ?: throw IllegalStateException("rssChannel cannot be null (run updateRssChannel first)")

        val episode = rssChannel?.items[index]
            ?: throw IllegalArgumentException("no episode with index $index")

        val guid = episode.guid
            ?: throw IllegalStateException("episode has no guid")

        return guid
    }

    fun episodeCount(): Int {
        rssChannel
            ?: throw IllegalStateException("rssChannel cannot be null (run updateRssChannel first)")
        val count = rssChannel?.items?.size
            ?: throw IllegalStateException("size is null")

        return count
    }
    fun getEpisode(index: Int): RssItem? {
        rssChannel
            ?: throw IllegalStateException("rssChannel cannot be null (run updateRssChannel first)")

        val episode = rssChannel?.items[index]
        return episode
    }

    fun getTitle(): String? {
        rssChannel
            ?: throw IllegalStateException("rssChannel cannot be null (run updateRssChannel first)")

        return rssChannel?.title
    }

    suspend fun downloadEpisode(index: Int, progress: MutableFloatState, context: Context) {
        rssChannel
            ?: throw IllegalStateException("rssChannel cannot be null (run updateRssChannel first)")

        val episode = rssChannel?.items[index]
            ?: throw IllegalArgumentException("no episode with index $index")

        val audioUrl = URL(episode.audio
            ?: throw IllegalStateException("Audio url at index specified is null"))

        val guid = episode.guid
            ?: throw IllegalStateException("Episode has no guid")

        val fileName = "${podcastIdentifier()}.${guid}"

        Log.d("Podcast", "Attempting to download episode from url: $audioUrl")

        val fileNameWithExtension = downloadToFile(audioUrl, fileName, context, progress)

        downloadedEpisodes[guid] = fileNameWithExtension
        showMessage("Successfully downloaded ${episode.title}", context)
    }

    // Downloads a file and returns the file name (with extension)
    private fun downloadToFile(
        url: URL,
        fileName: String,
        context: Context,
        progress: MutableFloatState = mutableFloatStateOf(0f),
    ): String {
        val request = Request
            .Builder()
            .get()
            .url(url)
            .header("User-Agent", "Mozilla/4.0") // needed, otherwise some links that redirect won't work
            .build()
        val client = OkHttpClient()

        Log.d("Podcast", "attempting to download to file from: $url")

        val response: Response

        try {
            response = client.newCall(request).execute()
        } catch(e: Exception) {
            throw HttpException("Could not download file", e)
        }

        if (!response.isSuccessful) {
            throw HttpException("File download response indicated failure with code: ${response.code} and body: ${response.body.string()}")
        }

        Log.d("Podcast", "headers: ${response.headers}")

        val contentType = response.headers["content-type"]
            ?: throw IllegalStateException("server did not provide content-type")
        val fileExtension = fileExtensionFromContentType(contentType)
        val fileNameWithExtension = "$fileName$fileExtension"

        val file = context.openFileOutput(fileNameWithExtension, Context.MODE_PRIVATE)

        val responseStream = response.body.byteStream()
        val contentLength = getContentLength(response)
        val buffer = ByteArray(8 * 1024)
        var totalBytesRead = 0

        while (true) {
            val bytesRead = responseStream.read(buffer, 0, 8 * 1024)
            totalBytesRead += bytesRead

            if (contentLength != null) {
                progress.floatValue = totalBytesRead.toFloat() / contentLength.toFloat() * 100
            }

            if (bytesRead == -1) {
                break
            }

            file.write(buffer, 0, bytesRead)
        }
        response.close()

        return fileNameWithExtension
    }

    private fun getContentLength(response: Response): Int? {
        var contentLengthStr = response.headers["content-length"]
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

    fun getEpisodeFileName(index: Int): String {
        rssChannel
            ?: throw IllegalStateException("rssChannel cannot be null (run updateRssChannel first)")

        val episode = rssChannel?.items[index]
            ?: throw IllegalArgumentException("no episode with index $index exists")

        var fileName = downloadedEpisodes[episode.guid]
            ?: throw IllegalArgumentException("episode with index $index is not downloaded")

        return fileName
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

    // The identifier for each podcast is the sha256 hash of it's url.
    // This ensures each podcast will have its own ID even in the case of 2 identically titled podcasts
    // The hashed identifier gets used for filenames, or any case where the plain URL isn't suitable
    private fun podcastIdentifier(): String {
        val md = MessageDigest.getInstance("SHA-256")
        val hash = md.digest(url.toByteArray())
        val hashStr = hash.toHexString()

        return hashStr
    }
}