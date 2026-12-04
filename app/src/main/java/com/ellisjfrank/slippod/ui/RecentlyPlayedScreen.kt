package com.ellisjfrank.slippod.ui

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.navigation3.runtime.NavKey
import com.ellisjfrank.slippod.data.RecentlyPlayedViewModel
import com.ellisjfrank.slippod.data.SlipMediaControllerVM
import com.ellisjfrank.slippod.ui.commonui.ListButton
import com.ellisjfrank.slippod.ui.commonui.ListScreen
import com.ellisjfrank.slippod.ui.commonui.ListText
import kotlinx.serialization.Serializable

@Serializable
data object RecentlyPlayedScreen: NavKey

@Composable
fun RecentlyPlayed(
    mediaControllerVM: SlipMediaControllerVM = viewModel(),
    recentlyPlayedViewModel: RecentlyPlayedViewModel = viewModel(),
) {
    ListScreen("Recently Played") {
        val recentlyPlayed by recentlyPlayedViewModel.uiState.collectAsStateWithLifecycle()

        LazyColumn() {
            items(recentlyPlayed.recentlyPlayedItems.reversed()) { recentlyPlayed ->
                ListButton(recentlyPlayed.name) {
                    mediaControllerVM.setMedia(recentlyPlayed.uri.toUri())
                    mediaControllerVM.play()
                }
            }
        }
    }
}