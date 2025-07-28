package com.dubdev.ahln.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.dubdev.ahln.service.MqttForegroundService
import com.google.firebase.crashlytics.FirebaseCrashlytics

class InternetConnectionListener(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) {
            android.widget.Toast.makeText(context, "Internet connection lost", android.widget.Toast.LENGTH_SHORT).show()
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            FirebaseCrashlytics.getInstance().log("Internet connection lost on boxId : $boxId")
        }

        override fun onAvailable(network: Network) {
//            android.widget.Toast.makeText(context, "Internet connection available", android.widget.Toast.LENGTH_SHORT).show()
            Log.d("InternetConnectionListener", "InternetConnectionListener:onAvailable ")
//            MqttForegroundService.instance?.reconnect()
        }
    }

    fun register() {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        connectivityManager.registerNetworkCallback(request, networkCallback)
    }

    fun unregister() {
        connectivityManager.unregisterNetworkCallback(networkCallback)
    }
}
