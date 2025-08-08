package com.dubdev.ahln.utils

import com.dubdev.ahln.R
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

    val door1Parcel = MutableStateFlow("0")
    val door2Parcel = MutableStateFlow("0")
    val door3Parcel = MutableStateFlow("0")
    val allDoorImageState = MutableStateFlow("0")


    var door1Job: Job? = null
    var door2Job: Job? = null
    var door3Job: Job? = null

    val port : String
    get() {
        return PreferencesManager.get<String>(Keys.LOCKER_PORT)?:"/dev/ttyS2"
    }
    val weightPort : String?
    get() {
        return PreferencesManager.get<String>(Keys.WEIGHT_PORT)
    }
    var baudRate = "115200"
    var baudRateWeight = "9600"
    val numberOfLockers: Int
        get() {
            return PreferencesManager.get<Int>(Keys.NUMBER_OF_LOCKERS) ?: 3
        }


    val rtspUrl = "rtsp://admin:Hikvision@192.168.1.70/Streaming/Channels/101"

    fun isJsonObject(message: String): Boolean {
        return message.trim().startsWith("{") && message.trim().endsWith("}")
    }
}