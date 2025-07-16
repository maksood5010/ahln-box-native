package com.dubdev.ahln.fragments

import android.os.Bundle
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import com.dubdev.ahln.MainActivity
import com.dubdev.ahln.databinding.FragmentOtpBinding
import com.dubdev.ahln.models.OtpListResponse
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

    val offlineOtp: OtpListResponse? by lazy {
        PreferencesManager.get<OtpListResponse>(Keys.OFFLINE_OTP)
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
        if (offlineOtp?.locker1_list?.isEmpty() == true
            || offlineOtp?.locker2_list?.isEmpty() == true
            || offlineOtp?.locker3_list?.isEmpty() == true
        ) {
            viewModel.createOtp()
        }else{
            Log.d("TAG", "onViewCreated: offlineOtp?.locker1_list is Not Empty")
        }
        viewModel.checkOtpCodeResponse.observe(viewLifecycleOwner) {
            if (it!=null){
                Toast.success(requireActivity(), "Success", "OTP Verified")
                (requireActivity() as MainActivity).openBoxFragment(it.box_locker_string.door)
            }else {
                Log.d("TAG", "onViewCreated:currentPin.clear ")
                currentPin.clear()
                updatePinDisplay()
            }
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
        val otpModel: OtpListResponse? =
            PreferencesManager.get<OtpListResponse>(Keys.OFFLINE_OTP)?.copy()
        Log.d("TAG", "submitOtp: otpModel::$otpModel")
        otpModel?.let {
            val list1 = it.locker1_list.split(",").toMutableList()
            val list2 = it.locker2_list.split(",").toMutableList()
            val list3 = it.locker3_list.split(",").toMutableList()

            when (otp) {
                in list1 -> {
                    list1.remove(otp)
                    updateOtpInPreferences(it, list1, list2, list3)
                    (requireActivity() as MainActivity).openBoxFragment("door1")
                }

                in list2 -> {
                    list2.remove(otp)
                    updateOtpInPreferences(it, list1, list2, list3)
                    (requireActivity() as MainActivity).openBoxFragment("door2")
                }

                in list3 -> {
                    list3.remove(otp)
                    updateOtpInPreferences(it, list1, list2, list3)
                    (requireActivity() as MainActivity).openBoxFragment("door3")
                }

                else -> {
                    viewModel.checkOTP(OtpCheckRequest(otp, boxID))
                }
            }
        } ?: run {
            Log.d("TAG", "submitOtp: offline otp is null ")
        }
    }

    private fun updateOtpInPreferences(
        otpModel: OtpListResponse, list1: List<String>, list2: List<String>, list3: List<String>
    ) {
        val updatedModel = otpModel.copy(
            locker1_list = list1.joinToString(","),
            locker2_list = list2.joinToString(","),
            locker3_list = list3.joinToString(",")
        )
        PreferencesManager.put(updatedModel, Keys.OFFLINE_OTP)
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