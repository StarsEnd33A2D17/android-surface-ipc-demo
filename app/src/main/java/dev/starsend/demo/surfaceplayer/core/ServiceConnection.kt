package dev.starsend.demo.surfaceplayer.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import dev.starsend.demo.player.IPlayerService

/**
 * Service连接管理器 - 统一处理AIDL Service绑定
 */
class PlayerServiceConnection(
    private val context: Context,
    private val serviceClass: Class<*>,
    private val onConnected: (IPlayerService) -> Unit,
    private val onDisconnected: () -> Unit
) : ServiceConnection {

    var playerService: IPlayerService? = null
        private set

    var isBound = false
        private set

    companion object {
        private const val TAG = "PlayerServiceConnection"
    }

    override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
        Log.d(TAG, "Service connected: $name")
        playerService = IPlayerService.Stub.asInterface(service)
        playerService?.let { onConnected(it) }
    }

    override fun onServiceDisconnected(name: ComponentName?) {
        Log.d(TAG, "Service disconnected: $name")
        playerService = null
        onDisconnected()
    }

    fun bind() {
        if (isBound) return
        Log.d(TAG, "Binding service...")
        val intent = Intent(context, serviceClass)
        isBound = context.bindService(intent, this, Context.BIND_AUTO_CREATE)
    }

    fun unbind() {
        if (!isBound) return
        Log.d(TAG, "Unbinding service...")
        try {
            context.unbindService(this)
        } catch (e: Exception) {
            Log.e(TAG, "Error unbinding service", e)
        }
        isBound = false
        playerService = null
    }
}
