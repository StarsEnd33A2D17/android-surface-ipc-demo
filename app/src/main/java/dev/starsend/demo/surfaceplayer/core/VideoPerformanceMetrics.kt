package dev.starsend.demo.surfaceplayer.core

import android.util.Log

/**
 * 视频播放专属性能指标
 * 包含丢帧、缓冲、帧延迟等详细信息
 */
data class VideoPerformanceMetrics(
    // 丢帧统计
    var totalRenderedFrames: Long = 0,      // 总渲染帧数
    var droppedFrames: Long = 0,            // 丢帧数
    var droppedFrameRate: Float = 0f,       // 丢帧率 (%)

    // 缓冲统计
    var bufferingCount: Int = 0,            // 缓冲次数
    var totalBufferingDuration: Long = 0,   // 总缓冲时长 (ms)
    var averageBufferingDuration: Float = 0f, // 平均缓冲时长 (ms)
    var lastBufferingStartTime: Long = 0,   // 最后一次缓冲开始时间
    var isCurrentlyBuffering: Boolean = false, // 当前是否在缓冲

    // 帧渲染延迟
    var averageFrameRenderTime: Float = 0f, // 平均帧渲染时间 (ms)
    var maxFrameRenderTime: Long = 0,       // 最大帧渲染时间 (ms)

    // 播放质量
    var videoWidth: Int = 0,                // 视频宽度
    var videoHeight: Int = 0,               // 视频高度
    var videoFrameRate: Float = 0f,         // 视频帧率 (fps)
    var videoBitrate: Long = 0,             // 视频比特率 (bps)

    // 播放状态变化
    var stateChangeCount: Int = 0,          // 状态变化次数
    var errorCount: Int = 0,                // 错误次数
    var lastError: String? = null           // 最后一次错误信息
) {
    companion object {
        private const val TAG = "VideoPerformanceMetrics"
    }

    /**
     * 记录缓冲开始
     */
    fun onBufferingStart() {
        if (!isCurrentlyBuffering) {
            isCurrentlyBuffering = true
            lastBufferingStartTime = System.currentTimeMillis()
            bufferingCount++
            Log.d(TAG, "Buffering started, count: $bufferingCount")
        }
    }

    /**
     * 记录缓冲结束
     */
    fun onBufferingEnd() {
        if (isCurrentlyBuffering) {
            isCurrentlyBuffering = false
            val duration = System.currentTimeMillis() - lastBufferingStartTime
            totalBufferingDuration += duration
            averageBufferingDuration = totalBufferingDuration.toFloat() / bufferingCount
            Log.d(TAG, "Buffering ended, duration: ${duration}ms, average: ${"%.1f".format(averageBufferingDuration)}ms")
        }
    }

    /**
     * 更新丢帧统计
     */
    fun updateDroppedFrames(rendered: Long, dropped: Long) {
        totalRenderedFrames = rendered
        droppedFrames = dropped
        droppedFrameRate = if (rendered > 0) {
            (dropped.toFloat() / rendered.toFloat()) * 100f
        } else {
            0f
        }
        Log.d(TAG, "Frames: rendered=$rendered, dropped=$dropped, rate=${"%.2f".format(droppedFrameRate)}%")
    }

    /**
     * 记录错误
     */
    fun onError(errorMessage: String) {
        errorCount++
        lastError = errorMessage
        Log.e(TAG, "Error #$errorCount: $errorMessage")
    }

    /**
     * 记录状态变化
     */
    fun onStateChange() {
        stateChangeCount++
    }

    /**
     * 更新视频信息
     */
    fun updateVideoInfo(width: Int, height: Int, frameRate: Float = 0f, bitrate: Long = 0) {
        videoWidth = width
        videoHeight = height
        videoFrameRate = frameRate
        videoBitrate = bitrate
        Log.d(TAG, "Video info: ${width}x${height} @ ${frameRate}fps, bitrate=${bitrate}bps")
    }

    fun logMetrics() {
        Log.i(TAG, """
            ========================================
            Video Performance Metrics
            ========================================
            Rendering:
              • Total Frames: $totalRenderedFrames
              • Dropped Frames: $droppedFrames
              • Drop Rate: ${"%.2f".format(droppedFrameRate)}%
              • Avg Render Time: ${"%.2f".format(averageFrameRenderTime)}ms
              • Max Render Time: ${maxFrameRenderTime}ms
            
            Buffering:
              • Buffer Count: $bufferingCount
              • Total Duration: ${totalBufferingDuration}ms
              • Average Duration: ${"%.1f".format(averageBufferingDuration)}ms
              • Currently Buffering: $isCurrentlyBuffering
            
            Video Quality:
              • Resolution: ${videoWidth}x${videoHeight}
              • Frame Rate: ${"%.1f".format(videoFrameRate)}fps
              • Bitrate: ${videoBitrate / 1000}kbps
            
            Stability:
              • State Changes: $stateChangeCount
              • Errors: $errorCount
              • Last Error: ${lastError ?: "None"}
            ========================================
        """.trimIndent())
    }
}

