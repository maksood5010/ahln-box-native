package com.dubdev.ahln.fragments

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.fragment.app.activityViewModels
import com.dubdev.ahln.R
import com.dubdev.ahln.databinding.FragmentTrackingNumberBinding
import com.dubdev.ahln.request.TrackingNumberRequest
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.KioskUtil
import com.dubdev.ahln.utils.PreferencesManager
import com.dubdev.ahln.utils.Toast
import com.dubdev.ahln.viewmodels.MainViewModel

class TrackingNumberFragment : Fragment() {

    private val viewModel: MainViewModel by activityViewModels()

    val binding : FragmentTrackingNumberBinding by lazy {
        FragmentTrackingNumberBinding.inflate(layoutInflater)
        }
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
        binding.btConfirm.setOnClickListener {
            val number= binding.etSL.text.toString()
            if(number.equals("set_owner")){
                KioskUtil.setDeviceOwner(requireActivity())
                return@setOnClickListener
            }else if(number.equals("remove_owner")){
                KioskUtil.removeDeviceOwner(requireActivity())
                return@setOnClickListener
            }
            if(number.isNotEmpty()) {
                val boxID = PreferencesManager.get<String>(Keys.BOX_ID) ?: return@setOnClickListener
                viewModel.checkTrackingNumber(TrackingNumberRequest(number,boxID))
                hideKeyboard()
            }else {
                Toast.error(requireActivity(), "Error", "Please enter tracking number")
            }
        }
    }
    private fun hideKeyboard() {
        val inputMethodManager = requireContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val view = requireActivity().currentFocus ?: View(requireContext())
        inputMethodManager.hideSoftInputFromWindow(view.windowToken, 0)
    }
}