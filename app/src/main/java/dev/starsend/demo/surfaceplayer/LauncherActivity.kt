package dev.starsend.demo.surfaceplayer

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import dev.starsend.demo.surfaceplayer.databinding.ActivityLauncherBinding

/**
 * 启动器Activity - 提供三个入口按钮
 */
class LauncherActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLauncherBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLauncherBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupButtons()
    }

    private fun setupButtons() {
        binding.btnRemotePlayer.setOnClickListener {
            startActivity(Intent(this, RemotePlayerActivity::class.java))
        }

        binding.btnLocalPlayer.setOnClickListener {
            startActivity(Intent(this, LocalPlayerActivity::class.java))
        }

        binding.btnDualPlayer.setOnClickListener {
            startActivity(Intent(this, DualPlayerActivity::class.java))
        }
    }
}

