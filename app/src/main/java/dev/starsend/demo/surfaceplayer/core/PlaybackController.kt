package dev.starsend.demo.surfaceplayer.core

import android.util.Log
import android.view.Surface
import dev.starsend.demo.surfaceplayer.PerformanceMetrics
import dev.starsend.demo.surfaceplayer.PerformanceMonitor
import dev.starsend.demo.surfaceplayer.PlaybackMode
import dev.starsend.demo.surfaceplayer.RemotePlayerAdapter

/**
 * 播放控制器 - 统一管理播放状态和操作
 */
class PlaybackController(
    private val uiStateManager: UIStateManager,
    private val performanceMonitor: PerformanceMonitor?,
    private val metricsManager: PerformanceMetricsManager
) {

    private var currentPlayer: IPlayer? = null
    private var currentMode = PlaybackMode.SERVICE_MODE
    private var currentMetrics: PerformanceMetrics? = null
    private var surfaceViewHelper: SurfaceViewHelper? = null

    companion object {
        private const val TAG = "PlaybackController"
        private const val VIDEO_PATH = "android.resource://dev.starsend.demo.surfaceplayer/raw/sample"
    }

    fun setSurfaceViewHelper(helper: SurfaceViewHelper?) {
        surfaceViewHelper = helper
    }

    fun switchPlayer(newPlayer: IPlayer, newMode: PlaybackMode) {
        Log.d(TAG, "Switching player from $currentMode to $newMode")

        // 停止和释放当前播放器
        stopAndReleaseCurrentPlayer()

        // 保存当前性能指标
        currentMetrics?.let { metricsManager.saveMetrics(it) }

        // 清除远程指标提供者
        performanceMonitor?.setRemoteMetricsProvider(null)

        // 切换新播放器
        currentPlayer = newPlayer
        currentMode = newMode

        // 设置播放结束回调
        setupPlaybackEndedCallback()

        // 如果是Service模式，设置视频尺寸回调
        if (newMode == PlaybackMode.SERVICE_MODE && newPlayer is RemotePlayerAdapter) {
            newPlayer.setVideoSizeChangedCallback { width, height ->
                Log.d(TAG, "Video size changed in service mode: ${width}x${height}")
                surfaceViewHelper?.setVideoSize(width, height)
            }
        }

        uiStateManager.updateStatus("Switched to ${newMode.name}")
        displayMetricsComparison()
    }

    private fun setupPlaybackEndedCallback() {
        when (currentPlayer) {
            is dev.starsend.demo.surfaceplayer.LocalPlayer -> {
                (currentPlayer as dev.starsend.demo.surfaceplayer.LocalPlayer).setPlaybackEndedCallback {
                    handlePlaybackEnded()
                }
            }
            is dev.starsend.demo.surfaceplayer.RemotePlayerAdapter -> {
                (currentPlayer as dev.starsend.demo.surfaceplayer.RemotePlayerAdapter).setPlaybackEndedCallback {
                    handlePlaybackEnded()
                }
            }
        }
    }

    private fun handlePlaybackEnded() {
        Log.i(TAG, "Playback ended naturally, stopping performance monitoring")

        // 停止性能监控
        performanceMonitor?.stopMonitoring()
        performanceMonitor?.setPlayerStateProvider(null)

        // 保存当前性能指标
        currentMetrics?.let {
            Log.i(TAG, "Final metrics after playback ended:")
            it.logMetrics()
            metricsManager.saveMetrics(it)
            displayMetricsComparison()
        }

        uiStateManager.updateStatus("Playback completed")
    }

    fun play(onFirstFrame: (() -> Unit)? = null) {
        Log.d(TAG, "Playing video in $currentMode mode")

        // 创建新的性能指标
        currentMetrics = PerformanceMetrics(currentMode)

        // 对于Service模式，获取Service进程的PID并配置远程指标提供者
        if (currentMode == PlaybackMode.SERVICE_MODE && currentPlayer is RemotePlayerAdapter) {
            val remoteAdapter = currentPlayer as RemotePlayerAdapter
            val servicePid = remoteAdapter.getServiceProcessId()
            if (servicePid != null) {
                currentMetrics?.processId = servicePid
                Log.i(TAG, "Set Service process ID: $servicePid (Main process: ${android.os.Process.myPid()})")

                // 初始化Service进程的CPU时间基准
                try {
                    remoteAdapter.seedCpuTimeBaseline()
                    Log.d(TAG, "Seeded CPU time baseline for Service process")
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to seed CPU time baseline for Service: ${e.message}")
                }

                // 配置远程指标提供者，从Service获取内存和线程数
                performanceMonitor?.setRemoteMetricsProvider { pid ->
                    if (pid == servicePid) {
                        remoteAdapter.getServiceMetrics()
                    } else {
                        null
                    }
                }
            } else {
                // 无法获取远程 PID，保持默认（当前进程），并提示
                Log.w(TAG, "Service PID not available; metrics will be collected for the main process (PID=${android.os.Process.myPid()})")
                uiStateManager.updateStatus("Warning: Service PID not available — sampling main process metrics")
            }
        }

        try {
            // 开始播放
            currentPlayer?.play(VIDEO_PATH) {
                performanceMonitor?.markFirstFrame()
                onFirstFrame?.invoke()
            }

            // 设置播放器状态提供者
            performanceMonitor?.setPlayerStateProvider {
                PerformanceMonitor.PlayerState(
                    currentPosition = currentPlayer?.getCurrentPosition() ?: 0L,
                    duration = currentPlayer?.getDuration() ?: 0L,
                    isPlaying = currentPlayer?.isPlaying() ?: false
                )
            }

            // 开始性能监控
            currentMetrics?.let { metrics ->
                performanceMonitor?.startMonitoring(metrics) { updatedMetrics ->
                    uiStateManager.updatePerformanceMetrics(updatedMetrics)
                }
            }

            uiStateManager.updateStatus("Playing video ($currentMode mode)")
        } catch (e: Exception) {
            Log.e(TAG, "Error playing video", e)
            uiStateManager.updateStatus("Error: ${e.message}")
        }
    }

    fun pause() {
        Log.d(TAG, "Pausing video")
        try {
            currentPlayer?.pause()
            uiStateManager.updateStatus("Video paused")
        } catch (e: Exception) {
            Log.e(TAG, "Error pausing video", e)
            uiStateManager.updateStatus("Error: ${e.message}")
        }
    }

    fun stop() {
        Log.d(TAG, "Stopping video")
        try {
            performanceMonitor?.stopMonitoring()
            performanceMonitor?.setPlayerStateProvider(null)

            currentPlayer?.stop()

            // 保存当前性能指标
            currentMetrics?.let {
                Log.i(TAG, "Final metrics before saving:")
                it.logMetrics()
                metricsManager.saveMetrics(it)
                displayMetricsComparison()
            }

            uiStateManager.updateStatus("Video stopped")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping video", e)
            uiStateManager.updateStatus("Error: ${e.message}")
        }
    }

    fun setSurface(surface: Surface?) {
        Log.d(TAG, "Setting surface: $surface")
        try {
            currentPlayer?.setSurface(surface)
            uiStateManager.updateStatus("Surface set")
        } catch (e: Exception) {
            Log.e(TAG, "Error setting surface", e)
            uiStateManager.updateStatus("Error: ${e.message}")
        }
    }

    fun release() {
        Log.d(TAG, "Releasing player")
        stopAndReleaseCurrentPlayer()
        currentPlayer = null
    }

    private fun stopAndReleaseCurrentPlayer() {
        performanceMonitor?.stopMonitoring()
        performanceMonitor?.setPlayerStateProvider(null)
        performanceMonitor?.setRemoteMetricsProvider(null)

        try {
            currentPlayer?.stop()
            currentPlayer?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing player", e)
        }
    }

    private fun displayMetricsComparison() {
        val summary = metricsManager.getMetricsSummary()
        uiStateManager.updateMetricsSummary(summary)
    }

    fun printFinalReport() {
        val history = metricsManager.getHistory()
        Log.i(TAG, "========================================")
        Log.i(TAG, "=== Final Performance Report ===")
        Log.i(TAG, "========================================")
        Log.i(TAG, "Total test sessions: ${history.size}")
        Log.i(TAG, "")

        history.forEachIndexed { index, metrics ->
            Log.i(TAG, "--- Session ${index + 1} ---")
            metrics.logMetrics()
            Log.i(TAG, "")
        }
    }

    fun getCurrentMetrics(): PerformanceMetrics? {
        return currentMetrics
    }
}
