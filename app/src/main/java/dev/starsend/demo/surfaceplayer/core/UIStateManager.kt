package dev.starsend.demo.surfaceplayer.core

import dev.starsend.demo.surfaceplayer.PerformanceMetrics

/**
 * UI状态更新回调接口
 */
interface UIStateCallback {
    fun onStatusChanged(status: String)
    fun onPerformanceMetricsUpdated(metrics: PerformanceMetrics)
    fun onMetricsSummaryUpdated(summary: String)
}

/**
 * UI状态管理器 - 集中管理所有UI状态更新
 */
class UIStateManager(private val callback: UIStateCallback) {

    fun updateStatus(status: String) {
        callback.onStatusChanged(status)
    }

    fun updatePerformanceMetrics(metrics: PerformanceMetrics) {
        callback.onPerformanceMetricsUpdated(metrics)
    }

    fun updateMetricsSummary(summary: String) {
        callback.onMetricsSummaryUpdated(summary)
    }

    fun buildPerformanceMetricsText(metrics: PerformanceMetrics): String = buildString {
        // 简洁的摘要显示
        val startup = if (metrics.startupTime > 0) "${metrics.startupTime}ms" else "--"
        val cpu = if (metrics.cpuUsage >= 0f) "${"%.1f".format(metrics.cpuUsage)}%" else "--"
        val memory = "${metrics.totalMemoryPss / 1024}MB"
        val dropRate = if (metrics.videoMetrics.totalRenderedFrames > 0) {
            "${"%.1f".format(metrics.videoMetrics.droppedFrameRate)}%"
        } else "--"

        append("性能摘要 [${metrics.mode.name}]: ")
        append("启动 $startup | CPU $cpu | 内存 $memory | 丢帧 $dropRate")
    }
}
