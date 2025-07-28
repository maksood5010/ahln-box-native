package com.dubdev.ahln.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.dubdev.ahln.MainActivity
import com.dubdev.ahln.databinding.FragmentPinBinding
import com.dubdev.ahln.request.PinCheckRequest
import com.dubdev.ahln.service.MqttForegroundService
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.PreferencesManager
import com.dubdev.ahln.utils.Topics
import com.dubdev.ahln.viewmodels.MainViewModel

class PinFragment : Fragment() {
    private val viewModel: MainViewModel by activityViewModels()

    val binding: FragmentPinBinding by lazy {
        FragmentPinBinding.inflate(layoutInflater)
    }
    private val pinLength = 4
    private var currentPin = StringBuilder()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        // Inflate the layout for this fragment
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.ivBack.setOnClickListener {
            requireActivity().onBackPressed()
        }
        val digitButtons = listOf(
            binding.btn0,
            binding.btn1,
            binding.btn2,
            binding.btn3,
            binding.btn4,
            binding.btn5,
            binding.btn6,
            binding.btn7,
            binding.btn8,
            binding.btn9
        )
        digitButtons.forEach { button ->
            button.setOnClickListener {
                if (currentPin.length < pinLength) {
                    currentPin.append(button.text)
                    updatePinDisplay()
                    if (currentPin.length == pinLength) {
                        val boxID =
                            PreferencesManager.get<String>(Keys.BOX_ID) ?: return@setOnClickListener
                        viewModel.checkPin(PinCheckRequest(boxID,currentPin.toString()))
                        MqttForegroundService.instance?.createJobWithQueue(Topics.pinCode,currentPin.toString())
                    }
                }
            }
        }
        // Backspace button
        binding.btnBackspace.setOnClickListener {
            if (currentPin.isNotEmpty()) {
                currentPin.deleteCharAt(currentPin.length - 1)
                updatePinDisplay()
            }
        }

        viewModel.checkPinCodeResponse.observe(viewLifecycleOwner) {
            if (it!=null){
                //open DoorsManagerActivity
                val pinBoxes = listOf(
                    binding.pinBox1, binding.pinBox2, binding.pinBox3, binding.pinBox4
                )
                pinBoxes.forEach { box ->
                    box.text = ""
                }
                currentPin.clear()

                (requireActivity() as MainActivity).openBoxFragment(null)
            }else{
                currentPin.clear()
                updatePinDisplay()
            }
        }



    }

    private fun updatePinDisplay() {
        val pinBoxes = listOf(
            binding.pinBox1, binding.pinBox2, binding.pinBox3, binding.pinBox4
        )

        for (i in 0 until pinLength) {
            if (i < currentPin.length) {
                pinBoxes[i].text = currentPin[i].toString()
            } else {
                pinBoxes[i].text = ""
            }
        }
    }

}