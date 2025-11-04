package dev.starsend.demo.surfaceplayer.core

import dev.starsend.demo.surfaceplayer.PerformanceMonitor

/**
 * 性能指标提供者接口 - 统一获取播放器状态
 */
interface PerformanceMetricsProvider {
    fun getPlayerState(): PerformanceMonitor.PlayerState
}

