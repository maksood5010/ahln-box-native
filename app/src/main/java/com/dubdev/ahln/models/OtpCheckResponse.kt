package com.dubdev.ahln.models

data class TrackingResponse(val box_locker_string: OtpCheck?)
data class OtpCheckResponse(val box_locker_string: OtpCheck,val otp : String)
data class OtpCheck(val door: String?, val hex: String?, val statu: String?)
