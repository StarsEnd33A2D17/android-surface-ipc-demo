package dev.starsend.demo.surfaceplayer

import android.util.Log
import android.view.Surface
import dev.starsend.demo.player.IPlayerService

/**
 * 远程播放器适配器 - 将IPlayerService适配到简单的播放控制
 */
class RemotePlayerAdapter {

    private var playerService: IPlayerService? = null

    companion object {
        private const val TAG = "RemotePlayerAdapter"
    }

    fun setPlayerService(service: IPlayerService?) {
        Log.d(TAG, "setPlayerService called")
        playerService = service
    }

    fun setSurface(surface: Surface?) {
        Log.d(TAG, "setSurface called: $surface")
        try {
            playerService?.setSurface(surface)
        } catch (e: Exception) {
            Log.e(TAG, "Error setting surface", e)
        }
    }

    fun play(videoPath: String) {
        Log.d(TAG, "play called: $videoPath")
        try {
            playerService?.play(videoPath)
        } catch (e: Exception) {
            Log.e(TAG, "Error playing", e)
        }
    }

    fun pause() {
        Log.d(TAG, "pause called")
        try {
            playerService?.pause()
        } catch (e: Exception) {
            Log.e(TAG, "Error pausing", e)
        }
    }

    fun stop() {
        Log.d(TAG, "stop called")
        try {
            playerService?.stop()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping", e)
        }
    }

    fun release() {
        Log.d(TAG, "release called")
        try {
            playerService?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing", e)
        }
    }
}

