package com.dubdev.ahln.service

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.dubdev.ahln.fragments.DimDialogFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class InactivityHandler(
    private val context: FragmentActivity,
    private val timeoutMillis: Long =  60 * 1000L,
    private val onSHowDialog: () -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private var dimDialog: DimDialogFragment? = null

    private val runnable = Runnable {
        Log.d("runnable", "Showing Dialog Now: ")
        showDimDialog()
    }

    fun startTimer() {
        Log.d("TAG", "startTimer: ")
        resetTimer()
    }

    fun resetTimer() {
        Log.d("TAG", "reset InActivity Timer: ")
        stop()
        handler.postDelayed(runnable, timeoutMillis)
    }

    private fun showDimDialog() {
        if (dimDialog?.isVisible != true) {
            if (context.isFinishing || context.isDestroyed) {
                Log.w("InactivityHandler", "Activity not in valid state to show dialog")
                return
            }
            context.lifecycleScope.launch(Dispatchers.Main) {
                context.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    if (dimDialog?.isVisible == true) return@repeatOnLifecycle
                    onSHowDialog()
                    dimDialog = DimDialogFragment {
                        resetTimer() // Called when user touches the dialog
                    }
                    try {
                        dimDialog?.show(context.supportFragmentManager, "DimDialog")
                    } catch (e: IllegalStateException) {
                        // fallback in case of state loss
                        Log.w("InactivityHandler", "Dialog show failed due to state loss", e)
                    }
                }
            }
        }
    }

    fun stop() {
        Log.d("TAG", "stop: inactivity dialog")
        handler.removeCallbacks(runnable)
        dimDialog?.dismissAllowingStateLoss()
        dimDialog = null
    }

}

interface DimDialogCallback {
    fun onDialogAction()
}
