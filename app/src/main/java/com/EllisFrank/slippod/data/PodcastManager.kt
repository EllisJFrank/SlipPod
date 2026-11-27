package com.EllisFrank.slippod.data

import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.EllisFrank.slippod.ui.showMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object PodcastManager {
    private val subscribedPodcasts: SnapshotStateMap<String, Podcast> = mutableStateMapOf()

    class PodcastError(message: String? = null, cause: Throwable? = null): Exception(message, cause)

     fun subscribe(url: String, context: Context) {
         if (subscribedPodcasts.containsKey(url)) {
             showMessage("Podcast already added", context)
             return
         }

         showMessage("Adding Podcast", context)

         CoroutineScope(Dispatchers.IO ).launch {
             val podcast = Podcast(url)
             try {
                 podcast.updateRssChannel()
                 subscribedPodcasts[url] = podcast
                 showMessage("Added ${podcast.getTitle().orEmpty()} to subscriptions", context)
             } catch(e: Exception) {
                 showMessage("Could not add podcast", context)
                 Log.e("PodcastManager", "Could not add podcast: $e}")
             }

             try {
                 podcast.updateImage(context)
             } catch(e: Exception) {
                 Log.e("PodcastManager", "Could not add image to podcast: $e")
             }
         }
    }

    fun getPodcast(podcastUrl: String): Podcast? {
        return subscribedPodcasts[podcastUrl]
    }

    fun getSubscribedPodcasts(): List<Podcast> {
        return subscribedPodcasts.values.toList()
    }
}