package dev.starsend.demo.surfaceplayer.core

import android.view.Surface

/**
 * 统一的播放器接口 - 定义通用的播放操作
 * 由LocalPlayer和RemotePlayerAdapter实现
 */
interface IPlayer {
    /**
     * 设置渲染Surface
     */
    fun setSurface(surface: Surface?)

    /**
     * 播放视频
     * @param videoPath 视频路径
     * @param onFirstFrame 首帧渲染回调
     */
    fun play(videoPath: String, onFirstFrame: (() -> Unit)? = null)

    /**
     * 暂停播放
     */
    fun pause()

    /**
     * 停止播放
     */
    fun stop()

    /**
     * 释放资源
     */
    fun release()

    /**
     * 判断是否正在播放
     */
    fun isPlaying(): Boolean

    /**
     * 获取当前播放位置 (ms)
     */
    fun getCurrentPosition(): Long

    /**
     * 获取视频总时长 (ms)
     */
    fun getDuration(): Long
}

