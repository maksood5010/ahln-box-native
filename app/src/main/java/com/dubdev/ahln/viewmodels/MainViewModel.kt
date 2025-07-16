package com.dubdev.ahln.viewmodels

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dubdev.ahln.api.ApiService
import com.dubdev.ahln.api.SingleLiveEvent
import com.dubdev.ahln.models.OtpCheckResponse
import com.dubdev.ahln.models.OtpListResponse
import com.dubdev.ahln.models.SetTabletResponse
import com.dubdev.ahln.models.TrackingResponse
import com.dubdev.ahln.repo.MqttRepository
import com.dubdev.ahln.request.CreateOtpRequest
import com.dubdev.ahln.request.OtpCheckRequest
import com.dubdev.ahln.request.PinCheckRequest
import com.dubdev.ahln.request.TrackingNumberRequest
import com.dubdev.ahln.request.SetTabletRequest
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.PreferencesManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(private val apiService: ApiService) : ViewModel() {

    val TAG = this.javaClass.simpleName
    val mqttMessages: LiveData<Pair<String, String>> = MqttRepository.mqttMessageLiveData
    val tabletResponse = MutableLiveData<SetTabletResponse>()
    val checkTrackingNumResponse = SingleLiveEvent<TrackingResponse>()
    val checkOtpCodeResponse = SingleLiveEvent<OtpCheckResponse?>()
    val checkPinCodeResponse = SingleLiveEvent<String?>()
    val otpListResponse = SingleLiveEvent<OtpListResponse>()
    val onApiError = SingleLiveEvent<String?>()

    //apiService.setTablet(SetTabletRequest("",""))
    fun setTablet(request: SetTabletRequest) {
        viewModelScope.launch {
            try {
                val response = apiService.setTablet(request)
                if (response.isSuccessful) {
                    val body = response.body()
                    if (body?.success == true) {
                        tabletResponse.postValue(body.data)
                    }else if (body!=null){
                        onApiError.postValue(body.message)
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    val errorMessage = try {
                        val errorJson = JSONObject(errorBody ?: "")
                        errorJson.optString("message", "Unknown error")
                    } catch (e: Exception) {
                        "Unknown error"
                    }
                    onApiError.postValue(errorMessage)
                }
            } catch (e: Exception) {
                onApiError.postValue(e.message)
            }
        }
    }
    fun createOtp() {
        viewModelScope.launch {
            try {
                val boxID = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
                val response = apiService.createOTPs(CreateOtpRequest(boxID))
                if (response.isSuccessful) {
                    val body = response.body()
                    if (body?.success == true) {
                        otpListResponse.postValue(body.data)
                    }else if (body!=null){
                        onApiError.postValue(body.message)
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    val errorMessage = try {
                        val errorJson = JSONObject(errorBody ?: "")
                        errorJson.optString("message", "Unknown error")
                    } catch (e: Exception) {
                        "Unknown error"
                    }
                    onApiError.postValue(errorMessage)
                }
            } catch (e: Exception) {
                onApiError.postValue(e.message)
            }
        }
    }
    fun checkTrackingNumber(request: TrackingNumberRequest) {
        viewModelScope.launch {
            try {
                val response = apiService.checkTrackingNumber(request)

                if (response.isSuccessful) {
                    val body = response.body()
                    if (body?.success == true) {
                        checkTrackingNumResponse.postValue(body.data)
                    } else {
                        onApiError.postValue(body?.message ?: "Something went wrong")
                    }
                } else {
                    // Parse error body manually if needed
                    val errorBody = response.errorBody()?.string()
                    val errorMessage = try {
                        val errorJson = JSONObject(errorBody ?: "")
                        errorJson.optString("message", "Unknown error")
                    } catch (e: Exception) {
                        "Unknown error"
                    }
                    onApiError.postValue(errorMessage)
                }
            } catch (e: Exception) {
                Log.d(TAG, "checkTrackingNumber: caught exception: ${e.localizedMessage}")
                onApiError.postValue("Network error: ${e.localizedMessage}")
            }
        }
    }
    fun checkOTP(request: OtpCheckRequest) {
        viewModelScope.launch {
            try {
                val response = apiService.checkOtp(request)

                if (response.isSuccessful) {
                    val body = response.body()
                    if (body?.success == true) {
                        checkOtpCodeResponse.postValue(body.data)
                    } else {
                        onApiError.postValue(body?.message ?: "Something went wrong")
                        checkOtpCodeResponse.postValue(null)

                    }
                } else {
                    // Parse error body manually if needed
                    val errorBody = response.errorBody()?.string()
                    val errorMessage = try {
                        val errorJson = JSONObject(errorBody ?: "")
                        errorJson.optString("message", "Unknown error")
                    } catch (e: Exception) {
                        "Unknown error"
                    }
                    onApiError.postValue(errorMessage)
                    checkOtpCodeResponse.postValue(null)
                }
            } catch (e: Exception) {
                Log.d(TAG, "API Call: caught exception: ${e.localizedMessage}")
                onApiError.postValue("Network error: ${e.localizedMessage}")
                checkOtpCodeResponse.postValue(null)
            }
        }
    }
    fun checkPin(request: PinCheckRequest) {
        viewModelScope.launch {
            try {
                val response = apiService.checkPin(request)

                if (response.isSuccessful) {
                    val body = response.body()
                    if (body?.success == true) {
                        checkPinCodeResponse.postValue(body.data)
                    } else {
                        onApiError.postValue(body?.message ?: "Something went wrong")
                        checkPinCodeResponse.postValue(null)
                    }
                } else {
                    // Parse error body manually if needed
                    val errorBody = response.errorBody()?.string()
                    val errorMessage = try {
                        val errorJson = JSONObject(errorBody ?: "")
                        errorJson.optString("message", "Unknown error")
                    } catch (e: Exception) {
                        "Unknown error"
                    }
                    onApiError.postValue(errorMessage)
                    checkPinCodeResponse.postValue(null)
                }
            } catch (e: Exception) {
                Log.d(TAG, "API Call: caught exception: ${e.localizedMessage}")
                onApiError.postValue("Network error: ${e.localizedMessage}")
                checkPinCodeResponse.postValue(null)
            }
        }
    }


}