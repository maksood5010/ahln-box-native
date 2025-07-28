package com.dubdev.ahln.fragments

import android.os.Bundle
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.dubdev.ahln.MainActivity
import com.dubdev.ahln.R
import com.dubdev.ahln.databinding.FragmentSettingsBinding
import com.dubdev.ahln.models.OtpListResponse
import com.dubdev.ahln.request.PinCheckRequest
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.PreferencesManager

class SettingsFragment : Fragment() {
   val binding: FragmentSettingsBinding by lazy {
       FragmentSettingsBinding.inflate(layoutInflater)
   }
    private val pinLength = 4
    private var currentPin = StringBuilder()


    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.ivBack.setOnClickListener {
            requireActivity().onBackPressed()
        }
        val otpModel: OtpListResponse? = PreferencesManager.get<OtpListResponse>(Keys.OFFLINE_OTP)?.copy()
        Log.d("TAG", "onViewCreated: otpModel $otpModel")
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
                        submitPin(currentPin.toString())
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
    }

    private fun submitPin(pin: String) {
        val adminPass = PreferencesManager.get<String>(Keys.ADMIN_PASS) ?: "4321"
        currentPin.clear()
        updatePinDisplay()
        if (pin==adminPass){
            (requireActivity() as MainActivity).replaceFragment(AdminFragment(),true)
        }else{
            (requireActivity() as MainActivity).showCustomSnackbar("Incorrect Admin Password", false)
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