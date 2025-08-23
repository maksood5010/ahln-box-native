package com.dubdev.ahln.fragments

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.dubdev.ahln.MainActivity
import com.dubdev.ahln.databinding.FragmentAdminBinding
import com.dubdev.ahln.service.MqttForegroundService
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.KioskUtil
import com.dubdev.ahln.utils.PreferencesManager

class AdminFragment : Fragment() {
    val binding : FragmentAdminBinding by lazy {
        FragmentAdminBinding.inflate(layoutInflater)
    }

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
        binding.btnWifi.setOnClickListener {
            requireActivity().startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
        }
        binding.btnSettings.setOnClickListener {
            requireActivity().startActivity(Intent(Settings.ACTION_SETTINGS))
        }
        binding.btnUnpin.setOnClickListener {
            KioskUtil.stopKioskMode(requireActivity())
        }
        binding.btnUnpin.setOnLongClickListener {
            (requireActivity() as MainActivity).stopMyForegroundService()
            Toast.makeText(requireActivity(), "Background Services Stopped", Toast.LENGTH_SHORT).show()
            true
        }
        binding.btnRestart.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Confirm Reboot")
                .setMessage("Are you sure you want to reboot the tablet?")
                .setPositiveButton("Reboot") { _, _ ->
                    KioskUtil.adbCommand("reboot")
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

}