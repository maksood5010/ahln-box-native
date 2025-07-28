package com.dubdev.ahln.request

data class TrackingNumberRequest(val trackingNumber: String, val boxId: String)
data class OtpCheckRequest(val otp: String, val boxId: String)
data class PinCheckRequest(val box_id: String, val passcode: String)
data class CreateOtpRequest(val box_id: String)
data class BoxImageRequest(val boxId: String,val image: String)
