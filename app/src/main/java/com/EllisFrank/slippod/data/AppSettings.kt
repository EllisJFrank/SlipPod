package com.EllisFrank.slippod.data

import android.content.Context
import android.os.storage.StorageManager
import android.util.Log
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.io.File
import java.nio.file.Path
import kotlin.io.path.CopyActionResult
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.absolutePathString
import kotlin.io.path.copyToRecursively
import kotlin.io.path.deleteRecursively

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

    fun getStorageDirectory(): File? {
        return storageDirectory
    }

    // Picks default settings
    fun initializeSettings(context: Context) {
        // Pick file directory if only one is available
        val dirs = context.getExternalFilesDirs(null)

        // Auto pick storage directory with most free space
        dirs.sortBy { it.usableSpace }
        storageDirectory = dirs[dirs.lastIndex]
    }
}