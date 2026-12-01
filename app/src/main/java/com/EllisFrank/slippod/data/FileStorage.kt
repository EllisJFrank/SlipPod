package com.EllisFrank.slippod.data

import android.util.Log
import androidx.compose.runtime.mutableIntStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import java.io.File
import java.io.InputStream
import java.nio.charset.Charset
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.collections.orEmpty
import kotlin.io.deleteRecursively
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.copyToRecursively

class FileStorageDataSource @Inject constructor(
    val appSettingsRepository: AppSettingsRepository,
) {
    val jobs: MutableList<Job> = mutableListOf()

    private fun cleanupJobs() {
        for (job in jobs) {
            if (!job.isActive) {
                jobs.remove(job)
            }
        }
    }

    private fun addJob(job: Job) {
        cleanupJobs()
        jobs.add(job)
    }

    // Saves the file when the returned flow is executed
    // The flow emits the amount of bytes read from the stream
    // Useful when you want to display file saving progress in the ui
    // TODO, change the SharedFlow to be created by stateIn
    fun writeFileWithProgress(
        ownerTag: String,
        fileName: String,
        inputStream: InputStream,
        onComplete: () -> Unit = {},
    ): StateFlow<Int> {
        val progress = MutableStateFlow<Int>(0)
        var totalBytesRead = 0

        try {
            writeFile(
                ownerTag,
                fileName,
                inputStream,
                onBufferWrite = { bytesRead ->
                    totalBytesRead += bytesRead
                    progress.tryEmit(totalBytesRead)
                },
                onComplete
            )
        } catch (e: Exception) {
            Log.e("FileStorage","could not save file: ${e.message}")
        }

        return progress
    }


    fun writeFile(
        ownerTag: String,
        fileName: String,
        inputStream: InputStream,
        onBufferWrite: (bytesRead: Int) -> Unit = {},
        onComplete: () -> Unit = {},
    ) {
        val job = CoroutineScope(Dispatchers.IO).launch {
            val file = getFile(ownerTag, fileName)
            val fileOutput = file.outputStream()
            val buffer = ByteArray(8 * 1024)
            try {
                while (true) {
                    val bytesRead = inputStream.read(buffer, 0, 8 * 1024)

                    if (bytesRead == -1) {
                        break
                    }

                    fileOutput.write(buffer, 0, bytesRead)

                    onBufferWrite(bytesRead)

                    ensureActive()
                }
            } catch(e: Exception) {
                try {
                    file.delete()
                } catch (e: Exception) {
                    Log.e("FileStorage", "could not delete file: ${e.message}")
                }
                Log.e("FileStorage", "could not save file: ${e.message}")
            }

            onComplete()
        }

        addJob(job)
    }

    fun getTotalFiles(): Int {
        return getStorageDirectory().walkTopDown().toList().size
    }

    fun readFileString(ownerTag: String, fileName: String, charset: Charset = Charsets.UTF_8): String? {
        val file = getFileIfExists(ownerTag, fileName)
        return file?.readText(charset)
    }

     fun getFileIfExists(ownerTag: String, fileName: String): File? {
        for (file in getStorageDirectory().listFiles().orEmpty()) {
            if (file.name == getFileName(ownerTag, fileName)) {
                return file
            }
        }

        return null
    }

    private fun getFile(ownerTag: String, fileName: String): File {
        val storageDirectory = getStorageDirectory()
        return File(storageDirectory, getFileName(ownerTag, fileName))
    }

    private fun getFileName(ownerTag: String, fileName: String): String {
        if (ownerTag == "") {
            throw IllegalArgumentException("must specify an owner tag")
        }

        return ownerTag+fileName
    }

    private fun getStorageDirectory(): File {
//        var storageDirectory = appSettingsViewModel.appSettings.value.storageDirectory
//            ?: throw IllegalStateException("storageDirectory is null")
        var storageDirectory = appSettingsRepository.getStorageDirectory()

        return File(storageDirectory)
    }

    // TODO: make this function not garbage
    @OptIn(ExperimentalPathApi::class)
    fun moveStorage(
        oldDir: File,
        newDir: File,
        onFileCopy: () -> Unit = {}
    ) {
        val job = CoroutineScope(Dispatchers.IO).launch {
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

        addJob(job)
    }

    fun deleteAllFiles(onFileDeleted: () -> Unit = {}) {
        val storageDirectory = appSettingsRepository.getStorageDirectory()
            ?: throw IllegalStateException("storageDirectory is null")

        val job = CoroutineScope(Dispatchers.IO).launch {
            for (file in File(storageDirectory).walkBottomUp()) {
                file.delete()
                onFileDeleted()
            }
        }

        addJob(job)
    }

    fun removeFilesWithOwnerTag(ownerTag: String) {
        for (file in getStorageDirectory().listFiles().orEmpty()) {
            if (file.name.contains(ownerTag)) {
                Log.d("FileStorage", "removing file: $file.name")
                file.deleteRecursively()
            }
        }
    }

    // ends all jobs, which forces all downloads to stop and delete the file they were writing to
    fun onStop() {
        for (job in jobs) {
            job.cancel()
        }
    }
}

// TODO: maybe add some caching?
@Singleton
class FileStorageRepository @Inject constructor(
    private val fileStorageDataSource: FileStorageDataSource
) {

    fun writeFileWithProgress(
        ownerTag: String,
        fileName: String,
        inputStream: InputStream,
        onComplete: () -> Unit = {},
    ): Flow<Int> = fileStorageDataSource.writeFileWithProgress(ownerTag, fileName, inputStream, onComplete)

    fun writeFile(
        ownerTag: String,
        fileName: String,
        inputStream: InputStream,
        onBufferWrite: (bytesRead: Int) -> Unit = {},
        onComplete: () -> Unit = {},
    ) = fileStorageDataSource.writeFile(ownerTag, fileName, inputStream, onBufferWrite, onComplete)

    fun fileExists(ownerTag: String, fileName: String): Boolean {
        return fileStorageDataSource.getFileIfExists(ownerTag, fileName) != null
    }

    fun getTotalFiles(): Int = fileStorageDataSource.getTotalFiles()

    fun deleteAllFiles(onFileDeleted: () -> Unit = {}) = fileStorageDataSource.deleteAllFiles(onFileDeleted)

    fun deleteAllFilesWithProgress(): StateFlow<Int> {
        val flow = MutableStateFlow<Int>(0)
        var filesDeleted = 0

        deleteAllFiles(onFileDeleted = {
            filesDeleted++
            flow.tryEmit(filesDeleted)
        })

        return flow
    }

    fun readFileString(
        ownerTag: String,
        fileName: String,
        charset: Charset = Charsets.UTF_8
    ): String? = fileStorageDataSource.readFileString(ownerTag, fileName, charset)

    fun getFileIfExists(
        ownerTag: String,
        fileName: String
    ): File? = fileStorageDataSource.getFileIfExists(ownerTag, fileName)

    fun removeFilesWithOwnerTag(ownerTag: String) = fileStorageDataSource.removeFilesWithOwnerTag(ownerTag)

    fun moveStorage(
        oldDir: File,
        newDir: File
    ): StateFlow<Int> {
        var totalFilesCopied = 0
        val flow = MutableStateFlow<Int>(0)

        fileStorageDataSource.moveStorage(oldDir, newDir, onFileCopy = {
            totalFilesCopied++
            flow.tryEmit(totalFilesCopied)
        })

        return flow
    }

    fun onStop() = fileStorageDataSource.onStop()
}

@HiltViewModel
class FileStorageViewModel @Inject constructor(
    private val fileStorageRepository: FileStorageRepository
): ViewModel() {
    fun moveStorage(oldDir: String, newDir: String): Flow<Int> {
        return fileStorageRepository.moveStorage(File(oldDir), File(newDir))
    }

    fun getTotalFiles(): Int = fileStorageRepository.getTotalFiles()

    fun deleteAllFiles() = fileStorageRepository.deleteAllFiles()

    fun deleteAllFilesWithProgress(): StateFlow<Int> = fileStorageRepository.deleteAllFilesWithProgress()

    fun onStop() = fileStorageRepository.onStop()
}