package dev.starsend.demo.surfaceplayer

import android.util.Log
import android.view.Surface
import dev.starsend.demo.player.IPlayerService
import dev.starsend.demo.surfaceplayer.core.IPlayer

/**
 * 远程播放器适配器 - 将IPlayerService适配到IPlayer接口
 */
class RemotePlayerAdapter : IPlayer {

    private var playerService: IPlayerService? = null
    private var onFirstFrameCallback: (() -> Unit)? = null
    private var onPlaybackEndedCallback: (() -> Unit)? = null
    private var onVideoSizeChangedCallback: ((width: Int, height: Int) -> Unit)? = null

    companion object {
        private const val TAG = "RemotePlayerAdapter"
    }

    fun setPlayerService(service: IPlayerService?) {
        Log.d(TAG, "setPlayerService called")
        playerService = service

        // 注册首帧和播放结束回调
        try {
            playerService?.registerCallback(object : dev.starsend.demo.player.IPlayerCallback.Stub() {
                override fun onFirstFrameRendered() {
                    Log.d(TAG, "First frame callback received from service")
                    onFirstFrameCallback?.invoke()
                }

                override fun onPlaybackEnded() {
                    Log.d(TAG, "Playback ended callback received from service")
                    onPlaybackEndedCallback?.invoke()
                }

                override fun onVideoSizeChanged(width: Int, height: Int) {
                    Log.d(TAG, "Video size changed callback received from service: ${width}x${height}")
                    onVideoSizeChangedCallback?.invoke(width, height)
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "Error registering callback", e)
        }
    }

    /**
     * 设置播放结束回调
     */
    fun setPlaybackEndedCallback(callback: (() -> Unit)?) {
        onPlaybackEndedCallback = callback
    }

    /**
     * 设置视频尺寸变化回调
     */
    fun setVideoSizeChangedCallback(callback: ((width: Int, height: Int) -> Unit)?) {
        onVideoSizeChangedCallback = callback
    }

    /**
     * 获取Service进程的进程ID
     */
    fun getServiceProcessId(): Int? {
        return try {
            val pid = playerService?.processId
            Log.d(TAG, "getServiceProcessId -> $pid")
            pid
        } catch (e: Exception) {
            Log.e(TAG, "Error getting service process ID", e)
            null
        }
    }

    /**
     * 初始化Service进程的CPU时间基准
     */
    fun seedCpuTimeBaseline() {
        try {
            playerService?.seedCpuTimeBaseline()
            Log.d(TAG, "CPU time baseline seeded for service process")
        } catch (e: Exception) {
            Log.e(TAG, "Error seeding CPU time baseline", e)
        }
    }

    /**
     * 从Service进程获取性能指标
     */
    fun getServiceMetrics(): dev.starsend.demo.surfaceplayer.core.SystemMetricsCollector.SystemMetrics? {
        return try {
            val service = playerService
            if (service == null) {
                Log.w(TAG, "getServiceMetrics: playerService is null")
                return null
            }

            val cpuUsage = service.cpuUsage
            val memPss = service.memoryPss
            val memDirty = service.memoryPrivateDirty
            val threadCount = service.threadCount

            Log.d(TAG, "getServiceMetrics: cpu=${"%.2f".format(cpuUsage)}%, memPss=$memPss KB, memDirty=$memDirty KB, threads=$threadCount")

            if (memPss == 0L && memDirty == 0L && threadCount == 0) {
                Log.w(TAG, "getServiceMetrics: All metrics are 0, service may not be reporting correctly")
            }

            dev.starsend.demo.surfaceplayer.core.SystemMetricsCollector.SystemMetrics(
                cpuUsage = cpuUsage, // CPU由Service进程自己计算
                memoryPss = memPss,
                memoryPrivateDirty = memDirty,
                threadCount = threadCount
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error getting service metrics", e)
            null
        }
    }

    /**
     * 获取视频宽度
     */
    fun getVideoWidth(): Int {
        return try {
            playerService?.videoWidth ?: 0
        } catch (e: Exception) {
            Log.e(TAG, "Error getting video width", e)
            0
        }
    }

    /**
     * 获取视频高度
     */
    fun getVideoHeight(): Int {
        return try {
            playerService?.videoHeight ?: 0
        } catch (e: Exception) {
            Log.e(TAG, "Error getting video height", e)
            0
        }
    }

    override fun setSurface(surface: Surface?) {
        Log.d(TAG, "setSurface called: $surface")
        try {
            playerService?.setSurface(surface)
        } catch (e: Exception) {
            Log.e(TAG, "Error setting surface", e)
        }
    }

    override fun play(videoPath: String, onFirstFrame: (() -> Unit)?) {
        Log.d(TAG, "play called: $videoPath")
        onFirstFrameCallback = onFirstFrame
        try {
            playerService?.play(videoPath)
        } catch (e: Exception) {
            Log.e(TAG, "Error playing", e)
        }
    }

    override fun pause() {
        Log.d(TAG, "pause called")
        try {
            playerService?.pause()
        } catch (e: Exception) {
            Log.e(TAG, "Error pausing", e)
        }
    }

    override fun stop() {
        Log.d(TAG, "stop called")
        try {
            playerService?.stop()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping", e)
        }
    }

    override fun release() {
        Log.d(TAG, "release called")
        try {
            playerService?.unregisterCallback()
            playerService?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing", e)
        }
    }

    override fun isPlaying(): Boolean {
        return try {
            playerService?.isPlaying ?: false
        } catch (e: Exception) {
            Log.e(TAG, "Error getting isPlaying", e)
            false
        }
    }

    override fun getCurrentPosition(): Long {
        return try {
            playerService?.currentPosition ?: 0L
        } catch (e: Exception) {
            Log.e(TAG, "Error getting current position", e)
            0L
        }
    }

    override fun getDuration(): Long {
        return try {
            playerService?.duration ?: 0L
        } catch (e: Exception) {
            Log.e(TAG, "Error getting duration", e)
            0L
        }
    }
}
