package com.ellisjfrank.slippod.data

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.ellisjfrank.slippod.ui.UiNotifier
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import java.io.File
import java.io.InputStream
import java.nio.charset.Charset
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.collections.orEmpty
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.io.deleteRecursively
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.copyToRecursively

// TODO: Data source and repository should be more separated
class FileStorageDataSource @Inject constructor(
    val appSettingsRepository: AppSettingsRepository,
) {
    val downloadBufferSize = 16 * 1024
    suspend fun writeFile(
        ownedFile: OwnedFile,
        inputStream: InputStream,
        onBufferWrite: suspend (bytesRead: Int) -> Unit = {},
        onComplete: () -> Unit = {},
    ) = coroutineScope {
        val tempFile = getTempFile(ownedFile)
        val fileOutput = tempFile.outputStream()
        val buffer = ByteArray(downloadBufferSize)
        try {
            while (true) {
                val bytesRead = inputStream.read(buffer, 0, downloadBufferSize)

                if (bytesRead == -1) {
                    break
                }

                fileOutput.write(buffer, 0, bytesRead)

                onBufferWrite(bytesRead)
                ensureActive()
            }
        } catch(e: Exception) {
            try {
                tempFile.delete()
            } catch (e: Exception) {
                Log.e("FileStorageDataSource", "could not delete file: ${e.message}")
            }
            Log.e("FileStorageDataSource", "could not save file: ${e.message}")
        }

        val file = getFile(ownedFile)
        tempFile.renameTo(file)
        Log.d("FileStorage", "wrote file to ${file.absolutePath}")

        onComplete()
    }

    suspend fun getTotalFiles(): Int {
        return getStorageDirectory().walkTopDown().toList().size
    }

    suspend fun readFileString(ownedFile: OwnedFile, charset: Charset = Charsets.UTF_8): String? {
        val file = getFileIfExists(ownedFile)
        return file?.readText(charset)
    }

     suspend fun getFileIfExists(ownedFile: OwnedFile): File? {
        for (file in getStorageDirectory().listFiles().orEmpty()) {
            if (file.name == ownedFile.ownedName()) {
                return file
            }
        }

         getStorageDirectory().listFiles().orEmpty()

        return null
    }

    suspend fun fileExists(ownerTag: String, predicate: (fileName: String) -> Boolean): Boolean {
        return listFileNames(ownerTag).any(predicate)
    }

    suspend fun fileExists(ownedFile: OwnedFile): Boolean {
        val file = getFile(ownedFile)
        Log.d("FileStorageDataSource", "checking whether file exists: ${file.absolutePath}")
        return getFile(ownedFile).exists()
    }

    suspend fun listFileNames(ownerTag: String): List<String> {
        val files = listFiles(ownerTag)
        val fileNames = mutableListOf<String>()
        for (file in files) {
            fileNames.add(file.name)
        }
        return fileNames
    }

    suspend fun listFiles(ownerTag: String): List<File> {
        return getStorageDirectory().listFiles().orEmpty().filter { file ->
            file.name.contains(ownerTag)
        }
    }

    private suspend fun getFile(ownedFile: OwnedFile): File {
        val storageDirectory = getStorageDirectory()
        return File(storageDirectory, ownedFile.ownedName())
    }

    private suspend fun getTempFile(ownedFile: OwnedFile): File {
        return File(getStorageDirectory(), ownedFile.ownedName()+".tmp")
    }

    private suspend fun getStorageDirectory(): File {
        val storageDirectory = appSettingsRepository.getStorageDirectory()
            ?: throw IllegalStateException("storageDirectory is null")

        return File(storageDirectory)
    }

    @OptIn(ExperimentalPathApi::class)
    suspend fun moveStorage(
        oldDir: File,
        newDir: File,
        onFileCopy: () -> Unit = {}
    ) = coroutineScope {
        val newDirPath = newDir.toPath()
        for (file in newDir.listFiles().orEmpty()) {
            file.deleteRecursively()
        }

        val oldDirPath = oldDir.toPath()

        oldDirPath.copyToRecursively(
            target = newDirPath,
            followLinks = true,
            copyAction = { source, target ->
                val result = source.copyToIgnoringExistingDirectory(target, followLinks = true)
                onFileCopy()
                result
            }
        )

        for (file in oldDir.listFiles().orEmpty()) {
            file.deleteRecursively()
        }
    }

    suspend fun deleteAllFiles(onFileDeleted: () -> Unit = {}) = coroutineScope {
        val storageDirectory = appSettingsRepository.getStorageDirectory()
            ?: throw IllegalStateException("storageDirectory is null")

        for (file in File(storageDirectory).walkBottomUp()) {
            file.delete()
            onFileDeleted()
        }
    }

    suspend fun removeFilesWithOwnerTag(ownerTag: String) = coroutineScope {
        for (file in getStorageDirectory().listFiles().orEmpty()) {
            if (file.name.contains(ownerTag)) {
                Log.d("FileStorage", "removing file: $file")
                file.deleteRecursively()
            }
        }
    }
}

// File ownership is established via an ownerTag, which allows all files from a single owner (such
// as a podcast's downloaded episodes and rss files) to be all modified at once
class OwnedFile(val ownerTag: String, val fileName: String) {
    fun ownedName(): String {
        return ownerTag+fileName
    }
}

// TODO: maybe add some caching?
@Singleton
class FileStorageRepository @Inject constructor(
    private val fileStorageDataSource: FileStorageDataSource
) {
    // Honestly not sure if this mutex is needed but better safer than sorry i guess
    val filesBeingWrittenMutex = Mutex()
    val filesBeingWritten = mutableListOf<String>()
    var isStorageMoving = AtomicBoolean(false)

    suspend fun writeFile(
        ownedFile: OwnedFile,
        inputStream: InputStream,
        onBufferWrite: suspend (bytesRead: Int) -> Unit = {},
        onComplete: () -> Unit = {},
    ) {
        when (getFileState(ownedFile)) {
            FileState.WRITING -> throw IllegalArgumentException("trying to write to file that is already being written to")
            FileState.STORAGE_MOVING -> throw IllegalStateException("trying to write to file while storage is moving")
            else -> {
                filesBeingWrittenMutex.withLock { filesBeingWritten.add(ownedFile.ownedName()) }

                fileStorageDataSource.writeFile(ownedFile, inputStream, onBufferWrite, onComplete)

                filesBeingWrittenMutex.withLock { filesBeingWritten.remove(ownedFile.ownedName()) }
            }
        }
    }

    suspend fun getFileState(ownerTag: String, predicate: (fileName: String) -> Boolean): FileState {
        val isFileBeingWritten = filesBeingWrittenMutex.withLock {
            filesBeingWritten.any(predicate)
        }

        val fileState = if (isFileBeingWritten) {
            FileState.WRITING
        } else if (isStorageMoving.get()) {
            FileState.STORAGE_MOVING
        } else if (fileStorageDataSource.fileExists(ownerTag, predicate)) {
            FileState.EXISTS
        } else {
            FileState.DOES_NOT_EXIST
        }
        return fileState
    }

    suspend fun getFileState(ownedFile: OwnedFile): FileState {
        Log.d("FileStorageRepository", "Getting file state")
        val isFileBeingWritten = filesBeingWrittenMutex.withLock {
            filesBeingWritten.contains(ownedFile.ownedName())
        }

        val fileState = if (isFileBeingWritten) {
            FileState.WRITING
        } else if (isStorageMoving.get()) {
            FileState.STORAGE_MOVING
        } else if (fileStorageDataSource.fileExists(ownedFile)) {
            FileState.EXISTS
        } else {
            FileState.DOES_NOT_EXIST
        }
        Log.d("FileStorageRepository", "Got file state: $fileState")
        return fileState
    }

    suspend fun getTotalFiles(): Int = fileStorageDataSource.getTotalFiles()

    suspend fun deleteAllFiles(onFileDeleted: () -> Unit = {}) = fileStorageDataSource.deleteAllFiles(onFileDeleted)

    suspend fun readFileString(
        ownedFile: OwnedFile,
        charset: Charset = Charsets.UTF_8
    ): String? {
        return when (getFileState(ownedFile)) {
            FileState.EXISTS -> fileStorageDataSource.readFileString(ownedFile, charset)
            else -> null
        }
    }

    suspend fun getFileIfExists(ownerTag: String, predicate: (File) -> Boolean): File? {
        return fileStorageDataSource.listFiles(ownerTag).filter(predicate).getOrNull(0)
    }

    suspend fun removeFilesWithOwnerTag(ownerTag: String) =
        fileStorageDataSource.removeFilesWithOwnerTag(ownerTag)

    suspend fun moveStorage(
        oldDir: File,
        newDir: File,
        onFileCopy: () -> Unit,
    ) {
        isStorageMoving.set(true)
        fileStorageDataSource.moveStorage(oldDir, newDir, onFileCopy)
        isStorageMoving.set(false)
    }

    enum class FileState {
        DOES_NOT_EXIST,
        STORAGE_MOVING,
        EXISTS,
        WRITING,
    }
}

// TODO: move from returning state flows to the view model holding a single FileStorageState variable
@HiltViewModel
class FileStorageViewModel @Inject constructor(
    private val fileStorageRepository: FileStorageRepository,
    private val uiNotifier: UiNotifier,
): ViewModel() {
    fun moveStorage(oldDir: String, newDir: String): StateFlow<MoveStorageProgress> {
        val progressFlow = MutableStateFlow(MoveStorageProgress())

        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            val totalFiles = fileStorageRepository.getTotalFiles()
            var filesMoved = 0
            try {
                fileStorageRepository.moveStorage(
                    File(oldDir),
                    File(newDir),
                    onFileCopy = {
                        filesMoved++
                        progressFlow.tryEmit(MoveStorageProgress(totalFiles, filesMoved))
                    }
                )
            } catch (e: Exception) {
                uiNotifier.post("Could not move storage")
                Log.e("FileStorageViewModel", "Could not move storage: $e")
            }
        }

        return progressFlow
    }

    fun deleteAllFiles(): StateFlow<DeleteAllFilesProgress> {
        val progressFlow = MutableStateFlow(DeleteAllFilesProgress())

        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            val totalFiles = fileStorageRepository.getTotalFiles()
            var filesDeleted = 0

            try {
                fileStorageRepository.deleteAllFiles {
                    filesDeleted++
                    progressFlow.tryEmit(DeleteAllFilesProgress(totalFiles, filesDeleted))
                }
            } catch (e: Exception) {
                uiNotifier.post("Could not clear storage")
                Log.e("FileStorageViewModel", "could not delete all files: $e")
            }
        }

        return progressFlow
    }
}

@Serializable
data class MoveStorageProgress(val totalFiles: Int = 0, val filesMoved: Int = 0)
@Serializable
data class DeleteAllFilesProgress(val totalFiles: Int = 0, val filesDeleted: Int = 0)