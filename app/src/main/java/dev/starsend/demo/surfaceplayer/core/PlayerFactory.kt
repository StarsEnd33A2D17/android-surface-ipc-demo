package dev.starsend.demo.surfaceplayer.core

import android.content.Context
import dev.starsend.demo.surfaceplayer.LocalPlayer
import dev.starsend.demo.surfaceplayer.PlaybackMode
import dev.starsend.demo.surfaceplayer.RemotePlayerAdapter

/**
 * 播放器工厂 - 根据模式创建相应的播放器实现
 */
object PlayerFactory {

    fun createPlayer(context: Context, mode: PlaybackMode): IPlayer {
        return when (mode) {
            PlaybackMode.SERVICE_MODE -> {
                // 创建远程播放器适配器
                RemotePlayerAdapter()
            }
            PlaybackMode.LOCAL_MODE -> {
                // 创建本地播放器
                LocalPlayer(context)
            }
        }
    }
}
