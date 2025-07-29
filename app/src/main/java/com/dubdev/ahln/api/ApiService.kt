package com.dubdev.ahln.api

import com.dubdev.ahln.models.ApiResponse
import com.dubdev.ahln.models.OtpCheckResponse
import com.dubdev.ahln.models.OtpListResponse
import com.dubdev.ahln.models.SetTabletResponse
import com.dubdev.ahln.models.TrackingResponse
import com.dubdev.ahln.request.BoxImageRequest
import com.dubdev.ahln.request.CreateOtpRequest
import com.dubdev.ahln.request.OtpCheckRequest
import com.dubdev.ahln.request.PinCheckRequest
import com.dubdev.ahln.request.TrackingNumberRequest
import com.dubdev.ahln.request.SetTabletRequest
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Streaming
import retrofit2.http.Url

interface ApiService {
    @GET("server-status")
    suspend fun serverStatus(): Response<ApiResponse<Any>>

    @GET("box/get-box-type/{boxId}")
    suspend fun getBoxType(@Path("boxId") boxId: String): Response<ResponseBody>

    @POST("box/set-tablet-id")
    suspend fun setTablet(@Body request: SetTabletRequest): Response<ApiResponse<SetTabletResponse>>

    @POST("otp/check-tracking-number")
    suspend fun checkTrackingNumber(@Body request: TrackingNumberRequest): Response<ApiResponse<TrackingResponse>>

    @POST("otp/check-otp")
    suspend fun checkOtp(@Body request: OtpCheckRequest): Response<ApiResponse<OtpCheckResponse>>

    @POST("pin/check-pin")
    suspend fun checkPin(@Body request: PinCheckRequest): Response<ApiResponse<String?>>

    @POST("offline-otps/create")
    suspend fun createOTPs(@Body request: CreateOtpRequest): Response<ApiResponse<OtpListResponse>>

    @POST("box-image/new")
    suspend fun boxImage(@Body request: BoxImageRequest): Response<ApiResponse<Any?>>


    @GET
    @Streaming
    suspend fun downloadApk(@Url fileUrl: String): Response<ResponseBody>
}