package com.EllisFrank.slippod.data

import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Delete
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.EllisFrank.slippod.ui.showMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object PodcastManager {
    private val subscribedPodcasts: SnapshotStateMap<String, Podcast> = mutableStateMapOf()
    private var db: AppDatabase? = null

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
         }
    }

    fun unsubscribe(url: String, context: Context) {
        val podcast = subscribedPodcasts[url]
            ?: throw IllegalStateException(
                "tried to unsubscribe from podcast that user is not subscribed to"
            )

        podcast.removeAllFiles()
        subscribedPodcasts.remove(url)
    }

    suspend fun initializePodcastManager(context: Context) {
        db =
            Room.databaseBuilder<AppDatabase>(context, "PodcastManagerDb")
                .setDriver(AndroidSQLiteDriver())
                .build()

        loadFromDataBase()
    }

    fun getPodcast(podcastUrl: String): Podcast? {
        return subscribedPodcasts[podcastUrl]
    }

    fun getSubscribedPodcasts(): List<Podcast> {
        return subscribedPodcasts.values.toList()
    }

    suspend fun loadFromDataBase() {
        db ?: throw IllegalStateException("db cannot be null when loading from database")

        for ((_, url) in db?.podcastDao()?.getAll().orEmpty()) {
            Log.d("PodcastManager", "adding url: $url from database")
            val podcast = Podcast(url)
            try {
                podcast.loadRssXml()
                subscribedPodcasts[podcast.url] = podcast
            } catch(e: Exception) {
                Log.e(
                    "PodcastManager",
                    "Could not load podcast with from files: ${e.message}"
                )
            }
        }
    }

    suspend fun saveToDatabase() {
        // This makes unsubscribes easier to handle but is inefficient
        // Without this, if a user unsubscribes from a podcast, it will reappear after closing and
        // opening the app
        // TODO: handle podcast unsubscribes more efficiently
        for (podcastRow in db?.podcastDao()?.getAll().orEmpty()) {
            db?.podcastDao()?.deleteAll(podcastRow)
        }

        for (podcast in subscribedPodcasts.values) {
            podcast.saveRssXml()
            db?.podcastDao()?.insertAll(podcast.toSqlRow())
        }
    }
}

@Database(entities = [PodcastRow::class], version = 1)
abstract class AppDatabase: RoomDatabase() {
    abstract fun podcastDao(): PodcastsDao
}

@Dao
interface PodcastsDao {
    @Query("SELECT * FROM PodcastRow")
    suspend fun getAll(): List<PodcastRow>

    @Query("SELECT * FROM PodcastRow WHERE podcastID IN (:podcastIDs)")
    suspend fun loadAllByIds(podcastIDs: Array<String>): List<PodcastRow>

    @Query(
        """
            SELECT * FROM PodcastRow
            WHERE url LIKE :url LIMIT 1
        """
    )
    suspend fun findByUrl(url: String): PodcastRow

    @Insert
    suspend fun insertAll(vararg podcasts: PodcastRow)

    @Delete
    suspend fun deleteAll(podcast: PodcastRow)
}