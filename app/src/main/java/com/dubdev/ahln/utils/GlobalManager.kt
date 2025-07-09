package com.dubdev.ahln.utils

import com.dubdev.ahln.models.DoorState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow

object GlobalManager {
    val enableRelaunch: Boolean = true
    var mqttClient: MQTTClient? = null

    val door1State = MutableStateFlow(DoorState.Locked)
    val door2State = MutableStateFlow(DoorState.Locked)
    val door3State = MutableStateFlow(DoorState.Locked)
    val allDoorState = MutableStateFlow("FF")


    var door1Job: Job? = null
    var door2Job: Job? = null
    var door3Job: Job? = null
}