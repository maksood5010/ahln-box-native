package com.dubdev.ahln.ndk

import android.app.Activity
import android.content.res.Resources
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.airbnb.lottie.LottieAnimationView
import com.dubdev.ahln.R
import com.dubdev.ahln.databinding.ActivityDoorsManagerBinding
import com.dubdev.ahln.models.DoorState
import com.dubdev.ahln.service.MqttForegroundService
import com.dubdev.ahln.utils.GlobalManager
import com.dubdev.ahln.utils.Topics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject


class DoorsManagerActivity : AppCompatActivity() {

    val viewModel: DoorsViewModel by viewModels()
    var com: SerialControl? = null
    val binding: ActivityDoorsManagerBinding by lazy {
        ActivityDoorsManagerBinding.inflate(layoutInflater)
    }
    var door1Command = "fb01010032fefeffcdbf"
    var door2Command = "fb01020032fefdffcdbf"
    var door3Command = "fb01030032fefcffcdbf"
    var openedFromPin = false
    private val handler = Handler(Looper.getMainLooper())
    private val sendHexRunnable: Runnable = object : Runnable {
        override fun run() {
            com!!.sendHex("f200ff2f") // Send your hex command
            handler.postDelayed(this, 500) // Repeat every 1 second
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)


        com = SerialControl().apply {
            setPort("/dev/ttyS3")
            setBaudRate("115200")
        }
        openComPort(com!!)

        val displayMetrics = Resources.getSystem().displayMetrics
        val screenWidth = displayMetrics.widthPixels / displayMetrics.density
        val screenHeight = displayMetrics.heightPixels / displayMetrics.density

        Log.d("ScreenWidth", "Screen width in dp: $screenWidth")
        Log.d("ScreenHeight", "Screen height in dp: $screenHeight")

        binding.btnDoor1.setOnClickListener {
            if (openedFromPin) {
                com?.sendHex(door1Command)
                viewModel.unlockDoor1()
                val json = JSONObject().apply {
                    put("door", "door1")
                    put("hex", door1Command)
                    put("statu", "door1 is unlocked")
                }.toString()
                MqttForegroundService.instance?.publish(Topics.doorAction, json)
            }
        }

        binding.btnDoor2.setOnClickListener {
            if (openedFromPin) {
                viewModel.unlockDoor2()
                com?.sendHex(door2Command)
                val json = JSONObject().apply {
                    put("door", "door2")
                    put("hex", door2Command)
                    put("statu", "door2 is unlocked")
                }.toString()
                MqttForegroundService.instance?.publish(Topics.doorAction, json)

            }
        }

        binding.btnDoor3.setOnClickListener {
            if (openedFromPin) {
                viewModel.unlockDoor3()
                com?.sendHex(door3Command)
                val json = JSONObject().apply {
                    put("door", "door3")
                    put("hex", door3Command)
                    put("statu", "door3 is unlocked")
                }.toString()
                MqttForegroundService.instance?.publish(Topics.doorAction, json)
            }
        }

        binding.ivBack.setOnClickListener {
            setResult(Activity.RESULT_OK)
            finish()
        }
        val anyDoorUnlocked = combine(
            GlobalManager.door1State, GlobalManager.door2State, GlobalManager.door3State
        ) { state1, state2, state3 ->
            state1 == DoorState.Unlocked || state2 == DoorState.Unlocked || state3 == DoorState.Unlocked
        }.stateIn(
            scope = lifecycleScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

        lifecycleScope.launch {
            anyDoorUnlocked.collect { isUnlocked ->
                binding.ivBack.isEnabled = !isUnlocked
                binding.ivBack.alpha = if (isUnlocked) 0.5f else 1.0f
            }
        }

        lifecycleScope.launch {
            var lastDoor1State: DoorState = DoorState.Locked
            var lastDoor2State: DoorState = DoorState.Locked
            var lastDoor3State: DoorState = DoorState.Locked
            var lastAllDoorState: String = "FF"
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Launch multiple coroutines inside repeatOnLifecycle
                launch {
                    viewModel.allDoorState.collect { state ->
                        if (lastAllDoorState != state) {
                            Log.d(
                                "TAG",
                                "onCreate: allDoorState is: $state lastAllDoorState:$lastAllDoorState"
                            )
                            lastAllDoorState = state
                            MqttForegroundService.instance?.publish(Topics.doorAction, state)
                            MqttForegroundService.instance?.publish(Topics.doorLocaked, state)
                        }
                    }
                }
                launch {
                    viewModel.door1State.collect { state ->
                        Log.d(
                            "TAG", "onCreate: door1State is: $state lastDoor1State:$lastDoor1State"
                        )
                        if (state != lastDoor1State) {
                            lastDoor1State = state
                            doorStateChanged(state, binding.ltDoor1, binding.btnDoor1)
                            if (state == DoorState.Opened) {
                                binding.btnDoor1.setImageResource(R.drawable.slice_open_1)
                            } else if (state == DoorState.Locked) {
                                binding.btnDoor1.setImageResource(R.drawable.slice_1)
                            }
                        }
                    }
                }
                launch {
                    viewModel.door2State.collect { state ->
                        Log.d(
                            "TAG",
                            "onCreate: door2State is: $state lastDoor2State:$lastDoor2State"
                        )
                        if (state != lastDoor2State) {
                            lastDoor2State = state
                            doorStateChanged(state, binding.ltDoor2, binding.btnDoor2)
                            if (state == DoorState.Opened) {
                                binding.btnDoor2.setImageResource(R.drawable.slice_open_2)
                            } else if (state == DoorState.Locked) {
                                binding.btnDoor2.setImageResource(R.drawable.slice_2)
                            }
                        }

                    }
                }
                launch {
                    viewModel.door3State.collect { state ->
                        if (state != lastDoor3State) {
                            lastDoor3State = state
                            Log.d("TAG", "onCreate: door3State is: $state")
                            doorStateChanged(state, binding.ltDoor3, binding.btnDoor3)
                            if (state == DoorState.Opened) {
                                binding.btnDoor3.setImageResource(R.drawable.slice_open_3)
                            } else if (state == DoorState.Locked) {
                                binding.btnDoor3.setImageResource(R.drawable.slice_3)
                            }
                        }
                    }
                }
            }
        }
        lifecycleScope.launch {
            combine(
                GlobalManager.door1State, GlobalManager.door2State, GlobalManager.door3State
            ) { state1, state2, state3 ->
                state1 == DoorState.Locked && state2 == DoorState.Locked && state3 == DoorState.Locked
            }.distinctUntilChanged().collectLatest { allLocked ->
                if (allLocked) {
                    delay(1 * 60000) // 1 minute
                    val stillLocked =
                        GlobalManager.door1State.value == DoorState.Locked && GlobalManager.door2State.value == DoorState.Locked && GlobalManager.door3State.value == DoorState.Locked
                    if (stillLocked) {
                        setResult(Activity.RESULT_OK)
                        finish() // close activity
                    }
                }
            }
        }
        val door = intent.getStringExtra("door")
        if (door != null) {
            openedFromPin = false
            Log.d("TAG", "onCreate: OnActivityResult the door is: $door")
            when (door) {
                "door1" -> {
                    com?.sendHex(door1Command)
                    viewModel.unlockDoor1()
                }

                "door2" -> {
                    com?.sendHex(door2Command)
                    viewModel.unlockDoor2()
                }

                "door3" -> {
                    com?.sendHex(door3Command)
                    viewModel.unlockDoor3()
                }
            }
        } else {
            openedFromPin = true
        }
        onDoorUpdate = { it ->
            openedFromPin = false
            // Handle the updated door value
            Log.d("DoorsActivity", "Received new door value: $it")
            when (it) {
                "door1" -> {
                    Log.d("DoorsActivity", "Received new door value: door1")
                    com?.sendHex(door1Command)
                    viewModel.unlockDoor1()
                }

                "door2" -> {
                    Log.d("DoorsActivity", "Received new door value: door2")
                    com?.sendHex(door2Command)
                    viewModel.unlockDoor2()
                }

                "door3" -> {
                    Log.d("DoorsActivity", "Received new door value: door3")
                    com?.sendHex(door3Command)
                    viewModel.unlockDoor3()
                }
            }

        }
    }

    private fun doorStateChanged(
        state: DoorState,
        ltDoor: LottieAnimationView,
        btnDoor: ImageView,
    ) {
        when (state) {
            DoorState.Locked -> {
                ltDoor.playAnimations(DoorState.Locked)
            }

            DoorState.Unlocked -> {
                ltDoor.playAnimations(DoorState.Unlocked)
            }

            DoorState.Opened -> {
                ltDoor.playAnimations(DoorState.Opened)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        closeComPort(com)
        handler.removeCallbacks(sendHexRunnable)
    }

    private fun ShowMessage(sMsg: String) {
        Toast.makeText(this, sMsg, Toast.LENGTH_SHORT).show()
    }

    inner class SerialControl : SerialHelper() {
        var tempListener: ((ComBean) -> Unit)? = null
        override fun onDataReceived(ComRecData: ComBean) {
            tempListener?.invoke(ComRecData)
            val statusByte = ComRecData.bRec?.get(1) ?: return
            val statusInt = statusByte.toInt() and 0xFF
            viewModel.updateDoorStateFromStatusByte(statusInt)
        }
    }

    private fun closeComPort(ComPort: SerialHelper?) {
        if (ComPort != null) {
            ComPort.close()
        }
    }

    private fun openComPort(ComPort: SerialHelper) {
        lifecycleScope.launch {
            try {
                ComPort.open()
                Log.i("TAG", "Serial Port Opened: ")
                handler.postDelayed(sendHexRunnable, 500)
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(
                    this@DoorsManagerActivity,
                    "Failed to open serial port: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun LottieAnimationView.playAnimations(state: DoorState) {
        when (state) {
            DoorState.Locked -> {
                speed = -1f
                visibility = View.VISIBLE
                playAnimation()
            }

            DoorState.Opened -> {
//                if (!isEnd) {
//                    playAnimation()
//                }
                visibility = View.GONE
            }

            else -> {
                speed = 3f
                visibility = View.VISIBLE
                playAnimation()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        isRunning = true
    }

    override fun onStop() {
        super.onStop()
        isRunning = false
    }

    companion object {
        var isRunning = false
        var onDoorUpdate: ((String) -> Unit)? = null

        fun updateDoor(door: String?) {
            Log.d("DoorsManagerActivity", "updateDoor: activity already running the door is $door")
            door?.let { onDoorUpdate?.invoke(it) }
        }
    }

}
