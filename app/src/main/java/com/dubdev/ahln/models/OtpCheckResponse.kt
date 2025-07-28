package com.dubdev.ahln.models

data class TrackingResponse(val box_locker_string: OtpCheck?,val pin:String?)
data class OtpCheckResponse(val box_locker_string: OtpCheck,val otp : String)
data class OtpMessageModel(
    val OTP: String,
    val doorNum: String,
    val used: Boolean= false,
    val box_locker_string: OtpCheck
)
data class TrackingNumberMessage(
    val id: String,
    val TN: String?,
    val doorNum: String,
    val trackingNumber: String,
    val box_locker_string: OtpCheck,
    val otp: String?
)
data class OtpCheck(val door: String?, val hex: String?, val statu: String?)
