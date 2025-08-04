package com.dubdev.ahln.service

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.fragment.app.FragmentActivity
import com.dubdev.ahln.fragments.DimDialogFragment

class InactivityHandler(
    private val context: FragmentActivity,
    private val timeoutMillis: Long = 5 * 60 * 1000L,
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
            onSHowDialog()
            dimDialog = DimDialogFragment {
                resetTimer() // Called when user touches the dialog
            }
            dimDialog?.show(context.supportFragmentManager, "DimDialog")
        }
    }

    fun stop() {
        handler.removeCallbacks(runnable)
        dimDialog?.dismissAllowingStateLoss()
        dimDialog = null
    }

}

interface DimDialogCallback {
    fun onDialogAction()
}
