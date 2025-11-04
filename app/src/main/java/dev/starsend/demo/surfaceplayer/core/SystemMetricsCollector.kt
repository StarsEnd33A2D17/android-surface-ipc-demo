package dev.starsend.demo.surfaceplayer.core

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.util.Log
import java.io.File

/**
 * 系统性能指标收集器 - 统一收集CPU、内存、线程等系统性能数据
 * 支持为指定 PID 采集（用于 Service 模式下采集远程进程信息）
 *
 * 注意：由于Android权限限制，CPU使用率通过 Debug.threadCpuTimeNanos() 估算
 */
class SystemMetricsCollector(context: Context) {

    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

    // 记录上一次采样的时间和CPU时间，用于计算增量
    private val lastCpuTime = mutableMapOf<Int, Long>()
    private val lastSampleTime = mutableMapOf<Int, Long>()

    // Callback to get metrics from remote service process
    var remoteMetricsProvider: ((pid: Int) -> SystemMetrics?)? = null

    companion object {
        private const val TAG = "SystemMetricsCollector"
        private const val NANOS_PER_SECOND = 1_000_000_000L
    }

    data class SystemMetrics(
        val cpuUsage: Float = 0f,
        val memoryPss: Long = 0L,
        val memoryPrivateDirty: Long = 0L,
        val threadCount: Int = 0
    )

    /**
     * 按批次为多个 pid 采集指标
     * 对于远程进程，优先使用 remoteMetricsProvider 获取内存和线程数
     */
    fun collectMetricsForPids(pids: IntArray): Map<Int, SystemMetrics> {
        val result = mutableMapOf<Int, SystemMetrics>()
        val currentTime = System.nanoTime()

        for (pid in pids) {
            // 对于远程进程，尝试使用远程指标提供者
            val remoteMetrics = remoteMetricsProvider?.invoke(pid)

            // CPU: 优先使用远程指标提供的CPU（如果>=0），否则对于主进程使用Debug API
            val cpuPct = if (remoteMetrics != null && remoteMetrics.cpuUsage >= 0f) {
                remoteMetrics.cpuUsage
            } else if (pid == android.os.Process.myPid()) {
                calculateCpuUsage(pid, currentTime)
            } else {
                -1f // 无法测量
            }

            // Memory和线程数：优先使用远程指标，否则尝试本地读取
            val memPss = remoteMetrics?.memoryPss ?: getMemoryPssForPid(pid)
            val memDirty = remoteMetrics?.memoryPrivateDirty ?: getMemoryPrivateDirtyForPid(pid)
            val threads = remoteMetrics?.threadCount ?: getThreadCountForPid(pid)

            result[pid] = SystemMetrics(
                cpuUsage = cpuPct,
                memoryPss = memPss,
                memoryPrivateDirty = memDirty,
                threadCount = threads
            )
        }

        return result
    }

    /**
     * 使用 Debug.threadCpuTimeNanos() 计算 CPU 使用率
     * 这只能用于当前进程
     */
    private fun calculateCpuUsage(pid: Int, currentTime: Long): Float {
        if (pid != android.os.Process.myPid()) {
            return -1f // 只能测量自己进程的CPU
        }

        val cpuTime = Debug.threadCpuTimeNanos()
        if (cpuTime < 0) {
            return -1f
        }

        val lastTime = lastSampleTime[pid]
        val lastCpu = lastCpuTime[pid]

        lastSampleTime[pid] = currentTime
        lastCpuTime[pid] = cpuTime

        if (lastTime == null || lastCpu == null) {
            // 第一次采样，返回-1表示正在测量
            return -1f
        }

        val timeDelta = currentTime - lastTime
        val cpuDelta = cpuTime - lastCpu

        if (timeDelta <= 0) {
            return 0f
        }

        // CPU使用率 = CPU时间增量 / 实际时间增量 * 100
        val usage = (cpuDelta.toFloat() / timeDelta.toFloat()) * 100f
        return usage.coerceIn(0f, 100f * Runtime.getRuntime().availableProcessors())
    }

    // backward-compatible single-pid collector
    fun collectMetrics(pid: Int? = null): SystemMetrics {
        val target = pid ?: android.os.Process.myPid()
        val map = collectMetricsForPids(intArrayOf(target))
        return map[target] ?: SystemMetrics()
    }

    /**
     * Seed - 为兼容性保留，但新实现不需要seed
     */
    fun seedJiffiesForPids(pids: IntArray) {
        val currentTime = System.nanoTime()
        for (pid in pids) {
            if (pid == android.os.Process.myPid()) {
                val cpuTime = Debug.threadCpuTimeNanos()
                if (cpuTime >= 0) {
                    lastSampleTime[pid] = currentTime
                    lastCpuTime[pid] = cpuTime
                    Log.d(TAG, "Seeded CPU time for pid=$pid: $cpuTime ns")
                }
            }
        }
    }

    private fun getMemoryPssForPid(pid: Int): Long {
        return try {
            val processMemoryInfo = activityManager.getProcessMemoryInfo(intArrayOf(pid))
            if (processMemoryInfo.isNotEmpty()) {
                val pss = processMemoryInfo[0].totalPss.toLong()
                Log.d(TAG, "Memory PSS for pid=$pid: $pss KB")
                pss
            } else {
                Log.w(TAG, "getProcessMemoryInfo returned empty array for pid=$pid")
                0L
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error reading memory PSS for pid=$pid: ${e.message}", e)
            0L
        }
    }

    private fun getMemoryPrivateDirtyForPid(pid: Int): Long {
        return try {
            val processMemoryInfo = activityManager.getProcessMemoryInfo(intArrayOf(pid))
            if (processMemoryInfo.isNotEmpty()) {
                val dirty = processMemoryInfo[0].totalPrivateDirty.toLong()
                Log.d(TAG, "Memory PrivateDirty for pid=$pid: $dirty KB")
                dirty
            } else {
                Log.w(TAG, "getProcessMemoryInfo returned empty array for pid=$pid (private dirty)")
                0L
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error reading memory private dirty for pid=$pid: ${e.message}", e)
            0L
        }
    }

    private fun getThreadCountForPid(pid: Int): Int {
        return try {
            val taskDir = File("/proc/$pid/task")
            val count = taskDir.listFiles()?.size ?: 0
            Log.d(TAG, "Thread count for pid=$pid: $count")
            count
        } catch (e: Exception) {
            Log.e(TAG, "Error reading thread count for pid=$pid: ${e.message}", e)
            0
        }
    }
}
