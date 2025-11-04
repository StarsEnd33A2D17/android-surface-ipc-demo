package dev.starsend.demo.player

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.Surface

class PlayerService : Service() {

    private var playerManager: ExoPlayerManager? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var playerCallback: IPlayerCallback? = null

    // CPU监控相关
    private var lastCpuTime: Long = 0
    private var lastSampleTime: Long = 0

    companion object {
        private const val TAG = "PlayerService"
    }

    private val binder = object : IPlayerService.Stub() {
        override fun setSurface(surface: Surface?) {
            Log.d(TAG, "setSurface called: $surface")
            mainHandler.post {
                getPlayerManager().setSurface(surface)
            }
        }

        override fun play(videoPath: String?) {
            Log.d(TAG, "play called: $videoPath")
            if (videoPath == null) {
                Log.e(TAG, "videoPath is null")
                return
            }

            mainHandler.post {
                try {
                    getPlayerManager().play(videoPath)
                } catch (e: Exception) {
                    Log.e(TAG, "Error playing video", e)
                }
            }
        }

        override fun pause() {
            Log.d(TAG, "pause called")
            mainHandler.post {
                getPlayerManager().pause()
            }
        }

        override fun stop() {
            Log.d(TAG, "stop called")
            mainHandler.post {
                getPlayerManager().stop()
            }
        }

        override fun release() {
            Log.d(TAG, "release called")
            mainHandler.post {
                getPlayerManager().release()
                playerManager = null
            }
        }

        override fun isPlaying(): Boolean {
            return getPlayerManager().getIsPlayingThreadSafe()
        }

        override fun getCurrentPosition(): Long {
            return getPlayerManager().getCurrentPositionThreadSafe()
        }

        override fun getDuration(): Long {
            return getPlayerManager().getDurationThreadSafe()
        }

        override fun registerCallback(callback: IPlayerCallback?) {
            Log.d(TAG, "registerCallback called")
            playerCallback = callback
        }

        override fun unregisterCallback() {
            Log.d(TAG, "unregisterCallback called")
            playerCallback = null
        }

        override fun getProcessId(): Int {
            val pid = android.os.Process.myPid()
            Log.d(TAG, "getProcessId called, returning $pid")
            return pid
        }

        override fun getMemoryPss(): Long {
            return try {
                val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
                val pid = android.os.Process.myPid()
                val memInfo = activityManager.getProcessMemoryInfo(intArrayOf(pid))
                if (memInfo.isNotEmpty()) {
                    val pss = memInfo[0].totalPss.toLong()
                    Log.d(TAG, "getMemoryPss: $pss KB for pid=$pid")
                    pss
                } else {
                    Log.w(TAG, "getMemoryPss: no memory info available")
                    0L
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error getting memory PSS", e)
                0L
            }
        }

        override fun getMemoryPrivateDirty(): Long {
            return try {
                val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
                val pid = android.os.Process.myPid()
                val memInfo = activityManager.getProcessMemoryInfo(intArrayOf(pid))
                if (memInfo.isNotEmpty()) {
                    val dirty = memInfo[0].totalPrivateDirty.toLong()
                    Log.d(TAG, "getMemoryPrivateDirty: $dirty KB for pid=$pid")
                    dirty
                } else {
                    Log.w(TAG, "getMemoryPrivateDirty: no memory info available")
                    0L
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error getting memory private dirty", e)
                0L
            }
        }

        override fun getThreadCount(): Int {
            return try {
                val pid = android.os.Process.myPid()
                val taskDir = java.io.File("/proc/$pid/task")
                val count = taskDir.listFiles()?.size ?: 0
                Log.d(TAG, "getThreadCount: $count for pid=$pid")
                count
            } catch (e: Exception) {
                Log.e(TAG, "Error getting thread count", e)
                0
            }
        }

        override fun getCpuUsage(): Float {
            return calculateCpuUsage()
        }

        override fun seedCpuTimeBaseline() {
            // 初始化CPU时间基准，为后续测量做准备
            try {
                lastCpuTime = android.os.Debug.threadCpuTimeNanos()
                lastSampleTime = System.nanoTime()
                Log.d(TAG, "CPU time baseline seeded: cpuTime=$lastCpuTime, sampleTime=$lastSampleTime")
            } catch (e: Exception) {
                Log.e(TAG, "Error seeding CPU time baseline", e)
            }
        }

        override fun getVideoWidth(): Int {
            return getPlayerManager().getVideoWidthThreadSafe()
        }

        override fun getVideoHeight(): Int {
            return getPlayerManager().getVideoHeightThreadSafe()
        }
    }

    /**
     * 计算CPU使用率
     * 使用Debug.threadCpuTimeNanos()来测量当前进程的CPU时间
     */
    private fun calculateCpuUsage(): Float {
        return try {
            val currentCpuTime = android.os.Debug.threadCpuTimeNanos()
            val currentTime = System.nanoTime()

            if (currentCpuTime < 0) {
                Log.w(TAG, "getCpuUsage: threadCpuTimeNanos returned negative value")
                return -1f
            }

            if (lastCpuTime == 0L || lastSampleTime == 0L) {
                // 第一次采样，初始化
                lastCpuTime = currentCpuTime
                lastSampleTime = currentTime
                Log.d(TAG, "getCpuUsage: First sample, initializing")
                return -1f
            }

            val cpuDelta = currentCpuTime - lastCpuTime
            val timeDelta = currentTime - lastSampleTime

            if (timeDelta <= 0) {
                Log.w(TAG, "getCpuUsage: Invalid time delta: $timeDelta")
                return 0f
            }

            // 更新last值
            lastCpuTime = currentCpuTime
            lastSampleTime = currentTime

            // CPU使用率 = CPU时间增量 / 实际时间增量 * 100
            val usage = (cpuDelta.toFloat() / timeDelta.toFloat()) * 100f
            val clamped = usage.coerceIn(0f, 100f * Runtime.getRuntime().availableProcessors())

            Log.d(TAG, "getCpuUsage: ${"%.2f".format(clamped)}% (cpuDelta=$cpuDelta, timeDelta=$timeDelta)")
            clamped
        } catch (e: Exception) {
            Log.e(TAG, "Error calculating CPU usage", e)
            -1f
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "PlayerService onCreate - Process: ${android.os.Process.myPid()}")
    }

    override fun onBind(intent: Intent?): IBinder {
        Log.d(TAG, "PlayerService onBind")
        return binder
    }

    override fun onDestroy() {
        Log.d(TAG, "PlayerService onDestroy")
        mainHandler.post {
            playerManager?.release()
            playerManager = null
            playerCallback = null
        }
        super.onDestroy()
    }

    private fun getPlayerManager(): ExoPlayerManager {
        return playerManager ?: run {
            ExoPlayerManager(
                this,
                onFirstFrameRendered = {
                    try {
                        playerCallback?.onFirstFrameRendered()
                    } catch (e: Exception) {
                        Log.e(TAG, "Error calling onFirstFrameRendered callback", e)
                    }
                },
                onPlaybackEnded = {
                    try {
                        playerCallback?.onPlaybackEnded()
                    } catch (e: Exception) {
                        Log.e(TAG, "Error calling onPlaybackEnded callback", e)
                    }
                },
                onVideoSizeChanged = { width, height ->
                    try {
                        Log.d(TAG, "Video size changed: ${width}x${height}, notifying callback")
                        playerCallback?.onVideoSizeChanged(width, height)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error calling onVideoSizeChanged callback", e)
                    }
                }
            ).also { playerManager = it }
        }
    }
}
