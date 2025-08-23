package com.dubdev.ahln.fragments

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.airbnb.lottie.LottieAnimationView
import com.dubdev.ahln.MainActivity
import com.dubdev.ahln.R
import com.dubdev.ahln.databinding.FragmentBoxContol2Binding
import com.dubdev.ahln.databinding.FragmentBoxControlBinding
import com.dubdev.ahln.models.DoorState
import com.dubdev.ahln.ndk.ComBean
import com.dubdev.ahln.ndk.DoorsViewModel
import com.dubdev.ahln.ndk.SerialHelper
import com.dubdev.ahln.service.MqttForegroundService
import com.dubdev.ahln.utils.GlobalManager
import com.dubdev.ahln.utils.Topics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject


class BoxControlFragment : Fragment() {

    val viewModel: DoorsViewModel by viewModels()
    val com: SerialControl by lazy {
        SerialControl().apply {
            setPort(GlobalManager.port)
            setBaudRate(GlobalManager.baudRate)
        }
    }
    val weightCom: SerialWeightControl by lazy {
        SerialWeightControl().apply {
            setPort(GlobalManager.weightPort ?: "")
            setBaudRate(GlobalManager.baudRateWeight)
        }
    }
    var door1Command = "fb01010032fefeffcdbf"
    var door2Command = "fb01020032fefdffcdbf"
    var door3Command = "fb01030032fefcffcdbf"

    var door1Parcel = GlobalManager.door1Parcel
    var door2Parcel = GlobalManager.door2Parcel
    var door3Parcel = GlobalManager.door3Parcel
    var openedFromPin = false
    val numberOfLockers = GlobalManager.numberOfLockers

    private val handler = Handler(Looper.getMainLooper())
    private val sendHexRunnable: Runnable = object : Runnable {
        override fun run() {
            com.sendHex("f200ff2f") // Send your hex command
            handler.postDelayed(this, 250) // Repeat every 250 milli
        }
    }
    private val sendHexWeightRunnable: Runnable = object : Runnable {
        override fun run() {
            weightCom.sendHex("ff") // Send your hex command
            handler.postDelayed(this, 1000) // Repeat every 250 milli
        }
    }
    val binding: FragmentBoxControlBinding by lazy {
        FragmentBoxControlBinding.inflate(layoutInflater)
    }
    val binding2Door: FragmentBoxContol2Binding by lazy {
        FragmentBoxContol2Binding.inflate(layoutInflater)
    }

    override fun onDestroy() {
        closeComPort(com)
        closeComPort(weightCom)
        handler.removeCallbacks(sendHexWeightRunnable)
        handler.removeCallbacks(sendHexRunnable)
        isRunning = false
        super.onDestroy()
    }


    private fun closeComPort(ComPort: SerialHelper?) {
        if (ComPort != null) {
            ComPort.close()
        }
    }


    override fun onResume() {
        isRunning = true
        (requireActivity() as MainActivity).isFaceDetectionEnable=false
        Log.d("TAG", "onResume: calling")
        (requireActivity() as MainActivity).inactivityHandler.stop()
        super.onResume()
    }

    override fun onPause() {
        isRunning = false
        (requireActivity() as MainActivity).isFaceDetectionEnable=true
        (requireActivity() as MainActivity).inactivityHandler.startTimer()
        Log.d("TAG", "onPause:calling ")
        super.onPause()
    }


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        // Inflate the layout for this fragment
        return when (numberOfLockers) {
//            1 -> binding2Door.root
            2 -> binding2Door.root
            3 -> binding.root
//            4 -> binding.root // egypt box
            else -> binding.root
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        openComPort(com)
        if (GlobalManager.weightPort!=null){
            openWeightPort(weightCom)
        }
        setupUI()
    }

    private fun openComPort(ComPort: SerialHelper) {
        lifecycleScope.launch {
            try {
                ComPort.open()
                Log.i("TAG", "Serial Port Opened: ")
                handler.postDelayed(sendHexRunnable, 500)
            } catch (e: Exception) {
                e.printStackTrace()
//                Toast.makeText(
//                    ,
//                    "Failed to open serial port: ${e.message}",
//                    Toast.LENGTH_SHORT
//                ).show()
            }
        }
    }

    private fun openWeightPort(comPort: SerialHelper) {
        lifecycleScope.launch {
            try {
                comPort.open()
                Log.i("TAG", "Weight Serial Port Opened: ")
                handler.postDelayed(sendHexWeightRunnable, 500)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun setupUI() {
        binding.btnDoor1.setOnClickListener {
            if (openedFromPin) {
                com.sendHex(door1Command)
                viewModel.unlockDoor1()
                val json = JSONObject().apply {
                    put("door", "door1")
                    put("hex", door1Command)
                    put("statu", "door1 is unlocked")
                }.toString()
                MqttForegroundService.instance?.publish(Topics.doorAction, json)
            }
        }
        binding2Door.btnDoor1.setOnClickListener {
            if (openedFromPin) {
                com.sendHex(door1Command)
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
                com.sendHex(door2Command)
                val json = JSONObject().apply {
                    put("door", "door2")
                    put("hex", door2Command)
                    put("statu", "door2 is unlocked")
                }.toString()
                MqttForegroundService.instance?.publish(Topics.doorAction, json)

            }
        }

        binding2Door.btnDoor3.setOnClickListener {
            if (openedFromPin) {
                viewModel.unlockDoor2()
                com.sendHex(door2Command)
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
                com.sendHex(door3Command)
                val json = JSONObject().apply {
                    put("door", "door3")
                    put("hex", door3Command)
                    put("statu", "door3 is unlocked")
                }.toString()
                MqttForegroundService.instance?.publish(Topics.doorAction, json)
            }
        }
        binding.ivBack.setOnClickListener {
            requireActivity().onBackPressed()
        }
        binding2Door.ivBack.setOnClickListener {
            requireActivity().onBackPressed()
        }
        val anyDoorUnlocked = combine(
            GlobalManager.door1State, GlobalManager.door2State, GlobalManager.door3State
        ) { state1, state2, state3 ->
            state1 == DoorState.Unlocked || state2 == DoorState.Unlocked || state3 == DoorState.Unlocked
                    || state1 == DoorState.Opened || state2 == DoorState.Opened || state3 == DoorState.Opened
        }.stateIn(
            scope = lifecycleScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )
        lifecycleScope.launch {
            anyDoorUnlocked.collect { isUnlocked ->
                binding.ivBack.isEnabled = !isUnlocked
                binding.ivBack.alpha = if (isUnlocked) 0.5f else 1.0f
                binding2Door.ivBack.isEnabled = !isUnlocked
                binding2Door.ivBack.alpha = if (isUnlocked) 0.5f else 1.0f
            }
        }
        lifecycleScope.launch {
            var lastDoor1State: DoorState = DoorState.Locked
            var lastDoor2State: DoorState = DoorState.Locked
            var lastDoor3State: DoorState = DoorState.Locked
            var lastAllDoorState: String = "FF"
            var lastAllDoorImageState: String = "0"
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Launch multiple coroutines inside repeatOnLifecycle
                launch {
                    viewModel.allDoorImageState.collect { img ->
                        if (lastAllDoorImageState != img) {
                            Log.d("BoxControlFragment", "changing the image Now to :$img ")
                            lastAllDoorImageState = img
                            withContext(Dispatchers.Main) {
                                val resId = requireContext().resources.getIdentifier(img, "drawable", requireContext().packageName)
                                binding.doorImage.setImageResource(resId)
                            }
                        }
                    }
                }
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
                            if (numberOfLockers == 2) {
                                when (state) {
                                    "FF" -> {//no door
                                        binding2Door.btnDoor1.setBackgroundResource(R.drawable.light_slice_1)
                                        binding2Door.btnDoor3.setBackgroundResource(R.drawable.light_slice_3)
                                    }

                                    "FE" -> {//door 1
                                        binding2Door.btnDoor1.setBackgroundResource(R.drawable.light_slice_1_open)
                                        binding2Door.btnDoor3.setBackgroundResource(R.drawable.light_slice_3)
                                    }

                                    "FB" -> {//door 2
                                        binding2Door.btnDoor1.setBackgroundResource(R.drawable.light_slice_1)
                                        binding2Door.btnDoor3.setBackgroundResource(R.drawable.light_slice_3_open)
                                    }

                                    "FA" -> {//Door 1 and 2 are opened
                                        binding2Door.btnDoor1.setBackgroundResource(R.drawable.light_slice_1_open)
                                        binding2Door.btnDoor3.setBackgroundResource(R.drawable.light_slice_3_open)
                                    }
                                }
                            }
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
                            var ltDoor = binding.ltDoor1
                            if (numberOfLockers == 2) {
                                ltDoor = binding2Door.ltDoor1
                            }
                            doorStateChanged(state, ltDoor)
//                            if (state == DoorState.Opened) {
//                                binding.btnDoor1.setImageResource(R.drawable.slice_open_1)
//                            } else if (state == DoorState.Locked) {
//                                binding.btnDoor1.setImageResource(R.drawable.slice_1)
//                            }
                        }
                    }
                }
                launch {
                    viewModel.door2State.collect { state ->
                        Log.d(
                            "TAG", "onCreate: door2State is: $state lastDoor2State:$lastDoor2State"
                        )
                        if (state != lastDoor2State) {
                            lastDoor2State = state

                            var ltDoor = binding.ltDoor2
                            if (numberOfLockers == 2) {
                                ltDoor = binding2Door.ltDoor2
                            }
                            doorStateChanged(state, ltDoor)
//                            if (state == DoorState.Opened) {
//                                binding.btnDoor2.setImageResource(R.drawable.slice_open_2)
//                            } else if (state == DoorState.Locked) {
//                                binding.btnDoor2.setImageResource(R.drawable.slice_2)
//                            }
                        }

                    }
                }
                launch {
                    viewModel.door3State.collect { state ->
                        if (state != lastDoor3State) {
                            lastDoor3State = state
                            Log.d("TAG", "onCreate: door3State is: $state")
                            doorStateChanged(state, binding.ltDoor3)
//                            if (state == DoorState.Opened) {
//                                binding.btnDoor3.setImageResource(R.drawable.slice_open_3)
//                            } else if (state == DoorState.Locked) {
//                                binding.btnDoor3.setImageResource(R.drawable.slice_3)
//                            }
                        }
                    }
                }
            }
        }
        lifecycleScope.launch {
            var isFirstEmission = true
            combine(
                GlobalManager.door1State, GlobalManager.door2State, GlobalManager.door3State
            ) { state1, state2, state3 ->
                state1 == DoorState.Locked && state2 == DoorState.Locked && state3 == DoorState.Locked
            }.distinctUntilChanged().collectLatest { allLocked ->
                if (allLocked) {
                    Log.d("TAG", "setupUI:allLocked ::1")
                    if (openedFromPin) {
                        delay(1 * 60000)// 1 minute
                    } else if (isFirstEmission) {
                        isFirstEmission = false
                        delay(1 * 60000)
                    } else {
                        delay(2000)
                    }
                    Log.d("TAG", "setupUI:allLocked ::2")
                    val stillLocked =
                        GlobalManager.door1State.value == DoorState.Locked && GlobalManager.door2State.value == DoorState.Locked && GlobalManager.door3State.value == DoorState.Locked
                    if (stillLocked) {
                        // Handle the case where all doors are still locked
                        Log.d("TAG", "setupUI:allLocked ::3")
                        requireActivity().onBackPressed()
                    }
                }
            }
        }
        val door = requireArguments().getString("door")
        val pin = requireArguments().getString("pin")
        if (pin != null) {
            binding.tvPinOtp.text = "OTP : $pin"
            binding2Door.tvPinOtp.text = "OTP : $pin"
        }
        if (door != null) {
            openedFromPin = false
            Log.d("TAG", "onCreate: OnActivityResult the door is: $door")
            when (door) {
                "door1" -> {
                    com.sendHex(door1Command)
                    viewModel.unlockDoor1()
                }

                "door2" -> {
                    com.sendHex(door2Command)
                    viewModel.unlockDoor2()
                }

                "door3" -> {
                    com.sendHex(door3Command)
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
                    com.sendHex(door1Command)
                    viewModel.unlockDoor1()
                }

                "door2" -> {
                    Log.d("DoorsActivity", "Received new door value: door2")
                    com.sendHex(door2Command)
                    viewModel.unlockDoor2()
                }

                "door3" -> {
                    Log.d("DoorsActivity", "Received new door value: door3")
                    com.sendHex(door3Command)
                    viewModel.unlockDoor3()
                }
            }

        }


    }

    private fun doorStateChanged(
        state: DoorState,
        ltDoor: LottieAnimationView,
    ) {
        Log.d("TAG", "doorStateChanged: is calling")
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


    inner class SerialControl : SerialHelper() {
        override fun onDataReceived(ComRecData: ComBean) {
            val statusByte = ComRecData.bRec?.get(1) ?: return
            val statusInt = statusByte.toInt() and 0xFF
//            Log.d("TAG", "onDataReceived:status $statusInt ")
            viewModel.updateDoorStateFromStatusByte(statusInt)
        }
    }

    inner class SerialWeightControl : SerialHelper() {
        override fun onDataReceived(comRecData: ComBean) {
            Log.d("TAG", "onWeightDataReceived: statusByte:::::${comRecData.sComPort}")
            val strings: List<String> = comRecData.sComPort.split(",")
            if (strings.size == 3) {
                door1Parcel.value = strings[0]
                door2Parcel.value = strings[1]
                door3Parcel.value = strings[2]
            }

        }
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