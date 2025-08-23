package com.dubdev.ahln.fragments

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.dubdev.ahln.BuildConfig
import com.dubdev.ahln.MainActivity
import com.dubdev.ahln.databinding.FragmentHomeBinding
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.PreferencesManager
import com.dubdev.ahln.viewmodels.MainViewModel


class HomeFragment : Fragment() {

    private val viewModel: MainViewModel by activityViewModels()
    val binding: FragmentHomeBinding by lazy {
        FragmentHomeBinding.inflate(layoutInflater)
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

        binding.tvVersion?.text = "version: ${BuildConfig.VERSION_NAME}"
        val textWelcome = PreferencesManager.get<String>(Keys.WELCOME_MSG)?:"Welcome to Ahln Box"
        binding.tvWelcome?.text = textWelcome
//        binding.llMain?.setOnTouchListener { v, event ->
//            Log.d("TAG", "onViewCreated: binding.llMain:setOnTouchListener")
//            false
//        }
        val mainActivity = requireActivity() as MainActivity

        viewModel.messageLiveData.observe(viewLifecycleOwner){
            Log.d("TAG", "onViewCreated:messageLiveData $it ")
            binding.tvWelcome?.text = it
        }
        viewModel.internetLiveData.observe(viewLifecycleOwner){
            Log.d("HomeFragment", "onViewCreated: internetLiveData $it")
            internetAvailable(it)
        }
        binding.btnTracking.setOnClickListener {
            if (mainActivity.isFaceDetected) {
                mainActivity.replaceFragment(TrackingNumberFragment(), true)
                viewModel.anyButtonClick(it)
            }else{
                Toast.makeText(requireContext(), "No Face Is detected", Toast.LENGTH_SHORT).show()
            }
        }
        binding.btnOtp.setOnClickListener {
            if (mainActivity.isFaceDetected) {
                mainActivity.replaceFragment(OtpFragment(), true)
                viewModel.anyButtonClick(it)
            }else{
                Toast.makeText(requireContext(), "No Face Is detected", Toast.LENGTH_SHORT).show()
            }

        }
        binding.btnPin.setOnClickListener {
            if (mainActivity.isFaceDetected) {
                mainActivity.replaceFragment(PinFragment(), true)
                viewModel.anyButtonClick(it)
            }else{
                Toast.makeText(requireContext(), "No Face Is detected", Toast.LENGTH_SHORT).show()
            }
        }
        binding.ivSettings?.setOnClickListener {
            mainActivity.replaceFragment(SettingsFragment(), true)
        }

        binding.ivLiveStream?.setOnClickListener {
            if (mainActivity.isFaceDetected) {
                mainActivity.handleButtonClick()
                playAnimation()
            }else{
                Toast.makeText(requireContext(), "No Face Is detected", Toast.LENGTH_SHORT).show()
            }
        }
        binding.ivWifiSettings?.setOnClickListener {
            requireActivity().startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
        }
        binding.btnTracking.requestFocus()
        Log.d("TAG", "Focus on id : ${requireActivity().currentFocus?.id} ")
    }
    fun internetAvailable(isConnected:Boolean){
        Log.d("internetAvailable", "internet : isConnected: $isConnected")
        if (isConnected){
            binding.ivWifiSettings?.visibility = View.GONE
        }else{
            binding.ivWifiSettings?.visibility = View.VISIBLE
        }
    }

    private fun playAnimation() {
        Log.d("TAG", "playAnimation: is called")
        if (binding.ivLiveStream?.isAnimating==false) {
            binding.ivLiveStream?.repeatCount = 3
            binding.ivLiveStream?.playAnimation()
        }
    }

    companion object {

    }
}