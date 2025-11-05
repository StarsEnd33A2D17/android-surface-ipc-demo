package dev.starsend.demo.player

import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.Surface

class PlayerService : Service() {

    private var playerManager: ExoPlayerManager? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        private const val TAG = "PlayerService"
    }

    private val binder = object : IPlayerService.Stub() {
        override fun setSurface(surface: Surface?) {
            Log.d(TAG, "setSurface called: $surface")
            mainHandler.post {
                getPlayerManager().setSurface(surface)
            }
        }

        override fun play(videoPath: String?) {
            Log.d(TAG, "play called: $videoPath")
            if (videoPath == null) {
                Log.e(TAG, "videoPath is null")
                return
            }

            mainHandler.post {
                try {
                    getPlayerManager().play(videoPath)
                } catch (e: Exception) {
                    Log.e(TAG, "Error playing video", e)
                }
            }
        }

        override fun pause() {
            Log.d(TAG, "pause called")
            mainHandler.post {
                getPlayerManager().pause()
            }
        }

        override fun stop() {
            Log.d(TAG, "stop called")
            mainHandler.post {
                getPlayerManager().stop()
            }
        }

        override fun release() {
            Log.d(TAG, "release called")
            mainHandler.post {
                getPlayerManager().release()
                playerManager = null
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "PlayerService onCreate - Process: ${android.os.Process.myPid()}")
    }

    override fun onBind(intent: Intent?): IBinder {
        Log.d(TAG, "PlayerService onBind")
        return binder
    }

    override fun onDestroy() {
        Log.d(TAG, "PlayerService onDestroy")
        mainHandler.post {
            playerManager?.release()
            playerManager = null
        }
        super.onDestroy()
    }

    private fun getPlayerManager(): ExoPlayerManager {
        return playerManager ?: run {
            ExoPlayerManager(this).also { playerManager = it }
        }
    }
}
