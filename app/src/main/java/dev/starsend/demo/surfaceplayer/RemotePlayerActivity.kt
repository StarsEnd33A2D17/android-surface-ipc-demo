package dev.starsend.demo.surfaceplayer

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.view.SurfaceHolder
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import dev.starsend.demo.player.IPlayerService
import dev.starsend.demo.surfaceplayer.databinding.ActivityRemotePlayerBinding

/**
 * 跨进程Service播放器Activity
 */
class RemotePlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRemotePlayerBinding
    private var playerService: IPlayerService? = null
    private var isSurfaceReady = false

    companion object {
        private const val TAG = "RemotePlayerActivity"
        private const val VIDEO_PATH = "android.resource://dev.starsend.demo.surfaceplayer/raw/sample"
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.d(TAG, "Service connected")
            playerService = IPlayerService.Stub.asInterface(service)
            binding.tvStatus.text = "Status: Service connected"

            if (isSurfaceReady) {
                setSurfaceToService()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.d(TAG, "Service disconnected")
            playerService = null
            binding.tvStatus.text = "Status: Service disconnected"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRemotePlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupSurface()
        setupButtons()
        bindService()
    }

    private fun setupSurface() {
        binding.surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                Log.d(TAG, "Surface created")
                isSurfaceReady = true
                setSurfaceToService()
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                Log.d(TAG, "Surface changed: ${width}x${height}")
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                Log.d(TAG, "Surface destroyed")
                isSurfaceReady = false
            }
        })
    }

    private fun setSurfaceToService() {
        playerService?.let { service ->
            val surface = binding.surfaceView.holder.surface
            Log.d(TAG, "Setting surface to service: $surface")
            service.setSurface(surface)
        }
    }

    private fun setupButtons() {
        binding.btnPlay.setOnClickListener {
            playerService?.let {
                Log.d(TAG, "Play button clicked")
                it.play(VIDEO_PATH)
                binding.tvStatus.text = "Status: Playing"
            } ?: run {
                Toast.makeText(this, "Service not connected", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnPause.setOnClickListener {
            playerService?.let {
                Log.d(TAG, "Pause button clicked")
                it.pause()
                binding.tvStatus.text = "Status: Paused"
            }
        }

        binding.btnStop.setOnClickListener {
            playerService?.let {
                Log.d(TAG, "Stop button clicked")
                it.stop()
                binding.tvStatus.text = "Status: Stopped"
            }
        }
    }

    private fun bindService() {
        val intent = Intent(this, dev.starsend.demo.player.PlayerService::class.java)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        binding.tvStatus.text = "Status: Binding service..."
    }

    override fun onDestroy() {
        Log.d(TAG, "onDestroy")
        playerService?.release()
        unbindService(serviceConnection)
        super.onDestroy()
    }
}

