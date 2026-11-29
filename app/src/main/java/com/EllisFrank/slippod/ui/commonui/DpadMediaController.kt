package com.EllisFrank.slippod.ui.commonui

import android.util.Log
import android.view.KeyEvent
import androidx.media3.session.MediaController
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalFocusManager

@Composable
fun DPadMediaController(mediaController: MediaController?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val focusManager = LocalFocusManager.current

    Box(
        modifier = modifier
            .focusable(enabled = true)
            .onKeyEvent { keyEvent ->
                Log.d("DPadProgressSlider","Key Event received: ${keyEvent.nativeKeyEvent.keyCode.toString()}")
                if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) {
                    return@onKeyEvent false
                }

                when(keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        focusManager.moveFocus(FocusDirection.Up)
                        return@onKeyEvent true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        focusManager.moveFocus(FocusDirection.Down)
                        return@onKeyEvent true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        mediaController?.seekBack()
                        return@onKeyEvent true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        mediaController?.seekForward()
                        return@onKeyEvent true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER -> {
                        Log.d("DpadMediaController", "Received dpad center key")
                        when(mediaController?.isPlaying) {
                            true -> mediaController.pause()
                            false -> mediaController.play()
                            else -> Log.w("DPadMediaController", "received key event, but could not execute it")
                        }
                        return@onKeyEvent true
                    }
                }

                return@onKeyEvent false
            }
    ) {
        content()
    }
}