package com.EllisFrank.slippod.player

import android.content.ContentUris
import android.media.MediaPlayer
import android.media.session.PlaybackState
import android.net.Uri
import androidx.compose.foundation.layout.RowScope
import androidx.core.net.toUri
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.ui.compose.material3.Player
import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import com.EllisFrank.slippod.data.PodcastRow

const val SERVICE_ID = 329
class AudioPlayerService: MediaSessionService() {
    var mediaSession: MediaSession? = null
    var audioPlayerDao: AudioPlayerDao? = null

    override fun onCreate() {
        super.onCreate()

        val player = ExoPlayer.Builder(this).build()
        mediaSession = MediaSession.Builder(this, player).build()

        val listener = object: Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                super.onPlaybackStateChanged(playbackState)

                // Start at saved position if playing
                if (playbackState == Player.STATE_READY) {
                }

                // Save position if stopping/pausing
            }
        }
    }

    override fun onDestroy() {
        mediaSession?.player?.stop()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }

        super.onDestroy()
    }

    override fun onGetSession(controllerInfo: androidx.media3.session.MediaSession.ControllerInfo): androidx.media3.session.MediaSession? {
        return mediaSession
    }
}

@Entity
data class AudioPlayerRow(
    @PrimaryKey val uri: String,
    @ColumnInfo(name = "lastPosition") val lastPosition: Int,
)

@Dao
interface AudioPlayerDao {
    @Query("SELECT * FROM AudioPlayerRow")
    suspend fun getAll(): List<AudioPlayerRow>

    @Query("SELECT * FROM AudioPlayerRow WHERE uri IN (:uris)")
    suspend fun loadAllByURIs(uris: Array<String>): List<AudioPlayerRow>

    @Insert
    suspend fun insertAll(vararg audioPlayerRows: AudioPlayerRow)

    @Delete
    suspend fun deleteAll(audioPlayerRow: AudioPlayerRow)
}