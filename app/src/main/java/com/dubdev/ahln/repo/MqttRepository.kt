package com.dubdev.ahln.repo

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

object MqttRepository {
    private val _mqttMessageLiveData = MutableLiveData<Pair<String, String>>()
    val mqttMessageLiveData: LiveData<Pair<String, String>> get() = _mqttMessageLiveData

    private val _internetLiveData = MutableLiveData<Boolean>()
    val internetLiveData: LiveData<Boolean> get() = _internetLiveData

    private val _messageLiveData = MutableLiveData<String>()
    val messageLiveData: LiveData<String> get() = _messageLiveData

    fun postMessage(message: Pair<String, String>) {
        _mqttMessageLiveData.postValue(message)
    }
    fun postData(isConnected: Boolean) {
        _internetLiveData.postValue(isConnected)
    }
    fun postText(text: String) {
        _messageLiveData.postValue(text)
    }
}