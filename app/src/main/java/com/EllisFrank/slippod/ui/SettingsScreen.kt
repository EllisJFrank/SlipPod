package com.EllisFrank.slippod.ui

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.EllisFrank.slippod.data.AppSettings
import com.EllisFrank.slippod.ui.commonui.ListButton
import com.EllisFrank.slippod.ui.commonui.ListRow
import com.EllisFrank.slippod.ui.commonui.ListScreen
import com.EllisFrank.slippod.ui.commonui.ListText
import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data object SettingsScreen: NavKey

@Composable
fun Settings(backStack: NavBackStack<NavKey>) {
    ListScreen("Settings") {
        ListButton("Pick Storage Folder") {
            backStack.add(PickStorageScreen)
        }
    }
}

@Serializable
data object PickStorageScreen: NavKey


@Composable
fun PickStorage(backStack: NavBackStack<NavKey>, context: Context) {
    ListScreen("Pick Storage Folder") {
        LazyColumn() {
            val dirs = context.getExternalFilesDirs(null)

            items(dirs) { dir ->
                ListRow(
                    modifier = Modifier
                        .clickable(onClick = {
                            if (AppSettings.getStorageDirectory() == null) {
                                AppSettings.setStorageDirectory(dir, true)
                                backStack.removeAt(backStack.lastIndex)
                            } else {
                                backStack.add(MoveStorageScreen(dir.absolutePath))
                            }
                        })
                ) {
                    if (AppSettings.getStorageDirectory() == dir) {
                        Text(
                            text = dir.absolutePath,
                            fontSize = 12.sp,
                            modifier = Modifier.background(MaterialTheme.colorScheme.primaryFixedDim)
                        )
                    } else {
                        Text(
                            text = dir.absolutePath,
                            fontSize = 12.sp,
                        )
                    }
                }
                ListRow {
                    val usableSpace = Formatter.formatFileSize(context, dir.usableSpace)
                    val totalSize = Formatter.formatFileSize(context, dir.totalSpace)

                    var message = "$usableSpace available out of $totalSize"

                    if (AppSettings.getStorageDirectory() == dir) {
                        message += " (selected)"
                    }

                    Text(message)
                }

            }
        }
    }
}

@Serializable
data class MoveStorageScreen(var newDir: String): NavKey

@Composable
fun MoveStorage(backStack: NavBackStack<NavKey>, newDir: String) {
    ListScreen("Pick Storage Folder") {
        ListText("Copy all content from previous storage folder to new folder?")
        ListText(
            "Selecting no will result in losing all previous downloads",
            fontSize = 12.sp,
            modifier = Modifier
        )
        ListButton("Yes") {
            val (filesCopied, totalFiles) = AppSettings.setStorageDirectory(File(newDir), true)

            filesCopied
                ?: throw IllegalStateException("filesCopied cannot be null when setting storage directory with copyFiles = true")

            totalFiles
                ?: throw IllegalStateException("totalFiles cannot be null when setting storage directory with copyFiles = true")

            backStack.add(MovingStorageScreen(filesCopied, totalFiles))
        }
        ListButton("No") {
            AppSettings.setStorageDirectory(File(newDir), false)
        }
    }
}

@Serializable
data class MovingStorageScreen(val filesCopied: MutableIntState, val totalFiles: MutableIntState): NavKey

@Composable
fun MovingStorage(backStack: NavBackStack<NavKey>, filesCopied: MutableIntState, totalFiles: MutableIntState) {
    ListScreen("Copying Files to New Directory") {
        ListText("Copied ${filesCopied.intValue} out of ${totalFiles.intValue} files to new directory")
        if ( filesCopied.intValue >= totalFiles.intValue ) {
            ListButton("Ok") {
                backStack.removeAt(backStack.lastIndex)
                backStack.removeAt(backStack.lastIndex)
            }
        }
    }
}