package dev.starsend.demo.surfaceplayer

import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import dev.starsend.demo.surfaceplayer.core.SystemMetricsCollector
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class PerformanceMonitor(private val context: android.content.Context) {

    // 使用独立的后台线程做定时采样，避免主线程阻塞影响采样
    private var monitorThread: HandlerThread? = null
    private var handler: Handler? = null
    private val metricsCollector = SystemMetricsCollector(context)
    private var isMonitoring = false
    private var startTime = 0L
    private var firstFrameTime = 0L
    private var lastLogTime = 0L
    private var monitorRunnable: Runnable? = null

    // 用于获取播放器状态的回调（注意：回调将在主线程执行以避免线程安全问题）
    private var playerStateProvider: (() -> PlayerState)? = null

    companion object {
        private const val TAG = "PerformanceMonitor"
        private const val MONITOR_INTERVAL = 1000L // 1秒更新一次
        private const val LOG_INTERVAL = 5000L // 5秒打印一次详细日志
        private const val PLAYER_STATE_TIMEOUT_MS = 100L // 在主线程获取播放器状态超时
    }

    data class PlayerState(
        val currentPosition: Long = 0L,
        val duration: Long = 0L,
        val isPlaying: Boolean = false
    )

    fun setPlayerStateProvider(provider: (() -> PlayerState)?) {
        playerStateProvider = provider
    }

    fun setRemoteMetricsProvider(provider: ((pid: Int) -> SystemMetricsCollector.SystemMetrics?)?) {
        metricsCollector.remoteMetricsProvider = provider
    }

    fun startMonitoring(metrics: PerformanceMetrics, onUpdate: (PerformanceMetrics) -> Unit) {
        if (isMonitoring) {
            Log.w(TAG, "Already monitoring, stopping previous monitoring")
            stopMonitoring()
        }

        // 创建后台线程
        monitorThread = HandlerThread("PerformanceMonitorThread").apply { start() }
        handler = Handler(monitorThread!!.looper)

        isMonitoring = true
        // 使用单调时钟避免系统时间变化导致测量误差
        startTime = SystemClock.elapsedRealtime()
        firstFrameTime = 0L
        lastLogTime = startTime

        Log.d(TAG, "Starting performance monitoring for ${metrics.mode} at startTime=$startTime")
        Log.i(TAG, "Monitoring target PID=${metrics.processId} (mode=${metrics.mode})")

        // Seed jiffies for both the target pid and main process so first CPU sample will be meaningful
        try {
            val mainPid = android.os.Process.myPid()
            val targetPid = metrics.processId
            val pidsToSeed = if (targetPid != mainPid) intArrayOf(targetPid, mainPid) else intArrayOf(mainPid)
            metricsCollector.seedJiffiesForPids(pidsToSeed)
            Log.d(TAG, "Seeded jiffies for pids: ${pidsToSeed.joinToString()}")
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to seed jiffies: ${t.message}")
        }

        val runnable = object : Runnable {
            override fun run() {
                if (!isMonitoring) return

                updateMetrics(metrics)
                // 将更新结果回调给主线程 UI
                try {
                    // Always deliver updates on the main thread to keep UI code safe
                    Handler(Looper.getMainLooper()).post {
                        try {
                            onUpdate(metrics)
                        } catch (t: Throwable) {
                            Log.w(TAG, "Error in onUpdate callback (main thread): ${t.message}")
                        }
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "Error in onUpdate callback: ${t.message}")
                }

                val currentTime = SystemClock.elapsedRealtime()
                if (currentTime - lastLogTime >= LOG_INTERVAL) {
                    metrics.logMetrics()
                    lastLogTime = currentTime
                }

                handler?.postDelayed(this, MONITOR_INTERVAL)
            }
        }

        monitorRunnable = runnable
        // Delay the first run by MONITOR_INTERVAL so the seeded jiffies/time delta can accumulate
        handler?.postDelayed(runnable, MONITOR_INTERVAL)
        Log.i(TAG, "Performance monitoring started for ${metrics.mode}")
    }

    fun stopMonitoring() {
        if (!isMonitoring) {
            Log.d(TAG, "Not monitoring, nothing to stop")
            return
        }

        isMonitoring = false

        monitorRunnable?.let { handler?.removeCallbacks(it) }
        monitorRunnable = null

        // 关闭后台线程
        monitorThread?.quitSafely()
        monitorThread = null
        handler = null

        Log.i(TAG, "Performance monitoring stopped")
    }

    fun markFirstFrame() {
        if (firstFrameTime == 0L) {
            firstFrameTime = SystemClock.elapsedRealtime()
            val startupTime = firstFrameTime - startTime
            Log.i(TAG, "First frame marked at ${firstFrameTime}ms, startup time = ${startupTime}ms (startTime was $startTime)")
        }
    }

    private fun updateMetrics(metrics: PerformanceMetrics) {
        metrics.sampleCount++

        // 计算启动时间（使用单调时钟）
        if (firstFrameTime > 0 && metrics.startupTime == 0L) {
            metrics.startupTime = firstFrameTime - startTime
            Log.i(TAG, "Startup time calculated: ${metrics.startupTime}ms for ${metrics.mode}")
        }

        // Determine pids to collect: always include main process so we can show both
        val mainPid = android.os.Process.myPid()
        val targetPid = metrics.processId
        val pids = if (targetPid != mainPid) intArrayOf(targetPid, mainPid) else intArrayOf(mainPid)

        val sysMap = try {
            metricsCollector.collectMetricsForPids(pids)
        } catch (t: Throwable) {
            Log.w(TAG, "Error collecting system metrics for pids=${pids.joinToString()}: ${t.message}")
            emptyMap<Int, SystemMetricsCollector.SystemMetrics>()
        }

        // assign target metrics
        val targetMetrics = sysMap[targetPid]
        targetMetrics?.let {
            // Only update CPU if it's a valid reading (>= 0), keep -1 as "measuring"
            if (it.cpuUsage >= 0f) {
                metrics.cpuUsage = it.cpuUsage
            }
            // Memory should always be valid
            metrics.memoryPss = it.memoryPss
            metrics.memoryPrivateDirty = it.memoryPrivateDirty
            metrics.threadCount = it.threadCount
            metrics.memoryUsage = it.memoryPss
        }

        // assign main process metrics
        val mainMetrics = sysMap[mainPid]
        mainMetrics?.let {
            metrics.mainProcessMemoryPss = it.memoryPss
            metrics.mainProcessMemoryPrivateDirty = it.memoryPrivateDirty
            // if target == main, ensure main fields mirror target
            if (targetPid == mainPid) {
                metrics.mainProcessMemoryPss = metrics.memoryPss
                metrics.mainProcessMemoryPrivateDirty = metrics.memoryPrivateDirty
            }
        }

        // 计算总内存（用于公平对比）
        if (targetPid != mainPid) {
            // Service模式：��进程 + Service进程
            metrics.totalMemoryPss = metrics.mainProcessMemoryPss + metrics.memoryPss
            metrics.totalMemoryPrivateDirty = metrics.mainProcessMemoryPrivateDirty + metrics.memoryPrivateDirty
            Log.d(TAG, "Total memory (Service mode): PSS=${metrics.totalMemoryPss/1024}MB (Main: ${metrics.mainProcessMemoryPss/1024}MB + Service: ${metrics.memoryPss/1024}MB)")
        } else {
            // Local模式：只有主进程
            metrics.totalMemoryPss = metrics.memoryPss
            metrics.totalMemoryPrivateDirty = metrics.memoryPrivateDirty
        }

        // 播放器状态（在主线程获取，避免在后台直接访问播放器对象）
        var playerState: PlayerState? = null
        val provider = playerStateProvider
        if (provider != null) {
            val latch = CountDownLatch(1)
            Handler(Looper.getMainLooper()).post {
                try {
                    playerState = try {
                        provider()
                    } catch (t: Throwable) {
                        null
                    }
                } finally {
                    latch.countDown()
                }
            }
            try {
                latch.await(PLAYER_STATE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            } catch (e: InterruptedException) {
                // ignore and continue
            }
        }

        playerState?.let { state ->
            metrics.currentPosition = state.currentPosition
            metrics.duration = state.duration
        }

        // 后台日志采样（较频繁的调试输出仍在后台）
        if (metrics.sampleCount % 5 == 0) {
            Log.d(TAG, "Sample #${metrics.sampleCount} (pid=${metrics.processId}): CPU=${String.format("%.2f", metrics.cpuUsage)}%, " +
                    "Mem(target)=${metrics.memoryPss/1024}MB (PSS), Mem(main)=${metrics.mainProcessMemoryPss/1024}MB, Pos=${metrics.currentPosition/1000}s/${metrics.duration/1000}s")
        }
    }
}
