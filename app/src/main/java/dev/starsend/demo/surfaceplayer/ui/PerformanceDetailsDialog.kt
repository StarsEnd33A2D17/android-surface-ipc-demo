package dev.starsend.demo.surfaceplayer.ui

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.view.Window
import android.view.WindowManager
import dev.starsend.demo.surfaceplayer.PerformanceMetrics
import dev.starsend.demo.surfaceplayer.PlaybackMode
import dev.starsend.demo.surfaceplayer.core.PerformanceMetricsManager
import dev.starsend.demo.surfaceplayer.databinding.DialogPerformanceDetailsBinding

/**
 * 全屏性能详情对话框
 * 显示所有详细的性能指标，包括视频专属指标
 * 支持实时更新和Dark Theme
 */
class PerformanceDetailsDialog(
    context: Context,
    private var currentMetrics: PerformanceMetrics?,
    private val metricsManager: PerformanceMetricsManager
) : Dialog(context) {

    private lateinit var binding: DialogPerformanceDetailsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 设置全屏对话框
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        binding = DialogPerformanceDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )

        setupViews()
        updateContent()
    }

    private fun setupViews() {
        binding.btnClose.setOnClickListener {
            dismiss()
        }

        binding.btnExport.setOnClickListener {
            // TODO: 实现导出功能
            dismiss()
        }
    }

    /**
     * 外部调用此方法实时更新指标
     */
    fun updateMetrics(metrics: PerformanceMetrics?) {
        currentMetrics = metrics
        if (isShowing) {
            updateContent()
        }
    }

    private fun updateContent() {
        val detailedText = buildDetailedMetricsText()
        binding.tvDetailedMetrics.text = detailedText
    }

    private fun buildDetailedMetricsText(): String = buildString {
        appendLine("详细性能指标报告")
        appendLine()

        // 当前会话指标
        if (currentMetrics != null) {
            appendLine("当前会话 - 模式: ${currentMetrics!!.mode.name}")
            appendLine()
            appendCurrentMetrics(currentMetrics!!)
        } else {
            appendLine("当前会话：暂无数据")
            appendLine()
        }

        // 历史汇总
        val history = metricsManager.getHistory()
        if (history.isNotEmpty()) {
            appendLine()
            appendLine("历史数据汇总")
            appendLine()

            val serviceMetrics = history.filter { it.mode == PlaybackMode.SERVICE_MODE }
            val localMetrics = history.filter { it.mode == PlaybackMode.LOCAL_MODE }

            if (serviceMetrics.isNotEmpty()) {
                appendLine("Service模式统计 (${serviceMetrics.size}次测试)")
                appendAggregatedMetrics(serviceMetrics)
                appendLine()
            }

            if (localMetrics.isNotEmpty()) {
                appendLine("Local模式统计 (${localMetrics.size}次测试)")
                appendAggregatedMetrics(localMetrics)
                appendLine()
            }

            // 对比总结
            if (serviceMetrics.isNotEmpty() && localMetrics.isNotEmpty()) {
                appendLine()
                appendLine("性能对比")
                appendLine()
                appendComparison(serviceMetrics, localMetrics)
            }
        }
    }

    private fun StringBuilder.appendCurrentMetrics(metrics: PerformanceMetrics) {
        appendLine("系统级性能")
        appendLine("  进程ID: ${metrics.processId}")
        appendLine("  采样次数: ${metrics.sampleCount}")
        appendLine("  启动时间: ${if (metrics.startupTime > 0) "${metrics.startupTime}ms" else "测量中..."}")
        appendLine("  CPU使用: ${if (metrics.cpuUsage >= 0f) "${"%.2f".format(metrics.cpuUsage)}%" else "测量中..."}")
        appendLine("  总内存PSS: ${metrics.totalMemoryPss / 1024}MB ★公平对比")
        if (metrics.mode == PlaybackMode.SERVICE_MODE && metrics.processId != android.os.Process.myPid()) {
            appendLine("    ├─ 主进程: ${metrics.mainProcessMemoryPss / 1024}MB")
            appendLine("    └─ Service进程: ${metrics.memoryPss / 1024}MB")
        }
        appendLine("  进程内存PSS: ${metrics.memoryPss / 1024}MB")
        appendLine("  Private Dirty: ${metrics.memoryPrivateDirty / 1024}MB")
        appendLine("  线程数: ${metrics.threadCount}")
        appendLine()

        appendLine("播放状态")
        appendLine("  当前位置: ${metrics.currentPosition / 1000}s / ${metrics.duration / 1000}s")
        if (metrics.duration > 0) {
            val progress = (metrics.currentPosition * 100f / metrics.duration)
            appendLine("  进度: ${"%.1f".format(progress)}%")
        }
        appendLine()

        // 视频专属指标
        val vm = metrics.videoMetrics
        appendLine("视频质量指标")
        if (vm.videoWidth > 0 && vm.videoHeight > 0) {
            appendLine("  分辨率: ${vm.videoWidth}x${vm.videoHeight}")
        }
        if (vm.videoFrameRate > 0) {
            appendLine("  帧率: ${"%.1f".format(vm.videoFrameRate)}fps")
        }
        if (vm.videoBitrate > 0) {
            appendLine("  比特率: ${vm.videoBitrate / 1000}kbps")
        }
        appendLine()

        appendLine("帧渲染统计")
        appendLine("  总渲染帧数: ${vm.totalRenderedFrames}")
        appendLine("  丢帧数: ${vm.droppedFrames}")
        appendLine("  丢帧率: ${"%.2f".format(vm.droppedFrameRate)}%")
        if (vm.averageFrameRenderTime > 0) {
            appendLine("  平均帧渲染时间: ${"%.2f".format(vm.averageFrameRenderTime)}ms")
        }
        if (vm.maxFrameRenderTime > 0) {
            appendLine("  最大帧渲染时间: ${vm.maxFrameRenderTime}ms")
        }
        appendLine()

        appendLine("缓冲事件")
        appendLine("  缓冲次数: ${vm.bufferingCount}")
        if (vm.totalBufferingDuration > 0) {
            appendLine("  总缓冲时长: ${vm.totalBufferingDuration}ms")
            appendLine("  平均缓冲时长: ${"%.1f".format(vm.averageBufferingDuration)}ms")
        }
        appendLine("  当前状态: ${if (vm.isCurrentlyBuffering) "缓冲中" else "正常"}")
        appendLine()

        appendLine("稳定性")
        appendLine("  状态变化次数: ${vm.stateChangeCount}")
        appendLine("  错误次数: ${vm.errorCount}")
        if (vm.lastError != null) {
            appendLine("  最后错误: ${vm.lastError}")
        }
        appendLine()
    }

    private fun StringBuilder.appendAggregatedMetrics(metrics: List<PerformanceMetrics>) {
        val startupTimes = metrics.filter { it.startupTime > 0 }.map { it.startupTime }
        if (startupTimes.isNotEmpty()) {
            val avgStartup = startupTimes.average()
            val minStartup = startupTimes.minOrNull() ?: 0L
            val maxStartup = startupTimes.maxOrNull() ?: 0L
            appendLine("  启动时间: 平均${avgStartup.toInt()}ms (${minStartup}~${maxStartup}ms)")
        }

        val cpuValues = metrics.map { it.cpuUsage }.filter { it >= 0f }
        if (cpuValues.isNotEmpty()) {
            val avgCpu = cpuValues.average()
            appendLine("  CPU使用: 平均${"%.2f".format(avgCpu)}%")
        }

        val totalMemAvg = metrics.map { it.totalMemoryPss }.average() / 1024
        appendLine("  总内存PSS: 平均${"%.1f".format(totalMemAvg)}MB")

        val totalFrames = metrics.sumOf { it.videoMetrics.totalRenderedFrames }
        val totalDropped = metrics.sumOf { it.videoMetrics.droppedFrames }
        if (totalFrames > 0) {
            val dropRate = (totalDropped.toFloat() / totalFrames.toFloat()) * 100f
            appendLine("  总渲染帧: ${totalFrames}, 总丢帧: ${totalDropped} (${"%.2f".format(dropRate)}%)")
        }

        val totalBufferCount = metrics.sumOf { it.videoMetrics.bufferingCount }
        val totalBufferDuration = metrics.sumOf { it.videoMetrics.totalBufferingDuration }
        if (totalBufferCount > 0) {
            appendLine("  总缓冲次数: ${totalBufferCount}, 总时长: ${totalBufferDuration}ms")
        }
    }

    private fun StringBuilder.appendComparison(
        serviceMetrics: List<PerformanceMetrics>,
        localMetrics: List<PerformanceMetrics>
    ) {
        // 启动时间对比
        val sStartup = serviceMetrics.filter { it.startupTime > 0 }.map { it.startupTime }
        val lStartup = localMetrics.filter { it.startupTime > 0 }.map { it.startupTime }
        if (sStartup.isNotEmpty() && lStartup.isNotEmpty()) {
            val diff = sStartup.average() - lStartup.average()
            appendLine("启动时间: Service比Local ${if (diff > 0) "慢" else "快"} ${Math.abs(diff).toInt()}ms")
        }

        // 总内存对比
        val sMemAvg = serviceMetrics.map { it.totalMemoryPss }.average() / 1024
        val lMemAvg = localMetrics.map { it.totalMemoryPss }.average() / 1024
        val memDiff = sMemAvg - lMemAvg
        appendLine("总内存: Service比Local ${if (memDiff > 0) "多" else "少"} ${"%.1f".format(Math.abs(memDiff))}MB")

        // 丢帧率对比
        val sTotalFrames = serviceMetrics.sumOf { it.videoMetrics.totalRenderedFrames }
        val sDropped = serviceMetrics.sumOf { it.videoMetrics.droppedFrames }
        val lTotalFrames = localMetrics.sumOf { it.videoMetrics.totalRenderedFrames }
        val lDropped = localMetrics.sumOf { it.videoMetrics.droppedFrames }

        if (sTotalFrames > 0 && lTotalFrames > 0) {
            val sDropRate = (sDropped.toFloat() / sTotalFrames) * 100f
            val lDropRate = (lDropped.toFloat() / lTotalFrames) * 100f
            appendLine("丢帧率: Service ${"%.2f".format(sDropRate)}% vs Local ${"%.2f".format(lDropRate)}%")
        }

        // 缓冲次数对比
        val sBufferCount = serviceMetrics.sumOf { it.videoMetrics.bufferingCount }
        val lBufferCount = localMetrics.sumOf { it.videoMetrics.bufferingCount }
        appendLine("缓冲次数: Service ${sBufferCount}次 vs Local ${lBufferCount}次")
    }
}
