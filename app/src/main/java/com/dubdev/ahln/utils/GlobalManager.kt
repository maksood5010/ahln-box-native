package com.dubdev.ahln.utils

import com.dubdev.ahln.models.DoorState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow

object GlobalManager {
    var enableRelaunch: Boolean = true
    var mqttClient: MQTTClient? = null
    val activeLiveUserIds = mutableListOf<String>()

    val door1State = MutableStateFlow(DoorState.Locked)
    val door2State = MutableStateFlow(DoorState.Locked)
    val door3State = MutableStateFlow(DoorState.Locked)
    val allDoorState = MutableStateFlow("FF")


    var door1Job: Job? = null
    var door2Job: Job? = null
    var door3Job: Job? = null

    var port = "/dev/ttyS3"
    var baudRate = "115200"
    fun isJsonObject(message: String): Boolean {
        return message.trim().startsWith("{") && message.trim().endsWith("}")
    }
}