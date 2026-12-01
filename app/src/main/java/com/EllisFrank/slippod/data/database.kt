package com.EllisFrank.slippod.data

import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.EllisFrank.slippod.player.AudioPlayerDao
import com.EllisFrank.slippod.player.AudioPlayerRow
import com.google.android.datatransport.runtime.dagger.Module


@Database(entities = [PodcastRow::class, AudioPlayerRow::class], version = 1)
abstract class AppDatabase: RoomDatabase() {
    abstract fun podcastsDao(): PodcastsDao
    abstract fun audioPlayerDao(): AudioPlayerDao
}