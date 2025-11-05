package dev.starsend.demo.player

import android.net.Uri
import android.util.Log
import android.view.Surface
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer

/**
 * ExoPlayer管理器 - 统一管理ExoPlayer实例和操作
 */
class ExoPlayerManager(private val context: android.content.Context) {

    private var player: ExoPlayer? = null
    private var currentSurface: Surface? = null

    companion object {
        private const val TAG = "ExoPlayerManager"
    }

    fun initializePlayer(): ExoPlayer {
        return player ?: run {
            ExoPlayer.Builder(context).build().also { exoPlayer ->
                player = exoPlayer
                currentSurface?.let { exoPlayer.setVideoSurface(it) }
                Log.d(TAG, "ExoPlayer initialized")
            }
        }
    }

    fun setSurface(surface: Surface?) {
        Log.d(TAG, "setSurface: $surface")
        currentSurface = surface
        player?.setVideoSurface(surface)
    }

    fun play(videoPath: String) {
        Log.d(TAG, "play: $videoPath")
        val exoPlayer = initializePlayer()

        val mediaItem = MediaItem.fromUri(Uri.parse(videoPath))
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true

        Log.d(TAG, "Player prepared and started")
    }

    fun pause() {
        Log.d(TAG, "pause")
        player?.pause()
    }

    fun stop() {
        Log.d(TAG, "stop")
        player?.stop()
    }

    fun release() {
        Log.d(TAG, "release")
        player?.release()
        player = null
        currentSurface = null
    }
}
