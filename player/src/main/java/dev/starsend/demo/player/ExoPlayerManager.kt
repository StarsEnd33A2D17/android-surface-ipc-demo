package dev.starsend.demo.player

import android.net.Uri
import android.util.Log
import android.view.Surface
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderCounters
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * ExoPlayer管理器 - 统一管理ExoPlayer实例和操作
 * 提取通用的播放器逻辑，避免重复代码
 */
class ExoPlayerManager(
    private val context: android.content.Context,
    private val onFirstFrameRendered: (() -> Unit)? = null,
    private val onPlaybackEnded: (() -> Unit)? = null,
    private val onVideoSizeChanged: ((width: Int, height: Int) -> Unit)? = null,
    private val onVideoMetricsUpdate: ((renderedFrames: Long, droppedFrames: Long) -> Unit)? = null,
    private val onBufferingStart: (() -> Unit)? = null,
    private val onBufferingEnd: (() -> Unit)? = null
) {

    private var player: ExoPlayer? = null
    private var currentSurface: Surface? = null
    private var videoWidth: Int = 0
    private var videoHeight: Int = 0

    companion object {
        private const val TAG = "ExoPlayerManager"
    }

    fun initializePlayer(): ExoPlayer {
        return player ?: run {
            ExoPlayer.Builder(context).build().also { exoPlayer ->
                player = exoPlayer
                currentSurface?.let { exoPlayer.setVideoSurface(it) }

                // 基础播放器监听器
                exoPlayer.addListener(object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        Log.d(TAG, "First frame rendered")
                        onFirstFrameRendered?.invoke()
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        when (playbackState) {
                            Player.STATE_ENDED -> {
                                Log.d(TAG, "Playback ended")
                                onPlaybackEnded?.invoke()
                            }
                            Player.STATE_IDLE -> {
                                Log.d(TAG, "Player idle")
                            }
                            Player.STATE_BUFFERING -> {
                                Log.d(TAG, "Player buffering")
                                onBufferingStart?.invoke()
                            }
                            Player.STATE_READY -> {
                                Log.d(TAG, "Player ready")
                                onBufferingEnd?.invoke()
                            }
                        }
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        videoWidth = videoSize.width
                        videoHeight = videoSize.height
                        Log.d(TAG, "Video size changed: ${videoWidth}x${videoHeight}")
                        onVideoSizeChanged?.invoke(videoWidth, videoHeight)
                    }
                })

                // 添加分析监听器以收集详细性能指标
                exoPlayer.addAnalyticsListener(@UnstableApi object : AnalyticsListener {
                    override fun onDroppedVideoFrames(
                        eventTime: AnalyticsListener.EventTime,
                        droppedFrames: Int,
                        elapsedMs: Long
                    ) {
                        Log.d(TAG, "Dropped $droppedFrames frames in ${elapsedMs}ms")
                    }

                    override fun onVideoFrameProcessingOffset(
                        eventTime: AnalyticsListener.EventTime,
                        totalProcessingOffsetUs: Long,
                        frameCount: Int
                    ) {
                        if (frameCount > 0) {
                            val avgOffsetMs = totalProcessingOffsetUs / frameCount / 1000f
                            Log.d(TAG, "Average frame processing offset: ${"%.2f".format(avgOffsetMs)}ms for $frameCount frames")
                        }
                    }
                })

                Log.d(TAG, "ExoPlayer initialized with analytics")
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

    fun isPlaying(): Boolean = player?.isPlaying ?: false

    fun getCurrentPosition(): Long = player?.currentPosition ?: 0L

    fun getDuration(): Long = player?.duration ?: 0L

    fun getVideoWidth(): Int = videoWidth

    fun getVideoHeight(): Int = videoHeight

    /**
     * 线程安全的获取状态 - 从非主线程调用时使用
     */
    fun getIsPlayingThreadSafe(): Boolean {
        return if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            isPlaying()
        } else {
            val latch = CountDownLatch(1)
            var result = false
            val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
            mainHandler.post {
                result = isPlaying()
                latch.countDown()
            }
            latch.await(100, TimeUnit.MILLISECONDS)
            result
        }
    }

    fun getCurrentPositionThreadSafe(): Long {
        return if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            getCurrentPosition()
        } else {
            val latch = CountDownLatch(1)
            var result = 0L
            val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
            mainHandler.post {
                result = getCurrentPosition()
                latch.countDown()
            }
            latch.await(100, TimeUnit.MILLISECONDS)
            result
        }
    }

    fun getDurationThreadSafe(): Long {
        return if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            getDuration()
        } else {
            val latch = CountDownLatch(1)
            var result = 0L
            val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
            mainHandler.post {
                result = getDuration()
                latch.countDown()
            }
            latch.await(100, TimeUnit.MILLISECONDS)
            result
        }
    }

    fun getVideoWidthThreadSafe(): Int {
        return if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            getVideoWidth()
        } else {
            val latch = CountDownLatch(1)
            var result = 0
            val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
            mainHandler.post {
                result = getVideoWidth()
                latch.countDown()
            }
            latch.await(100, TimeUnit.MILLISECONDS)
            result
        }
    }

    fun getVideoHeightThreadSafe(): Int {
        return if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            getVideoHeight()
        } else {
            val latch = CountDownLatch(1)
            var result = 0
            val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
            mainHandler.post {
                result = getVideoHeight()
                latch.countDown()
            }
            latch.await(100, TimeUnit.MILLISECONDS)
            result
        }
    }

    /**
     * 获取视频解码统计信息
     */
    @UnstableApi
    fun getVideoDecoderCounters(): DecoderCounters? {
        return try {
            player?.videoDecoderCounters
        } catch (e: Exception) {
            Log.e(TAG, "Error getting decoder counters", e)
            null
        }
    }

    /**
     * 获取渲染和丢帧统计（线程安全）
     */
    @UnstableApi
    fun getFrameStats(): Pair<Long, Long>? {
        return try {
            val counters = getVideoDecoderCounters()
            if (counters != null) {
                val rendered = counters.renderedOutputBufferCount.toLong()
                val dropped = counters.droppedBufferCount.toLong()
                Pair(rendered, dropped)
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting frame stats", e)
            null
        }
    }
}
