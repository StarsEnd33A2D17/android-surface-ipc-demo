package dev.starsend.demo.surfaceplayer

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import dev.starsend.demo.player.IPlayerService
import dev.starsend.demo.player.PlayerService
import dev.starsend.demo.surfaceplayer.core.PlaybackController
import dev.starsend.demo.surfaceplayer.core.PerformanceMetricsManager
import dev.starsend.demo.surfaceplayer.core.PerformanceMetricsProvider
import dev.starsend.demo.surfaceplayer.core.PlayerFactory
import dev.starsend.demo.surfaceplayer.core.SurfaceViewHelper
import dev.starsend.demo.surfaceplayer.core.UIStateCallback
import dev.starsend.demo.surfaceplayer.core.UIStateManager
import dev.starsend.demo.surfaceplayer.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity(), UIStateCallback, PerformanceMetricsProvider {

    private lateinit var binding: ActivityMainBinding
    private lateinit var surfaceViewHelper: SurfaceViewHelper
    private lateinit var uiStateManager: UIStateManager
    private lateinit var playbackController: PlaybackController
    private lateinit var metricsManager: PerformanceMetricsManager
    private var performanceMonitor: PerformanceMonitor? = null

    // Service connection
    private var playerService: IPlayerService? = null
    private lateinit var serviceConnection: ServiceConnection

    private var currentMode = PlaybackMode.SERVICE_MODE

    private lateinit var errorHandler: dev.starsend.demo.surfaceplayer.core.ErrorHandler

    // 性能详情对话框实例（保持引用以实时更新）
    private var performanceDialog: dev.starsend.demo.surfaceplayer.ui.PerformanceDetailsDialog? = null

    companion object {
        private const val TAG = "MainActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        Log.d(TAG, "MainActivity onCreate - Process: ${android.os.Process.myPid()}")

        // Initialize core components
        initializeComponents()
        setupUI()
        initializeMode()

        // 设置悬浮按钮点击事件
        binding.fabDetails.setOnClickListener {
            showPerformanceDetailsDialog()
        }
    }

    private fun initializeComponents() {
        // Initialize managers
        metricsManager = PerformanceMetricsManager()
        uiStateManager = UIStateManager(this)
        performanceMonitor = PerformanceMonitor(this)
        errorHandler = dev.starsend.demo.surfaceplayer.core.ErrorHandler(this)

        // Initialize surface view helper
        surfaceViewHelper = SurfaceViewHelper(binding.surfaceView)
        surfaceViewHelper.setSurfaceReadyListener {
            onSurfaceReady()
        }

        // Initialize playback controller
        playbackController = PlaybackController(uiStateManager, performanceMonitor, metricsManager)
        playbackController.setSurfaceViewHelper(surfaceViewHelper)

        // Initialize service connection
        setupServiceConnection()
    }

    private fun setupServiceConnection() {
        serviceConnection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                Log.d(TAG, "Service connected")
                playerService = IPlayerService.Stub.asInterface(service)

                // Create and switch to remote player adapter
                val remoteAdapter = dev.starsend.demo.surfaceplayer.RemotePlayerAdapter()
                remoteAdapter.setPlayerService(playerService)

                playbackController.switchPlayer(remoteAdapter, PlaybackMode.SERVICE_MODE)

                if (surfaceViewHelper.isSurfaceReady) {
                    onSurfaceReady()
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                Log.d(TAG, "Service disconnected")
                playerService = null
                uiStateManager.updateStatus("Service disconnected")
            }
        }
    }

    private fun setupUI() {
        setupModeSwitch()
        setupButtons()
    }

    private fun setupModeSwitch() {
        binding.rgPlaybackMode.setOnCheckedChangeListener { _, checkedId ->
            val newMode = when (checkedId) {
                R.id.rbServiceMode -> PlaybackMode.SERVICE_MODE
                R.id.rbLocalMode -> PlaybackMode.LOCAL_MODE
                else -> PlaybackMode.SERVICE_MODE
            }

            if (newMode != currentMode) {
                switchMode(newMode)
            }
        }
    }

    private fun setupButtons() {
        binding.btnPlay.setOnClickListener { playbackController.play() }
        binding.btnPause.setOnClickListener { playbackController.pause() }
        binding.btnStop.setOnClickListener { playbackController.stop() }
    }

    private fun initializeMode() {
        currentMode = PlaybackMode.SERVICE_MODE
        binding.rbServiceMode.isChecked = true
        bindPlayerService()
    }

    private fun switchMode(newMode: PlaybackMode) {
        Log.d(TAG, "Switching mode to $newMode")
        currentMode = newMode

        // Release previous player
        playbackController.release()

        when (newMode) {
            PlaybackMode.SERVICE_MODE -> {
                bindPlayerService()
            }
            PlaybackMode.LOCAL_MODE -> {
                unbindPlayerService()
                val localPlayer = LocalPlayer(this)
                // Set video size callback to maintain aspect ratio
                localPlayer.setVideoSizeCallback { width, height ->
                    surfaceViewHelper.setVideoSize(width, height)
                }
                playbackController.switchPlayer(localPlayer, PlaybackMode.LOCAL_MODE)
                if (surfaceViewHelper.isSurfaceReady) {
                    onSurfaceReady()
                }
            }
        }
    }

    private fun bindPlayerService() {
        val intent = Intent(this, PlayerService::class.java)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        uiStateManager.updateStatus("Binding service...")
    }

    private fun unbindPlayerService() {
        try {
            unbindService(serviceConnection)
        } catch (e: Exception) {
            Log.e(TAG, "Error unbinding service", e)
        }
        playerService = null
    }

    private fun onSurfaceReady() {
        Log.d(TAG, "Surface ready")
        val surface = surfaceViewHelper.getSurface()
        if (surface != null) {
            playbackController.setSurface(surface)
        }
    }

    private fun showPerformanceDetailsDialog() {
        // 如果对话框已经打开，只更新数据
        if (performanceDialog?.isShowing == true) {
            performanceDialog?.updateMetrics(playbackController.getCurrentMetrics())
            return
        }

        // 创建新对话框
        performanceDialog = dev.starsend.demo.surfaceplayer.ui.PerformanceDetailsDialog(
            this,
            playbackController.getCurrentMetrics(),
            metricsManager
        )
        performanceDialog?.setOnDismissListener {
            performanceDialog = null
        }
        performanceDialog?.show()
    }

    override fun onStatusChanged(status: String) {
        runOnUiThread {
            binding.tvStatus.text = "Status: $status"
        }
    }

    override fun onPerformanceMetricsUpdated(metrics: PerformanceMetrics) {
        Log.d(TAG, "onPerformanceMetricsUpdated called - CPU: ${metrics.cpuUsage}, Memory: ${metrics.memoryPss}, SampleCount: ${metrics.sampleCount}")
        runOnUiThread {
            try {
                val text = uiStateManager.buildPerformanceMetricsText(metrics)
                binding.tvPerformanceSummary.text = text
                Log.d(TAG, "UI updated with performance summary")

                // 实时更新对话框（如果打开）
                performanceDialog?.updateMetrics(metrics)
            } catch (e: Exception) {
                Log.e(TAG, "Error updating performance UI", e)
            }
        }
    }

    override fun onMetricsSummaryUpdated(summary: String) {
        runOnUiThread {
            // Summary更新时不改变简洁显示，用户需点击FAB查看详情
            Log.i(TAG, "Metrics summary updated (view in details dialog)")

            // 更新对话框（如果打开）
            performanceDialog?.updateMetrics(playbackController.getCurrentMetrics())
        }
    }

    override fun getPlayerState(): PerformanceMonitor.PlayerState {
        return PerformanceMonitor.PlayerState(
            currentPosition = 0L,
            duration = 0L,
            isPlaying = false
        )
    }

    override fun onDestroy() {
        Log.d(TAG, "MainActivity onDestroy")

        performanceMonitor?.stopMonitoring()
        playbackController.printFinalReport()
        playbackController.release()

        unbindPlayerService()

        // 关闭对话框
        performanceDialog?.dismiss()
        performanceDialog = null

        super.onDestroy()
    }
}
