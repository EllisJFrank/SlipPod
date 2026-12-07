package com.ellisjfrank.slippod.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.Log
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.material3.buttons.PlayPauseButton
import androidx.media3.ui.compose.material3.indicator.BufferingIndicator
import androidx.media3.ui.compose.material3.indicator.PositionAndDurationText
import androidx.media3.ui.compose.material3.indicator.ProgressSlider
import androidx.navigation3.runtime.NavKey
import com.ellisjfrank.slippod.data.SlipMediaControllerVM
import com.ellisjfrank.slippod.ui.commonui.AutoScrollingListText
import com.ellisjfrank.slippod.ui.commonui.DPadMediaController
import com.ellisjfrank.slippod.ui.commonui.ListRow
import com.ellisjfrank.slippod.ui.commonui.ListScreen
import kotlinx.serialization.Serializable

@Serializable
data object NowPlayingScreen: NavKey

@OptIn(UnstableApi::class, ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun NowPlaying(
    mediaControllerVM: SlipMediaControllerVM = viewModel()
) {

    ListScreen("Now Playing") {
        DPadMediaController(
            mediaControllerVM.getMediaController()
        ) {
            val mediaController = mediaControllerVM.getMediaController()
                ?: return@DPadMediaController

            // Enters the focus into the media controller
            val focusManager = LocalFocusManager.current
            focusManager.moveFocus(FocusDirection.Enter)

            Column {
                ListRow(
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .padding(
                            horizontal = 60.dp
                        )
                ) {
                    val artworkBmp = mediaController.mediaMetadata.artworkData
                        ?: return@ListRow

                    val bitmap: Bitmap? = BitmapFactory.decodeByteArray(
                        artworkBmp,
                        0,
                        artworkBmp.size
                    )

                    // Despite decodeByteArray not returning a nullable type, it can be null
                    // Without this check, it can lead to rare NullPointerExceptions
                    if (bitmap == null) {
                        Log.w("NowPlayingScreen", "decodeByteArray returned null")
                        return@ListRow
                    }

                    Image(
                        bitmap.asImageBitmap(),
                        contentDescription = "Artwork",
                    )
                }

                val title = mediaController.mediaMetadata.title?.toString().orEmpty()

                AutoScrollingListText(
                    title,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .padding(horizontal = 19.dp)
                )

                ListRow(
                    horizontalArrangement = Arrangement.Center,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    PlayPauseButton(
                        mediaController,
                        colors = IconButtonColors(
                            containerColor = Color.Unspecified,
                            disabledContainerColor = Color.Unspecified,
                            disabledContentColor = MaterialTheme.colorScheme.onBackground,
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .padding(0.dp)
                    )
                }
                ListRow(
                    horizontalArrangement = Arrangement.Center
                ) {
                    PositionAndDurationText(
                        mediaController,
                        color = MaterialTheme.colorScheme.onBackground
                    )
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