package com.EllisFrank.slippod.ui

import android.content.Context
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.EllisFrank.slippod.data.AppSettings
import com.EllisFrank.slippod.data.AppSettingsViewModel
import com.EllisFrank.slippod.data.DeleteAllFilesProgress
import com.EllisFrank.slippod.data.FileStorageViewModel
import com.EllisFrank.slippod.data.MoveStorageProgress
import com.EllisFrank.slippod.player.SleepTimer
import com.EllisFrank.slippod.ui.commonui.ListButton
import com.EllisFrank.slippod.ui.commonui.ListRow
import com.EllisFrank.slippod.ui.commonui.ListScreen
import com.EllisFrank.slippod.ui.commonui.ListText
import com.EllisFrank.slippod.ui.commonui.ListTextField
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data object SettingsScreen: NavKey

@Composable
fun Settings(backStack: NavBackStack<NavKey>) {
    ListScreen("Settings") {
        ListButton("Storage") {
            backStack.add(StorageScreen)
        }
        ListButton("Sleep Timer") {
            backStack.add(SleepTimerScreen)
        }
    }
}

@Serializable
data object StorageScreen: NavKey

@Composable
fun Storage(backStack: NavBackStack<NavKey>) {
    ListScreen("Storage") {
        ListButton("Pick Storage") { backStack.add(PickStorageScreen) }
        ListButton("Clear Storage") { backStack.add(ClearStorageScreen) }
    }
}

@Serializable
data object PickStorageScreen: NavKey

@Composable
fun PickStorage(
    backStack: NavBackStack<NavKey>,
    context: Context,
    appSettingsViewModel: AppSettingsViewModel = viewModel(),
    ) {
    ListScreen("Pick Storage Folder") {
        val appSettings = appSettingsViewModel.appSettings.collectAsStateWithLifecycle()

        LazyColumn() {
            // Potentially blocking, should probably be accessed through a view model, but whatever
            val dirs = context.getExternalFilesDirs(null)

            items(dirs) { dir ->
                ListRow(
                    modifier = Modifier
                        .clickable(onClick = {
                            backStack.add(MoveStorageScreen(dir.absolutePath))
                        })
                ) {
                    Text(
                        text = dir.absolutePath,
                        fontSize = 12.sp,
                    )
                }
                ListRow {
                    val usableSpace = Formatter.formatFileSize(context, dir.usableSpace)
                    val totalSize = Formatter.formatFileSize(context, dir.totalSpace)

                    var message = "$usableSpace available out of $totalSize"

                    if (appSettings.value.storageDirectory == dir.absolutePath) {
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
fun MoveStorage(
    backStack: NavBackStack<NavKey>,
    newDir: String,
    appSettingsViewModel: AppSettingsViewModel = viewModel(),
    fileStorageViewModel: FileStorageViewModel = viewModel(),
) {
    ListScreen("Pick Storage Folder") {
        ListText("Copy all content from previous storage folder to new folder?")
        ListText(
            "Selecting no will result in losing all previous downloads",
            fontSize = 12.sp,
            modifier = Modifier
        )
        ListButton("Yes") {
            val oldDir = appSettingsViewModel.appSettings.value.storageDirectory
                ?: throw IllegalStateException("appSettings.StorageDirectory is null")

            val flow = fileStorageViewModel.moveStorage(oldDir, newDir)
            appSettingsViewModel.setStorageDirectory(newDir)

            backStack.add(MovingStorageScreen(flow))
        }
        ListButton("No") {
            fileStorageViewModel.deleteAllFiles()
            appSettingsViewModel.setStorageDirectory(newDir)
            backStack.removeAt(backStack.lastIndex)
        }
    }
}

@Serializable
data class MovingStorageScreen(val filesCopiedFlow: StateFlow<MoveStorageProgress>): NavKey

@Composable
fun MovingStorage(backStack: NavBackStack<NavKey>, moveStorageProgressState: StateFlow<MoveStorageProgress>) {
    ListScreen("Copying Files to New Directory") {
        val moveStorageProgress by moveStorageProgressState.collectAsStateWithLifecycle()

        ListText("Copied ${moveStorageProgress.filesMoved} out of ${moveStorageProgress.totalFiles} files to new directory")
        if ( moveStorageProgress.filesMoved >= moveStorageProgress.totalFiles ) {
            ListButton("Ok") {
                backStack.removeAt(backStack.lastIndex)
                backStack.removeAt(backStack.lastIndex)
            }
        }
    }
}

@Serializable
data object ClearStorageScreen: NavKey

@Composable
fun ClearStorage(
    backStack: NavBackStack<NavKey>,
    fileStorageViewModel: FileStorageViewModel = viewModel()
) {
    ListScreen("Clear Storage") {
        ListText("Are you sure you want to clear all storage?")
        ListButton("Yes") {
            val deleteAllFilesProgress = fileStorageViewModel.deleteAllFiles()

            backStack.add(ClearStorageLoadingScreen(deleteAllFilesProgress))
        }
        ListButton("No") { backStack.removeAt(backStack.lastIndex) }
    }
}

@Serializable
data class ClearStorageLoadingScreen(
    val deleteAllFilesProgress: StateFlow<DeleteAllFilesProgress>,
): NavKey

@Composable
fun ClearStorageLoading(
    backStack: NavBackStack<NavKey>,
    deleteAllFilesProgress: StateFlow<DeleteAllFilesProgress>,
) {
    ListScreen("Clear Storage") {
        val progress by deleteAllFilesProgress.collectAsStateWithLifecycle()
        ListText("Clearing Storage")
        ListText("Cleared ${progress.filesDeleted} out of ${progress.totalFiles} files")
        if (progress.filesDeleted >= progress.totalFiles) {
            ListButton("Ok") {
                backStack.removeAt(backStack.lastIndex)
                backStack.removeAt(backStack.lastIndex)
            }
        }
    }
}

@Serializable
data object SleepTimerScreen: NavKey

@Composable
fun SleepTimer(context: Context) {
    ListScreen("Sleep Timer") {
        ListText("Set Timer (Minutes)")

        val textField = rememberTextFieldState()

        ListTextField(
            textField,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        ListButton("Set") {
            if (textField.text.toString().isEmpty()) {
                showMessage("Must set a number to start sleep timer", context)
                return@ListButton
            }

            val timeInSeconds = textField.text.toString().toInt() * 60

            SleepTimer.start(timeInSeconds)
        }

        ListButton("Cancel") {
            SleepTimer.cancel()
        }

        if (SleepTimer.isActive.value) {
            val timeLeft = SleepTimer.totalTime.intValue - SleepTimer.timeElapsed.intValue
//            val timeLeftStr = formatDuration(timeLeft)
            val timeLeftStr = DateUtils.formatElapsedTime(timeLeft.toLong())

            ListText("$timeLeftStr left")
        }
    }
}