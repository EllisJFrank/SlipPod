package com.EllisFrank.slippod.data

import android.content.Context
import android.util.Log
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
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

    fun saveSettings() {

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
    fun initializeSettings(context: Context) {
        setDefaultSettings(context)
    }

    fun setDefaultSettings(context: Context) {
        // Pick file directory if only one is available
        val dirs = context.getExternalFilesDirs(null)

        // Auto pick storage directory with most free space
        dirs.sortBy { it.usableSpace }
        storageDirectory = dirs[dirs.lastIndex]
    }
}