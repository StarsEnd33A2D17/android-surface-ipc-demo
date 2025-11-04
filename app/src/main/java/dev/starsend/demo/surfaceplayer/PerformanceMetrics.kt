package dev.starsend.demo.surfaceplayer

import android.util.Log
import dev.starsend.demo.surfaceplayer.core.VideoPerformanceMetrics

/**
 * PerformanceMetrics - 单次播放会话的采样聚合数据
 * 注意单位说明：
 *  - startupTime: 毫秒 (ms)
 *  - cpuUsage: 百分比 (%)，可能大于100表示多核并发（例如200%表示两核满载）
 *  - memoryPss / memoryPrivateDirty / memoryUsage: KB（采集自 ActivityManager.getProcessMemoryInfo）
 *  - threadCount: 进程的 OS 线程数量（/proc/<pid>/task 下的条目数）
 */

data class PerformanceMetrics(
    val mode: PlaybackMode,
    val timestamp: Long = System.currentTimeMillis(),
    var startupTime: Long = 0, // 从play到首帧的时间（ms）
    var cpuUsage: Float = -1f, // %，可能>100; -1 表示尚未测量
    var memoryUsage: Long = 0, // KB (mirror of memoryPss)
    var memoryPss: Long = 0, // KB - Proportional Set Size (target process)
    var memoryPrivateDirty: Long = 0, // KB (target process)
    // 当在 SERVICE_MODE 且 target pid != main pid 时，同时保留主进程的内存值（用于双列显示）
    var mainProcessMemoryPss: Long = 0, // KB - main process PSS
    var mainProcessMemoryPrivateDirty: Long = 0, // KB - main process private dirty
    // 总内存统计（Service模式下 = 主进程 + Service进程，Local模式下 = 主进程）
    var totalMemoryPss: Long = 0, // KB - 总PSS（用于公平对比）
    var totalMemoryPrivateDirty: Long = 0, // KB - 总Private Dirty
    var frameDrops: Int = 0,
    var currentPosition: Long = 0,
    var duration: Long = 0,
    var renderingFrames: Int = 0,
    var droppedFrames: Int = 0,
    var processId: Int = android.os.Process.myPid(),
    var threadCount: Int = 0,
    var sampleCount: Int = 0, // 采样次数（近似每秒一次，取决于监控实现）
    var finalized: Boolean = false, // 标记该会话是否已被保存/提交，避免重复保存

    // 视频专属性能指标
    var videoMetrics: VideoPerformanceMetrics = VideoPerformanceMetrics()
) {
    companion object {
        private const val TAG = "PerformanceMetrics"
    }

    fun logMetrics() {
        Log.i(TAG, """
            ========================================
            Performance Metrics [${mode.name}]
            ========================================
            Process ID (target): $processId
            Sample Count: $sampleCount
            Startup Time: ${startupTime}ms
            CPU Usage: ${"%.2f".format(cpuUsage)}% (多核可能>100)
            Memory Target PSS: ${memoryPss / 1024}MB (${memoryPss}KB)
            Memory Target Private Dirty: ${memoryPrivateDirty / 1024}MB (${memoryPrivateDirty}KB)
            Main Process PSS: ${mainProcessMemoryPss / 1024}MB (${mainProcessMemoryPss}KB)
            Main Process Private Dirty: ${mainProcessMemoryPrivateDirty / 1024}MB (${mainProcessMemoryPrivateDirty}KB)
            Total Memory PSS: ${totalMemoryPss / 1024}MB (${totalMemoryPss}KB) [用于对比]
            Total Private Dirty: ${totalMemoryPrivateDirty / 1024}MB (${totalMemoryPrivateDirty}KB) [用于对比]
            Memory Usage (mirror of target PSS): ${memoryUsage / 1024}MB (${memoryUsage}KB)
            Thread Count: $threadCount (OS 线程数)
            Current Position: ${currentPosition}ms (${currentPosition / 1000}s)
            Duration: ${duration}ms (${duration / 1000}s)
            Frames Rendered: $renderingFrames
            Frames Dropped: $droppedFrames
            Drop Rate: ${"%.2f".format(if (renderingFrames > 0) droppedFrames * 100f / renderingFrames else 0f)}%
            Finalized: $finalized
            ========================================
        """.trimIndent())
    }

    override fun toString(): String {
        return """
            Mode: $mode
            PID: $processId
            Startup: ${startupTime}ms
            CPU: ${"%.2f".format(cpuUsage)}%
            Memory PSS (target): ${memoryPss/1024}MB (${memoryPss}KB)
            Main Process PSS: ${mainProcessMemoryPss/1024}MB (${mainProcessMemoryPss}KB)
            Total Memory PSS: ${totalMemoryPss/1024}MB (${totalMemoryPss}KB) [用于对比]
            Memory Private: ${memoryPrivateDirty/1024}MB (${memoryPrivateDirty}KB)
            Threads: $threadCount
            Position: ${currentPosition}ms / ${duration}ms
            Frames: $renderingFrames (dropped: $droppedFrames)
            Samples: $sampleCount
            Finalized: $finalized
        """.trimIndent()
    }
}

enum class PlaybackMode {
    SERVICE_MODE,  // 跨进程Service模式
    LOCAL_MODE     // 本地集成模式
}
