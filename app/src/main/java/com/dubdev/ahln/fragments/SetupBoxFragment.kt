package com.dubdev.ahln.fragments

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.dubdev.ahln.databinding.FragmentSetupBoxBinding
import com.dubdev.ahln.request.SetTabletRequest
import com.dubdev.ahln.utils.Utils
import com.dubdev.ahln.viewmodels.MainViewModel

class SetupBoxFragment : Fragment() {

    private val viewModel: MainViewModel by activityViewModels()
    private val binding: FragmentSetupBoxBinding by lazy {
        FragmentSetupBoxBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        val androidId = Utils.getAndroidID(requireContext().contentResolver)
        Log.d("TAG", "onCreate:androidId: $androidId ")



        binding.btConfirm.setOnClickListener {
            if (binding.etSL.text.toString().isNotEmpty()) {
                viewModel.setTablet(SetTabletRequest(androidId, binding.etSL.text.toString()))
            }
        }

    }

    companion object {
        @JvmStatic
        fun newInstance(param1: String, param2: String) = SetupBoxFragment().apply {

        }
    }
}