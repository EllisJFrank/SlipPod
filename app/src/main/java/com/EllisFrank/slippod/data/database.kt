package com.EllisFrank.slippod.data

import androidx.room3.Database
import androidx.room3.RoomDatabase


@Database(entities = [PodcastRow::class, SettingsRow::class], version = 1)
abstract class AppDatabase: RoomDatabase() {
    abstract fun podcastsDao(): PodcastsDao
    abstract fun settingsDao(): AppSettingsDao
}