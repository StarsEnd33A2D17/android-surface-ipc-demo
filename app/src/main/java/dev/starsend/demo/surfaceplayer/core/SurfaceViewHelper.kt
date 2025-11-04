package dev.starsend.demo.surfaceplayer.core

import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup

/**
 * SurfaceView管理助手 - 统一处理Surface生命周期和视频比例
 */
class SurfaceViewHelper(private val surfaceView: SurfaceView) {

    private var surfaceReadyListener: (() -> Unit)? = null
    private var surfaceDestroyedListener: (() -> Unit)? = null
    private var surfaceChangedListener: ((width: Int, height: Int) -> Unit)? = null

    var isSurfaceReady = false
        private set

    private var videoWidth = 0
    private var videoHeight = 0

    companion object {
        private const val TAG = "SurfaceViewHelper"
    }

    init {
        setupSurfaceCallback()
    }

    fun setSurfaceReadyListener(listener: (() -> Unit)?) {
        surfaceReadyListener = listener
    }

    fun setSurfaceDestroyedListener(listener: (() -> Unit)?) {
        surfaceDestroyedListener = listener
    }

    fun setSurfaceChangedListener(listener: ((width: Int, height: Int) -> Unit)?) {
        surfaceChangedListener = listener
    }

    /**
     * 设置视频尺寸并调整SurfaceView以保持原始比例
     */
    fun setVideoSize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) {
            Log.w(TAG, "Invalid video size: ${width}x${height}")
            return
        }

        videoWidth = width
        videoHeight = height
        Log.d(TAG, "Video size set to ${width}x${height}")

        surfaceView.post {
            adjustAspectRatio()
        }
    }

    private fun adjustAspectRatio() {
        if (videoWidth <= 0 || videoHeight <= 0) {
            return
        }

        val parent = surfaceView.parent as? ViewGroup ?: return
        val parentWidth = parent.width
        val parentHeight = parent.height

        if (parentWidth <= 0 || parentHeight <= 0) {
            Log.w(TAG, "Parent size not ready: ${parentWidth}x${parentHeight}")
            return
        }

        val videoAspectRatio = videoWidth.toFloat() / videoHeight.toFloat()
        val parentAspectRatio = parentWidth.toFloat() / parentHeight.toFloat()

        val layoutParams = surfaceView.layoutParams

        if (videoAspectRatio > parentAspectRatio) {
            // 视频更宽，以宽度为准
            layoutParams.width = parentWidth
            layoutParams.height = (parentWidth / videoAspectRatio).toInt()
        } else {
            // 视频更高，以高度为准
            layoutParams.height = parentHeight
            layoutParams.width = (parentHeight * videoAspectRatio).toInt()
        }

        surfaceView.layoutParams = layoutParams
        Log.d(TAG, "Adjusted SurfaceView size to ${layoutParams.width}x${layoutParams.height} " +
                "for video ${videoWidth}x${videoHeight}, parent ${parentWidth}x${parentHeight}")
    }

    private fun setupSurfaceCallback() {
        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                Log.d(TAG, "Surface created")
                isSurfaceReady = true
                surfaceReadyListener?.invoke()
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                Log.d(TAG, "Surface changed: ${width}x${height}")
                surfaceChangedListener?.invoke(width, height)
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                Log.d(TAG, "Surface destroyed")
                isSurfaceReady = false
                surfaceDestroyedListener?.invoke()
            }
        })
    }

    fun getSurface(): Surface? = surfaceView.holder.surface
}
