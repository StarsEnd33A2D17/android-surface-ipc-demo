package dev.starsend.demo.surfaceplayer

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.SurfaceHolder
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import dev.starsend.demo.surfaceplayer.databinding.ActivityLocalPlayerBinding

/**
 * 本地播放器Activity - 进程内播放
 */
class LocalPlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLocalPlayerBinding
    private var exoPlayer: ExoPlayer? = null
    private var isSurfaceReady = false

    companion object {
        private const val TAG = "LocalPlayerActivity"
        private const val VIDEO_PATH = "android.resource://dev.starsend.demo.surfaceplayer/raw/sample"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLocalPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupSurface()
        setupButtons()
        initializePlayer()
    }

    private fun setupSurface() {
        binding.surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                Log.d(TAG, "Surface created")
                isSurfaceReady = true
                exoPlayer?.setVideoSurface(holder.surface)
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

    private fun initializePlayer() {
        exoPlayer = ExoPlayer.Builder(this).build().also { player ->
            if (isSurfaceReady) {
                player.setVideoSurface(binding.surfaceView.holder.surface)
            }
        }
        binding.tvStatus.text = "Status: Player initialized"
    }

    private fun setupButtons() {
        binding.btnPlay.setOnClickListener {
            exoPlayer?.let { player ->
                Log.d(TAG, "Play button clicked")
                val mediaItem = MediaItem.fromUri(Uri.parse(VIDEO_PATH))
                player.setMediaItem(mediaItem)
                player.prepare()
                player.playWhenReady = true
                binding.tvStatus.text = "Status: Playing"
            }
        }

        binding.btnPause.setOnClickListener {
            exoPlayer?.let { player ->
                Log.d(TAG, "Pause button clicked")
                player.pause()
                binding.tvStatus.text = "Status: Paused"
            }
        }

        binding.btnStop.setOnClickListener {
            exoPlayer?.let { player ->
                Log.d(TAG, "Stop button clicked")
                player.stop()
                binding.tvStatus.text = "Status: Stopped"
            }
        }
    }

    override fun onDestroy() {
        Log.d(TAG, "onDestroy")
        exoPlayer?.release()
        exoPlayer = null
        super.onDestroy()
    }
}

