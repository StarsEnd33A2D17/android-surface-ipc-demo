package dev.starsend.demo.surfaceplayer.core

import android.content.Context
import android.util.Log
import android.widget.Toast

class ErrorHandler(private val context: Context) {
    fun handleError(error: Throwable, message: String? = null) {
        Log.e("ErrorHandler", message ?: error.message ?: "Unknown error", error)
        Toast.makeText(context, message ?: error.message ?: "发生错误", Toast.LENGTH_LONG).show()
    }
}

