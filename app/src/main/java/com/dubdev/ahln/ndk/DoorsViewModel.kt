package com.dubdev.ahln.ndk

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dubdev.ahln.R
import com.dubdev.ahln.models.DoorState
import com.dubdev.ahln.utils.GlobalManager
import com.dubdev.ahln.utils.GlobalManager.door1Job
import com.dubdev.ahln.utils.GlobalManager.door2Job
import com.dubdev.ahln.utils.GlobalManager.door3Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class DoorsViewModel:ViewModel() {

    val door1State = GlobalManager.door1State
    val door2State = GlobalManager.door2State
    val door3State = GlobalManager.door3State
    val allDoorState = GlobalManager.allDoorState

    val door1Parcel = GlobalManager.door1Parcel
    val door2Parcel = GlobalManager.door2Parcel
    val door3Parcel = GlobalManager.door3Parcel

    val allDoorImageState = GlobalManager.allDoorImageState

    fun unlockDoor1() {
        door1State.value =DoorState.Unlocked
        restartDoorTimer(1)
    }

    fun unlockDoor2() {
        door2State.value = DoorState.Unlocked
        restartDoorTimer(2)
    }

    fun unlockDoor3() {
        door3State.value = DoorState.Unlocked
        restartDoorTimer(3)
    }

    private fun restartDoorTimer(doorNumber: Int) {
        val job = CoroutineScope(Dispatchers.Default).launch {
            val d= 3 * 60 * 1000L
            delay(d) // 3 minutes
            when (doorNumber) {
                1 -> {
                    if (door1State.value == DoorState.Unlocked) {
                        door1State.value = DoorState.Locked
                        Log.d("DoorTimer", "Door1 auto-locked")
                    }
                }

                2 -> {
                    if (door2State.value == DoorState.Unlocked) {
                        door2State.value = DoorState.Locked
                        Log.d("DoorTimer", "Door2 auto-locked")
                    }
                }

                3 -> {
                    if (door3State.value == DoorState.Unlocked) {
                        door3State.value = DoorState.Locked
                        Log.d("DoorTimer", "Door3 auto-locked")
                    }
                }
            }
        }
        when (doorNumber) {
            1 -> {
                door1Job?.cancel()
                door1Job = job
            }

            2 -> {
                door2Job?.cancel()
                door2Job = job
            }

            3 -> {
                door3Job?.cancel()
                door3Job = job
            }
        }
    }
    private fun lockIfOpened(doorState: MutableStateFlow<DoorState>) {
        if (doorState.value == DoorState.Opened) {
            doorState.value = DoorState.Locked
        }
    }
    fun updateDoorStateFromStatusByte(statusInt: Int) {
        when (statusInt) {
            //FF
            0xFF -> {
                lockIfOpened(door1State)
                lockIfOpened(door2State)
                lockIfOpened(door3State)
                allDoorState.value = "FF"
            }
            0xFE -> { // Door 1 Opened
                Log.d("DoorStatus", "Only Door 1 is opened")
                door1Job?.cancel()
                door1State.value = DoorState.Opened
                lockIfOpened(door2State)
                lockIfOpened(door3State)
                allDoorState.value = "FE"
            }

            0xFB -> { // Door 2 Opened
                Log.d("DoorStatus", "Only Door 2 is opened")
                door2Job?.cancel()
                door2State.value = DoorState.Opened
                lockIfOpened(door1State)
                lockIfOpened(door3State)
                allDoorState.value = "FB"
            }

            0xEF -> { // Door 3 Opened
                Log.d("DoorStatus", "Only Door 3 is opened")
                door3Job?.cancel()
                door3State.value = DoorState.Opened
                lockIfOpened(door1State)
                lockIfOpened(door2State)
                allDoorState.value = "EF"
            }

            0xFA -> {
                Log.d("DoorStatus", "Only Door 1 and 2 are opened")
                door1Job?.cancel();
                door2Job?.cancel()
                door1State.value = DoorState.Opened
                door2State.value = DoorState.Opened
                lockIfOpened(door3State)
                allDoorState.value = "FA"
            }

            0xEE -> {
                Log.d("DoorStatus", "Only Door 1 and 3 are opened")
                door1Job?.cancel(); door3Job?.cancel()
                door1State.value = DoorState.Opened
                door3State.value = DoorState.Opened
                lockIfOpened(door2State)
                allDoorState.value = "EE"
            }

            0xEB -> {
                Log.d("DoorStatus", "Only Door 2 and 3 are opened")
                door2Job?.cancel(); door3Job?.cancel()
                door2State.value = DoorState.Opened
                door3State.value = DoorState.Opened
                lockIfOpened(door1State)
                allDoorState.value = "EB"
            }

            0xEA -> {
                Log.d("DoorStatus", "Only Door 1 and 2 and 3 are opened")
                door1Job?.cancel(); door2Job?.cancel(); door3Job?.cancel()
                door1State.value = DoorState.Opened
                door2State.value = DoorState.Opened
                door3State.value = DoorState.Opened
                allDoorState.value = "EA"
            }
        }

        val imgName = buildString {
            append(getDoorImageCode(door1State.value, door1Parcel.value))
            append("_")
            append(getDoorImageCode(door2State.value, door2Parcel.value))
            append("_")
            append(getDoorImageCode(door3State.value, door3Parcel.value))
        }
        allDoorImageState.value = imgName
    }
    private fun getDoorImageCode(state: DoorState, parcel: String): String {
        return when (state) {
            DoorState.Locked -> if (parcel != "0") "cp" else "c"
            DoorState.Opened -> if (parcel != "0") "op" else "o"
            DoorState.Unlocked -> if (parcel != "0") "cp" else "c"
        }
    }
}