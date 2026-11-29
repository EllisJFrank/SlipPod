package com.EllisFrank.slippod.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.ui.compose.material3.buttons.PlayPauseButton
import androidx.media3.ui.compose.material3.Player
import androidx.media3.ui.compose.material3.buttons.SeekBackButton
import androidx.media3.ui.compose.material3.buttons.SeekForwardButton
import androidx.media3.ui.compose.material3.indicator.PositionAndDurationText
import androidx.media3.ui.compose.material3.indicator.ProgressSlider
import androidx.navigation3.runtime.NavKey
import com.EllisFrank.slippod.R
import com.EllisFrank.slippod.ui.commonui.DPadMediaController
import com.EllisFrank.slippod.ui.commonui.ListButton
import com.EllisFrank.slippod.ui.commonui.ListRow
import com.EllisFrank.slippod.ui.commonui.ListScreen
import kotlinx.serialization.Serializable

@Serializable
data object NowPlayingScreen: NavKey

@OptIn(UnstableApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NowPlaying(mediaController: MediaController?) {

    ListScreen("Now Playing") {
        DPadMediaController(
            mediaController
        ) {
            mediaController
                ?: return@DPadMediaController

            // Enters the focus into the media controller
            val focusManager = LocalFocusManager.current
            focusManager.moveFocus(FocusDirection.Enter)

            Column {
                ListRow(
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .padding(
                            horizontal = 50.dp
                        )
                ) {
                    val artworkBmp = mediaController.mediaMetadata.artworkData
                        ?: return@ListRow
                    val bitmap = BitmapFactory.decodeByteArray(
                        artworkBmp,
                        0,
                        artworkBmp.size
                    )
                    Image(
                        bitmap.asImageBitmap(),
                        contentDescription = "Artwork",
                    )
                }
                ListRow(
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .padding(vertical = 0.dp)
                ) {
                    PlayPauseButton(
                        mediaController,
                        modifier = Modifier
                            .padding(0.dp)
                    )
                }
                ListRow(
                    horizontalArrangement = Arrangement.Center
                ) {
                    PositionAndDurationText(mediaController)
                }
                ListRow(
                    modifier = Modifier
                        .padding(
                            horizontal = 20.dp,
                        )
                ) {
                    ProgressSlider(
                        mediaController,
                        modifier = Modifier.height(5.dp)
                    )
                }
            }
        }
    }
}