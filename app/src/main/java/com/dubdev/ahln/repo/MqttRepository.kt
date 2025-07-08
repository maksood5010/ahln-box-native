package com.dubdev.ahln.repo

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

object MqttRepository {
    private val _mqttMessageLiveData = MutableLiveData<Pair<String, String>>()
    val mqttMessageLiveData: LiveData<Pair<String, String>> get() = _mqttMessageLiveData

    fun postMessage(message: Pair<String, String>) {
        _mqttMessageLiveData.postValue(message)
    }
}