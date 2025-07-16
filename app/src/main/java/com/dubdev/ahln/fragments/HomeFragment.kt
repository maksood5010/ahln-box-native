package com.dubdev.ahln.fragments

import android.animation.Animator
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.vectordrawable.graphics.drawable.Animatable2Compat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.gif.GifDrawable
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.dubdev.ahln.BuildConfig
import com.dubdev.ahln.MainActivity
import com.dubdev.ahln.R
import com.dubdev.ahln.databinding.FragmentHomeBinding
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
// Launch the camera
        binding.btnTracking.setOnClickListener {
            (requireActivity() as MainActivity).replaceFragment(TrackingNumberFragment(), true)
        }
        binding.btnOtp.setOnClickListener {
            (requireActivity() as MainActivity).replaceFragment(OtpFragment(), true)

        }
        binding.btnPin.setOnClickListener {
            (requireActivity() as MainActivity).replaceFragment(PinFragment(), true)

        }
        binding.ivSettings?.setOnClickListener {
            (requireActivity() as MainActivity).replaceFragment(SettingsFragment(), true)
        }

        binding.ivLiveStream?.setOnClickListener {
            (requireActivity() as MainActivity).handleButtonClick()
            playAnimation()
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