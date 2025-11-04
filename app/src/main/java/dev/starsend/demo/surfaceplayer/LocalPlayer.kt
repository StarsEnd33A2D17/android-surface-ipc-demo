package dev.starsend.demo.surfaceplayer

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dev.starsend.demo.surfaceplayer.core.IPlayer

/**
 * 本地播放器 - 在同一进程中直接使用ExoPlayer
 */
class LocalPlayer(private val context: Context) : IPlayer {

    private var exoPlayer: ExoPlayer? = null
    private var currentSurface: Surface? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var onFirstFrameCallback: (() -> Unit)? = null
    private var onPlaybackEndedCallback: (() -> Unit)? = null
    private var onVideoSizeCallback: ((width: Int, height: Int) -> Unit)? = null

    companion object {
        private const val TAG = "LocalPlayer"
    }

    override fun setSurface(surface: Surface?) {
        Log.d(TAG, "setSurface called: $surface")
        mainHandler.post {
            currentSurface = surface
            exoPlayer?.setVideoSurface(surface)
        }
    }

    fun setPlaybackEndedCallback(callback: (() -> Unit)?) {
        onPlaybackEndedCallback = callback
    }

    fun setVideoSizeCallback(callback: ((width: Int, height: Int) -> Unit)?) {
        onVideoSizeCallback = callback
    }

    override fun play(videoPath: String, onFirstFrame: (() -> Unit)?) {
        Log.d(TAG, "play called: $videoPath")
        onFirstFrameCallback = onFirstFrame

        mainHandler.post {
            val player = exoPlayer ?: run {
                ExoPlayer.Builder(context).build().also {
                    exoPlayer = it
                    currentSurface?.let { surface ->
                        it.setVideoSurface(surface)
                    }

                    // 监听首帧渲染和播放状态
                    it.addListener(object : Player.Listener {
                        override fun onRenderedFirstFrame() {
                            Log.d(TAG, "First frame rendered")
                            onFirstFrameCallback?.invoke()
                        }

                        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                            Log.d(TAG, "Video size changed: ${videoSize.width}x${videoSize.height}")
                            onVideoSizeCallback?.invoke(videoSize.width, videoSize.height)
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            when (playbackState) {
                                Player.STATE_ENDED -> {
                                    Log.d(TAG, "Playback ended")
                                    onPlaybackEndedCallback?.invoke()
                                }
                                Player.STATE_IDLE -> {
                                    Log.d(TAG, "Player idle")
                                }
                                Player.STATE_BUFFERING -> {
                                    Log.d(TAG, "Player buffering")
                                }
                                Player.STATE_READY -> {
                                    Log.d(TAG, "Player ready")
                                }
                            }
                        }
                    })
                }
            }

            val mediaItem = MediaItem.fromUri(Uri.parse(videoPath))
            player.setMediaItem(mediaItem)
            player.prepare()
            player.playWhenReady = true

            Log.d(TAG, "Local player prepared and started - Process: ${android.os.Process.myPid()}")
        }
    }

    override fun pause() {
        Log.d(TAG, "pause called")
        mainHandler.post {
            exoPlayer?.pause()
        }
    }

    override fun stop() {
        Log.d(TAG, "stop called")
        mainHandler.post {
            exoPlayer?.stop()
        }
    }

    override fun release() {
        Log.d(TAG, "release called")
        mainHandler.post {
            exoPlayer?.release()
            exoPlayer = null
            currentSurface = null
            onFirstFrameCallback = null
            onPlaybackEndedCallback = null
            onVideoSizeCallback = null
        }
    }

    override fun isPlaying(): Boolean {
        return exoPlayer?.isPlaying ?: false
    }

    override fun getCurrentPosition(): Long {
        return exoPlayer?.currentPosition ?: 0L
    }

    override fun getDuration(): Long {
        return exoPlayer?.duration ?: 0L
    }
}
