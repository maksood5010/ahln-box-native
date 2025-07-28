package com.dubdev.ahln.api

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object ApiJobQueue {
    private val jobList = mutableListOf<suspend () -> Unit>()
    private var isNetworkAvailable = false
    private var isProcessing = false

    fun setNetworkAvailable(available: Boolean) {
        isNetworkAvailable = available
        if (available) processJobs()
    }

    fun addJob(job: suspend () -> Unit) {
        jobList.add(job)
        processJobs()
    }

    private fun processJobs() {
        if (!isNetworkAvailable || isProcessing || jobList.isEmpty()) {
            Log.i("API", "processJobs: Scheduled for later")
            return
        }

        isProcessing = true
        CoroutineScope(Dispatchers.IO).launch {
            while (jobList.isNotEmpty() && isNetworkAvailable) {
                try {
                    val job = jobList.removeAt(0)
                    job.invoke()
                } catch (e: Exception) {
                    e.printStackTrace()
                    // Add job back if needed (optional)
                }
            }
            isProcessing = false
        }
    }
}
