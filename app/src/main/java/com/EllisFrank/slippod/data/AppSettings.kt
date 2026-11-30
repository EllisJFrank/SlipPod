package com.EllisFrank.slippod.data

import android.content.Context
import android.util.Log
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import com.EllisFrank.slippod.ui.showMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.io.File
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.copyToRecursively

@Serializable
object AppSettings {
    private var storageDirectory: File? = null
    private var settingsDao: AppSettingsDao? = null

    // TODO: make this function not garbage
    @OptIn(ExperimentalPathApi::class)
    fun setStorageDirectory(newDir: File, copyFiles: Boolean): Pair<MutableIntState?, MutableIntState?> {
        // If a fileDirectory was chosen before, move all files over to new directory
        if (storageDirectory != null && copyFiles) {
            val filesCopied = mutableIntStateOf(0)
            val totalFiles = mutableIntStateOf(0)

            CoroutineScope(Dispatchers.IO).launch {
                var newDirPath = newDir.toPath()
                for (file in newDir.listFiles().orEmpty()) {
                    file.deleteRecursively()
                }

                var currentDirPath = storageDirectory?.toPath()

                totalFiles.intValue = storageDirectory?.walkTopDown().orEmpty().toList().size

                currentDirPath?.copyToRecursively(
                    target = newDirPath,
                    followLinks = true,
                    copyAction = { source, target ->
                        val result = source.copyToIgnoringExistingDirectory(target, followLinks = true)

                        filesCopied.intValue += 1

                        Log.d("AppSettings", "Copied file $filesCopied out of $totalFiles")

                        result
                    }
                )

                for (file in storageDirectory?.listFiles().orEmpty()) {
                    file.deleteRecursively()
                }

                Log.d("AppSettings", "Setting new storage directory")
                storageDirectory = newDir
            }

            return Pair(filesCopied, totalFiles)
        } else {
            storageDirectory = newDir
        }

        return Pair(null, null)
    }

    suspend fun loadSettings(context: Context) {
        settingsDao
            ?: throw IllegalStateException(
                "cannot load settings from database if settingsDao is null"
            )

        // set default settings first, so that any settings missed by the database will just be set
        // to default
        setDefaultSettings(context)

        val settings = settingsDao?.loadAllByNames(arrayOf(
            "storageDirectory"
        )) ?: throw Exception("could not load settings from database")

        for ((settingName, setting) in settings) {
            when(settingName) {
                "storageDirectory" -> {
                    Log.d("AppSettings", "setting storageDirectory to $setting")
                    storageDirectory = File(setting)
                }
            }
        }
    }

    suspend fun saveToDatabase() {
        // Delete all current rows
        for (settingsRow in settingsDao?.getAll().orEmpty()) {
            settingsDao?.deleteAll(settingsRow)
        }

        val storageDirectoryRow = SettingsRow(
            settingName = "storageDirectory",
            setting = storageDirectory?.absolutePath.orEmpty()
        )

        settingsDao?.insertAll(storageDirectoryRow)
    }

    fun clearStorage(context: Context): Pair<MutableIntState?, MutableIntState?> {
        if (storageDirectory == null) {
            showMessage("Must select storage before clearing storage", context)
            return Pair(null, null)
        }

        val filesDeleted = mutableIntStateOf(0);
        val totalFiles = mutableIntStateOf(0);

        CoroutineScope(Dispatchers.IO).launch {
            // Removing 1 for the "files" directory which won't get deleted
            totalFiles.intValue = storageDirectory?.walkTopDown().orEmpty().toList().size - 1

            for (file in storageDirectory?.walkBottomUp().orEmpty()) {
                if (file.path == storageDirectory?.path) {
                    continue
                }

                file.delete()
                filesDeleted.intValue++
            }

            showMessage("Cleared Storage", context)
        }

        return Pair(filesDeleted, totalFiles)
    }

    fun getStorageDirectory(): File? {
        return storageDirectory
    }

    // Picks default settings
    suspend fun initializeSettings(dao: AppSettingsDao, context: Context) {
        settingsDao = dao
        loadSettings(context)
    }

    fun setDefaultSettings(context: Context) {
        // Pick file directory if only one is available
        val dirs = context.getExternalFilesDirs(null)

        // Auto pick storage directory with most free space
        dirs.sortBy { it.usableSpace }
        storageDirectory = dirs[dirs.lastIndex]
    }
}

@Entity
data class SettingsRow(
    @PrimaryKey val settingName: String,
    @ColumnInfo(name = "setting") val setting: String,
)

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM SettingsRow")
    suspend fun getAll(): List<SettingsRow>

    @Query("SELECT * FROM SettingsRow WHERE settingName IN (:settingNames)")
    suspend fun loadAllByNames(settingNames: Array<String>): List<SettingsRow>

    @Insert
    suspend fun insertAll(vararg settings: SettingsRow)

    @Delete
    suspend fun deleteAll(settingsRow: SettingsRow)
}