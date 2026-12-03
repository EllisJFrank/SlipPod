package com.EllisFrank.slippod.data

import androidx.compose.runtime.mutableFloatStateOf
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking

import org.junit.Test
import org.junit.runner.RunWith

import org.junit.Assert.*

/**
 * Instrumented test, which will execute on an Android device.
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
@RunWith(AndroidJUnit4::class)
class PodcastTest {
    @Test
    fun useAppContext() {
        // Context of the app under test.
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.EllisFrank.slippod", appContext.packageName)
    }

    @Test
    fun canSubscribeToPodcast() {
        val podcast = getUpdatedPodcast()

        assertEquals("What Is Music?: A Music Podcast About Music", podcast.getTitle())
    }

    @Test
    fun canDownloadEpisode() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val podcast = getUpdatedPodcast()

        runBlocking { podcast.downloadEpisode(0, progress = mutableFloatStateOf(0f), context) }
    }

    fun getPodcast(): PodcastRepository {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        val podcast = PodcastRepository("https://rss.buzzsprout.com/813801.rss")
        return podcast
    }

    fun getUpdatedPodcast(): PodcastRepository {
        val podcast = getPodcast()
        runBlocking { podcast.updateRssChannel() }
        return podcast
    }
}