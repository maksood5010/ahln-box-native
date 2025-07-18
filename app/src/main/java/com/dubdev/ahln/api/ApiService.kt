package com.dubdev.ahln.api

import com.dubdev.ahln.models.ApiResponse
import com.dubdev.ahln.models.OtpCheckResponse
import com.dubdev.ahln.models.OtpListResponse
import com.dubdev.ahln.models.SetTabletResponse
import com.dubdev.ahln.models.TrackingResponse
import com.dubdev.ahln.request.CreateOtpRequest
import com.dubdev.ahln.request.OtpCheckRequest
import com.dubdev.ahln.request.PinCheckRequest
import com.dubdev.ahln.request.TrackingNumberRequest
import com.dubdev.ahln.request.SetTabletRequest
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Streaming
import retrofit2.http.Url

interface ApiService {
    @POST("box/set-tablet-id")
    suspend fun setTablet(@Body request: SetTabletRequest):Response<ApiResponse<SetTabletResponse>>
    @POST("otp/check-tracking-number")
    suspend fun checkTrackingNumber(@Body request: TrackingNumberRequest): Response<ApiResponse<TrackingResponse>>
    @POST("otp/check-otp")
    suspend fun checkOtp(@Body request: OtpCheckRequest): Response<ApiResponse<OtpCheckResponse>>
    @POST("pin/check-pin")
    suspend fun checkPin(@Body request: PinCheckRequest): Response<ApiResponse<String?>>
    @POST("offline-otps/create")
    suspend fun createOTPs(@Body request: CreateOtpRequest): Response<ApiResponse<OtpListResponse>>


    @GET
    @Streaming
    suspend fun downloadApk(@Url fileUrl: String): Response<ResponseBody>
}