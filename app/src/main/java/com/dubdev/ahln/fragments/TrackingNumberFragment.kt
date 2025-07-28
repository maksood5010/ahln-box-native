package com.dubdev.ahln.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.dubdev.ahln.MainActivity
import com.dubdev.ahln.databinding.FragmentTrackingNumberBinding
import com.dubdev.ahln.models.TrackingNumberMessage
import com.dubdev.ahln.request.TrackingNumberRequest
import com.dubdev.ahln.service.MqttForegroundService
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.KioskUtil
import com.dubdev.ahln.utils.PreferencesManager
import com.dubdev.ahln.utils.Toast
import com.dubdev.ahln.utils.Topics
import com.dubdev.ahln.viewmodels.MainViewModel
import io.paperdb.Paper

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
                if (viewModel.internetLiveData.value != true) {
                    val list = Paper.book().read(Keys.TN_LIST, ArrayList())
                        ?: ArrayList<TrackingNumberMessage>()
                    val matchingModel = list.find { it.trackingNumber == number }
                    if (matchingModel != null) {
                        (requireActivity() as MainActivity).openBoxFragment(matchingModel.box_locker_string.door,matchingModel.otp)
                        list.remove(matchingModel)
                        Paper.book().write(Keys.TN_LIST, list)
                    }else{
                        (requireActivity() as MainActivity).showCustomSnackbar("Offline Tracking Number Is not valid",false)
                    }
                } else {
                    val boxID =
                        PreferencesManager.get<String>(Keys.BOX_ID) ?: return@setOnClickListener
                    viewModel.checkTrackingNumber(TrackingNumberRequest(number, boxID))
                }
                MqttForegroundService.instance?.createJobWithQueue(Topics.barcode,number)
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