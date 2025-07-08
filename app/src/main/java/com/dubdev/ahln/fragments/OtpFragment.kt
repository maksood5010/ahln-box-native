package com.dubdev.ahln.fragments

import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import com.dubdev.ahln.MainActivity
import com.dubdev.ahln.databinding.FragmentOtpBinding
import com.dubdev.ahln.ndk.DoorsManagerActivity
import com.dubdev.ahln.request.OtpCheckRequest
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.PreferencesManager
import com.dubdev.ahln.utils.Toast
import com.dubdev.ahln.viewmodels.MainViewModel

class OtpFragment : Fragment() {

    private val viewModel: MainViewModel by activityViewModels()
    val binding: FragmentOtpBinding by lazy {
        FragmentOtpBinding.inflate(layoutInflater)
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
        viewModel.checkOtpCodeResponse.observe(viewLifecycleOwner) {
            Toast.success(requireActivity(), "Success", "OTP Verified")
            (requireActivity() as MainActivity).openDoorsActivity(it.box_locker_string.door)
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
                        submitOtp(currentPin.toString())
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

    private fun submitOtp(otp: String) {
        val boxID = PreferencesManager.get<String>(Keys.BOX_ID) ?: return
        viewModel.checkOTP(OtpCheckRequest(otp, boxID))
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