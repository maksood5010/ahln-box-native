package com.dubdev.ahln.utils

import android.app.Activity
import androidx.core.content.res.ResourcesCompat
import com.dubdev.ahln.R
import www.sanju.motiontoast.MotionToast
import www.sanju.motiontoast.MotionToastStyle

class Toast {
    companion object {
        fun info(context: Activity, title: String?, text: String = "") {
            MotionToast.createColorToast(
                context,
                title,
                text,
                MotionToastStyle.INFO,
                MotionToast.GRAVITY_BOTTOM,
                MotionToast.LONG_DURATION,
                ResourcesCompat.getFont(context, R.font.helvetica_regular)
            )
        }


        fun success(context: Activity, title: String?, text: String = "") {
            MotionToast.createColorToast(
                context,
                title,
                text,
                MotionToastStyle.SUCCESS,
                MotionToast.GRAVITY_BOTTOM,
                MotionToast.LONG_DURATION,
                ResourcesCompat.getFont(context, R.font.helvetica_regular)
            )
        }

        fun error(context: Activity, title: String?, text: String = "") {
            MotionToast.createColorToast(
                context,
                title,
                text,
                MotionToastStyle.ERROR,
                MotionToast.GRAVITY_BOTTOM,
                MotionToast.LONG_DURATION,
                ResourcesCompat.getFont(context, R.font.helvetica_regular)
            )
        }


    }
}