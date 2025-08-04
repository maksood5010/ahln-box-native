package com.dubdev.ahln.fragments

import android.app.Dialog
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import androidx.core.graphics.drawable.toDrawable
import androidx.fragment.app.DialogFragment
import com.dubdev.ahln.MainActivity


class DimDialogFragment(private val onInteraction: () -> Unit) : DialogFragment() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = object : Dialog(requireContext(), android.R.style.Theme_Black_NoTitleBar_Fullscreen) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                return (requireActivity() as MainActivity).dispatchKeyEvent(event)
            }
        }
        dialog.setCancelable(true)
        dialog.window?.apply {
            setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            setDimAmount(0.7f)
            decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN
        }

        dialog.setContentView(FrameLayout(requireContext()).apply {
            setBackgroundColor(Color.BLACK)
            alpha = 0.7f
            setOnClickListener {
                dismiss()
                onInteraction()
            }
        })
        return dialog
    }
}