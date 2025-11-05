package dev.starsend.demo.surfaceplayer

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.view.SurfaceHolder
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import dev.starsend.demo.player.IPlayerService
import dev.starsend.demo.surfaceplayer.databinding.ActivityDualPlayerBinding

/**
 * 双播放器Activity - 同屏显示跨进程和本地播放器
 */
class DualPlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDualPlayerBinding

    // Remote player
    private var playerService: IPlayerService? = null
    private var isRemoteSurfaceReady = false

    // Local player
    private var exoPlayer: ExoPlayer? = null
    private var isLocalSurfaceReady = false

    companion object {
        private const val TAG = "DualPlayerActivity"
        private const val VIDEO_PATH = "android.resource://dev.starsend.demo.surfaceplayer/raw/sample"
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.d(TAG, "Service connected")
            playerService = IPlayerService.Stub.asInterface(service)
            binding.tvRemoteStatus.text = "Remote: Service connected"

            if (isRemoteSurfaceReady) {
                setRemoteSurface()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.d(TAG, "Service disconnected")
            playerService = null
            binding.tvRemoteStatus.text = "Remote: Service disconnected"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDualPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRemoteSurface()
        setupLocalSurface()
        setupButtons()

        bindService()
        initializeLocalPlayer()
    }

    private fun setupRemoteSurface() {
        binding.surfaceViewRemote.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                Log.d(TAG, "Remote surface created")
                isRemoteSurfaceReady = true
                setRemoteSurface()
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                Log.d(TAG, "Remote surface changed: ${width}x${height}")
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                Log.d(TAG, "Remote surface destroyed")
                isRemoteSurfaceReady = false
            }
        })
    }

    private fun setupLocalSurface() {
        binding.surfaceViewLocal.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                Log.d(TAG, "Local surface created")
                isLocalSurfaceReady = true
                exoPlayer?.setVideoSurface(holder.surface)
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                Log.d(TAG, "Local surface changed: ${width}x${height}")
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                Log.d(TAG, "Local surface destroyed")
                isLocalSurfaceReady = false
            }
        })
    }

    private fun setRemoteSurface() {
        playerService?.let { service ->
            val surface = binding.surfaceViewRemote.holder.surface
            Log.d(TAG, "Setting remote surface to service: $surface")
            service.setSurface(surface)
        }
    }

    private fun bindService() {
        val intent = Intent(this, dev.starsend.demo.player.PlayerService::class.java)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        binding.tvRemoteStatus.text = "Remote: Binding service..."
    }

    private fun initializeLocalPlayer() {
        exoPlayer = ExoPlayer.Builder(this).build().also { player ->
            if (isLocalSurfaceReady) {
                player.setVideoSurface(binding.surfaceViewLocal.holder.surface)
            }
        }
        binding.tvLocalStatus.text = "Local: Player initialized"
    }

    private fun setupButtons() {
        // Remote player controls
        binding.btnRemotePlay.setOnClickListener {
            playerService?.let {
                Log.d(TAG, "Remote play button clicked")
                it.play(VIDEO_PATH)
                binding.tvRemoteStatus.text = "Remote: Playing"
            } ?: run {
                Toast.makeText(this, "Service not connected", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnRemotePause.setOnClickListener {
            playerService?.let {
                Log.d(TAG, "Remote pause button clicked")
                it.pause()
                binding.tvRemoteStatus.text = "Remote: Paused"
            }
        }

        binding.btnRemoteStop.setOnClickListener {
            playerService?.let {
                Log.d(TAG, "Remote stop button clicked")
                it.stop()
                binding.tvRemoteStatus.text = "Remote: Stopped"
            }
        }

        // Local player controls
        binding.btnLocalPlay.setOnClickListener {
            exoPlayer?.let { player ->
                Log.d(TAG, "Local play button clicked")
                val mediaItem = MediaItem.fromUri(Uri.parse(VIDEO_PATH))
                player.setMediaItem(mediaItem)
                player.prepare()
                player.playWhenReady = true
                binding.tvLocalStatus.text = "Local: Playing"
            }
        }

        binding.btnLocalPause.setOnClickListener {
            exoPlayer?.let { player ->
                Log.d(TAG, "Local pause button clicked")
                player.pause()
                binding.tvLocalStatus.text = "Local: Paused"
            }
        }

        binding.btnLocalStop.setOnClickListener {
            exoPlayer?.let { player ->
                Log.d(TAG, "Local stop button clicked")
                player.stop()
                binding.tvLocalStatus.text = "Local: Stopped"
            }
        }
    }

    override fun onDestroy() {
        Log.d(TAG, "onDestroy")
        playerService?.release()
        unbindService(serviceConnection)
        exoPlayer?.release()
        exoPlayer = null
        super.onDestroy()
    }
}

