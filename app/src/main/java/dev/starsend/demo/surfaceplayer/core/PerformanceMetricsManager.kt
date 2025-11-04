package dev.starsend.demo.surfaceplayer.core

import android.util.Log
import dev.starsend.demo.surfaceplayer.PerformanceMetrics
import dev.starsend.demo.surfaceplayer.PlaybackMode
import kotlin.math.sqrt

/**
 * 性能指标管理器 - 统一处理性能指标的生成和比较
 */
class PerformanceMetricsManager {

    private val metricsHistory = mutableListOf<PerformanceMetrics>()

    companion object {
        private const val TAG = "PerformanceMetricsManager"
    }

    fun saveMetrics(metrics: PerformanceMetrics) {
        // 防止重复保存同一次会话的度量（比如 stop() 与 playbackEnded() 都会尝试保存）
        if (metrics.finalized) {
            Log.d(TAG, "Metrics already finalized, skipping save: ${metrics.mode}, PID: ${metrics.processId}")
            return
        }

        metrics.finalized = true
        metricsHistory.add(metrics)
        Log.d(
            TAG,
            "Metrics saved: ${metrics.mode}, PID: ${metrics.processId}, count: ${metricsHistory.size}"
        )
    }

    fun getHistory(): List<PerformanceMetrics> = metricsHistory.toList()

    fun clearHistory() {
        metricsHistory.clear()
    }

    fun getMetricsSummary(): String = buildString {
        if (metricsHistory.isEmpty()) {
            appendLine("暂无性能数据")
            return@buildString
        }

        val serviceMetrics = metricsHistory.filter { it.mode == PlaybackMode.SERVICE_MODE }
        val localMetrics = metricsHistory.filter { it.mode == PlaybackMode.LOCAL_MODE }

        if (serviceMetrics.isNotEmpty()) {
            appendDetailedSummary("【跨进程Service模式】", serviceMetrics)
        }

        if (localMetrics.isNotEmpty()) {
            appendDetailedSummary("【本地集成Local模式】", localMetrics)
        }

        if (serviceMetrics.isNotEmpty() && localMetrics.isNotEmpty()) {
            appendComparison(serviceMetrics, localMetrics)
        }
    }

    private fun StringBuilder.appendDetailedSummary(
        title: String,
        metrics: List<PerformanceMetrics>
    ) {
        appendLine(title)

        val processIds = metrics.map { it.processId }.distinct()
        appendLine("进程信息:")
        appendLine("  • 进程ID: ${processIds.joinToString(", ")}")
        appendLine("  • 测试次数: ${metrics.size}")
        appendLine("  • 采样总数: ${metrics.sumOf { it.sampleCount }}")
        appendLine()

        // 启动时间统计
        val startupTimes = metrics.filter { it.startupTime > 0 }.map { it.startupTime }
        if (startupTimes.isNotEmpty()) {
            val startupStats = calculateStats(startupTimes.map { it.toDouble() })
            appendLine("启动性能:")
            appendLine("  • 平均启动: ${startupStats.mean.toInt()}ms")
            appendLine("  • 最快启动: ${startupStats.min.toInt()}ms")
            appendLine("  • 最慢启动: ${startupStats.max.toInt()}ms")
            appendLine("  • 标准差: ${"%.1f".format(startupStats.stdDev)}ms")
            appendLine()
        }

        // CPU使用率统计 - 仅包含已测量到的 CPU 值 (>=0)
        val cpuValues = metrics.map { it.cpuUsage.toDouble() }.filter { it >= 0.0 }
        val cpuStats = calculateStats(cpuValues)
        appendLine("CPU使用率:")
        if (cpuValues.isNotEmpty()) {
            appendLine("  • 平均: ${"%.2f".format(cpuStats.mean)}%")
            appendLine("  • 最高: ${"%.2f".format(cpuStats.max)}%")
            appendLine("  • 最低: ${"%.2f".format(cpuStats.min)}%")
            appendLine("  • 标准差: ${"%.2f".format(cpuStats.stdDev)}%")
            appendLine("  注: 使用Debug.threadCpuTimeNanos()测量进程CPU时间，代表该进程在所有CPU核心上的总使用率")
        } else {
            appendLine("  • 无可用 CPU 样本（测量中或不可用）")
        }
        appendLine()

        // 总内存统计（公平对比指标）
        val totalMemoryStats = calculateStats(metrics.map { it.totalMemoryPss.toDouble() / 1024 })
        appendLine("总内存占用 (Total PSS，用于公平对比):")
        appendLine("  • 平均: ${"%.1f".format(totalMemoryStats.mean)}MB")
        appendLine("  • 最高: ${"%.1f".format(totalMemoryStats.max)}MB")
        appendLine("  • 最低: ${"%.1f".format(totalMemoryStats.min)}MB")
        appendLine("  • 标准差: ${"%.1f".format(totalMemoryStats.stdDev)}MB")

        val mode = metrics.firstOrNull()?.mode
        if (mode == PlaybackMode.SERVICE_MODE) {
            val firstMetric = metrics.firstOrNull()
            if (firstMetric != null && firstMetric.processId != android.os.Process.myPid()) {
                appendLine("  注: Service模式总内存 = 主进程PSS + Service进程PSS")
            } else {
                appendLine("  注: 未检测到独立Service进程，总内存仅为主进程PSS")
            }
        } else {
            appendLine("  注: Local模式总内存 = 主进程PSS（包含播放器和UI）")
        }
        appendLine()

        // 进程级内存统计（仅显示目标进程）
        val memoryStats = calculateStats(metrics.map { it.memoryPss.toDouble() / 1024 })
        appendLine("目标进程内存占用 (Process PSS):")
        appendLine("  • 平均: ${"%.1f".format(memoryStats.mean)}MB")
        appendLine("  • 最高: ${"%.1f".format(memoryStats.max)}MB")
        appendLine("  • 最低: ${"%.1f".format(memoryStats.min)}MB")
        appendLine("  • 标准差: ${"%.1f".format(memoryStats.stdDev)}MB")
        if (mode == PlaybackMode.SERVICE_MODE) {
            appendLine("  注: 仅Service播放进程的PSS，不包含主进程")
        } else {
            appendLine("  注: 主进程PSS，包含播放器和UI")
        }
        appendLine()

        // 线程数统计
        val threadStats = calculateStats(metrics.map { it.threadCount.toDouble() })
        appendLine("线程数 (OS 线程，/proc/<pid>/task 条目数):")
        appendLine("  • 平均: ${threadStats.mean.toInt()}")
        appendLine("  • 最多: ${threadStats.max.toInt()}")
        appendLine("  • 最少: ${threadStats.min.toInt()}")
        appendLine()
    }

    private fun StringBuilder.appendComparison(
        serviceMetrics: List<PerformanceMetrics>,
        localMetrics: List<PerformanceMetrics>
    ) {
        appendLine("【性能差异对比】")
        appendLine()

        // 进程信息对比
        val servicePids = serviceMetrics.map { it.processId }.distinct()
        val localPids = localMetrics.map { it.processId }.distinct()
        appendLine("进程隔离验证:")
        appendLine("  • Service模式PID: ${servicePids.joinToString(", ")}")
        appendLine("  • Local模式PID: ${localPids.joinToString(", ")}")
        if (servicePids.intersect(localPids.toSet()).isNotEmpty()) {
            appendLine("  ⚠️  警告: 检测到相同进程ID，跨进程隔离可能未生效！")
        } else {
            appendLine("  ✓ 进程隔离正常，运行在不同进程中")
        }
        appendLine()

        // 启动时间对比
        val serviceStartupTimes = serviceMetrics.filter { it.startupTime > 0 }.map { it.startupTime }
        val localStartupTimes = localMetrics.filter { it.startupTime > 0 }.map { it.startupTime }
        if (serviceStartupTimes.isNotEmpty() && localStartupTimes.isNotEmpty()) {
            val serviceStartupAvg = serviceStartupTimes.average()
            val localStartupAvg = localStartupTimes.average()
            val startupDiff = serviceStartupAvg - localStartupAvg
            val startupDiffPct = if (localStartupAvg != 0.0) (startupDiff / localStartupAvg) * 100.0 else null
            appendLine("启动时间对比:")
            appendLine("  • Service平均: ${"%.0f".format(serviceStartupAvg)}ms")
            appendLine("  • Local平均: ${"%.0f".format(localStartupAvg)}ms")
            appendLine("  • 差异: ${if (startupDiff > 0) "+" else ""}${"%.0f".format(startupDiff)}ms ${startupDiffPct?.let { "(${"%.1f".format(it)}%)" } ?: ""}")
            appendLine("  说明: Service模式包含跨进程通信开销，启动时间通常更长")
            appendLine()
        } else {
            appendLine("启动时间对比: 数据不足")
            appendLine()
        }

        // CPU 对比 - 仅比较可用样本
        val serviceCpuVals = serviceMetrics.map { it.cpuUsage }.filter { it >= 0f }
        val localCpuVals = localMetrics.map { it.cpuUsage }.filter { it >= 0f }
        val serviceCpuAvg = if (serviceCpuVals.isNotEmpty()) serviceCpuVals.average() else Double.NaN
        val localCpuAvg = if (localCpuVals.isNotEmpty()) localCpuVals.average() else Double.NaN
        val cpuDiff = if (!serviceCpuAvg.isNaN() && !localCpuAvg.isNaN()) serviceCpuAvg - localCpuAvg else Double.NaN
        val cpuDiffPct = if (!localCpuAvg.isNaN() && localCpuAvg != 0.0) (cpuDiff / localCpuAvg) * 100.0 else null
        appendLine("CPU 使用对比:")
        appendLine("  • Service平均: ${if (!serviceCpuAvg.isNaN()) "${"%.2f".format(serviceCpuAvg)}%" else "N/A"}")
        appendLine("  • Local平均: ${if (!localCpuAvg.isNaN()) "${"%.2f".format(localCpuAvg)}%" else "N/A"}")
        appendLine("  • 差异: ${if (!cpuDiff.isNaN()) "${if (cpuDiff > 0) "+" else ""}${"%.2f".format(cpuDiff)}% ${cpuDiffPct?.let { "(${"%.1f".format(it)}%)" } ?: ""}" else "N/A"}")
        appendLine("  注意: Service测量播放进程CPU，Local测量主进程总CPU（含UI），对比有局限性")
        appendLine()

        // 总内存对比（公平对比）
        val serviceTotalMemAvg = serviceMetrics.map { it.totalMemoryPss }.average() / 1024
        val localTotalMemAvg = localMetrics.map { it.totalMemoryPss }.average() / 1024
        val totalMemoryDiff = serviceTotalMemAvg - localTotalMemAvg
        val totalMemoryDiffPct = if (localTotalMemAvg != 0.0) (totalMemoryDiff / localTotalMemAvg) * 100.0 else null
        appendLine("总内存占用对比 (Total PSS - 公平对比指标):")
        appendLine("  • Service总平均: ${"%.1f".format(serviceTotalMemAvg)}MB (主进程+播放进程)")
        appendLine("  • Local总平均: ${"%.1f".format(localTotalMemAvg)}MB (主进程)")
        appendLine("  • 差异: ${if (totalMemoryDiff > 0) "+" else ""}${"%.1f".format(totalMemoryDiff)}MB ${totalMemoryDiffPct?.let { "(${"%.1f".format(it)}%)" } ?: ""}")
        appendLine("  说明: Service模式需要额外进程开销（Binder、独立VM等）")
        appendLine()

        // 进程级内存对比（仅供参考）
        val serviceMemAvg = serviceMetrics.map { it.memoryPss }.average() / 1024
        val localMemAvg = localMetrics.map { it.memoryPss }.average() / 1024
        appendLine("目标进程内存对比 (Process PSS - 仅供参考):")
        appendLine("  • Service播放进程平均: ${"%.1f".format(serviceMemAvg)}MB")
        appendLine("  • Local主进程平均: ${"%.1f".format(localMemAvg)}MB")
        appendLine("  注: 此对比不公平，因Service模式播放进程不含UI，Local模式主进程包含UI")
        appendLine()

        // 线程数对比
        val serviceThreadAvg = serviceMetrics.map { it.threadCount }.average()
        val localThreadAvg = localMetrics.map { it.threadCount }.average()
        val threadDiff = serviceThreadAvg - localThreadAvg
        appendLine("线程数对比 (目标进程):")
        appendLine("  • Service播放进程平均: ${"%.0f".format(serviceThreadAvg)}")
        appendLine("  • Local主进程平均: ${"%.0f".format(localThreadAvg)}")
        appendLine("  • 差异: ${if (threadDiff > 0) "+" else ""}${"%.0f".format(threadDiff)}")
        appendLine("  注: 对比有局限性，Service模式仅播放线程，Local模式包含UI线程")
        appendLine()
    }

    private fun calculateStats(values: List<Double>): Stats {
        if (values.isEmpty()) return Stats(0.0, 0.0, 0.0, 0.0)

        val mean = values.average()
        val min = values.minOrNull() ?: 0.0
        val max = values.maxOrNull() ?: 0.0

        val variance = values.map { (it - mean) * (it - mean) }.average()
        val stdDev = sqrt(variance)

        return Stats(mean, min, max, stdDev)
    }

    private data class Stats(
        val mean: Double,
        val min: Double,
        val max: Double,
        val stdDev: Double
    )
}
