package com.ellisjfrank.slippod.player

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.media3.session.MediaController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// TODO: move sleep timer functionality to SlipMediaController
object SleepTimer {
    var mediaController: MediaController? = null
    var totalTime = mutableIntStateOf(0)
    var timeElapsed = mutableIntStateOf(0)
    var isActive = mutableStateOf(false)
    var currentJob: Job? = null

    // Time is in seconds
    fun start(time: Int) {
        if (currentJob != null) {
            isActive.value = false
            currentJob?.cancel()
        }

        totalTime.intValue = time
        timeElapsed.intValue = 0

        currentJob = CoroutineScope(Dispatchers.Main).launch {
            isActive.value = true
            for (s in 1..time) {
                delay(1000)
                timeElapsed.intValue++
            }

            mediaController?.pause()
            isActive.value = false
        }
    }

    fun cancel() {
        currentJob?.cancel()
        isActive.value = false
    }
}