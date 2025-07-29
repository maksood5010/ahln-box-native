package com.dubdev.ahln.viewmodels

import android.util.Log
import android.view.View
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dubdev.ahln.api.ApiJobQueue
import com.dubdev.ahln.api.ApiService
import com.dubdev.ahln.api.SingleLiveEvent
import com.dubdev.ahln.models.OtpCheckResponse
import com.dubdev.ahln.models.OtpListResponse
import com.dubdev.ahln.models.OtpMessageModel
import com.dubdev.ahln.models.SetTabletResponse
import com.dubdev.ahln.models.TrackingResponse
import com.dubdev.ahln.repo.MqttRepository
import com.dubdev.ahln.request.BoxImageRequest
import com.dubdev.ahln.request.CreateOtpRequest
import com.dubdev.ahln.request.OtpCheckRequest
import com.dubdev.ahln.request.PinCheckRequest
import com.dubdev.ahln.request.SetTabletRequest
import com.dubdev.ahln.request.TrackingNumberRequest
import com.dubdev.ahln.utils.GlobalManager
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.PreferencesManager
import com.dubdev.ahln.utils.Utils
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paperdb.Paper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(private val apiService: ApiService) : ViewModel() {

    val TAG = this.javaClass.simpleName
    val mqttMessages: LiveData<Pair<String, String>> = MqttRepository.mqttMessageLiveData
    val internetLiveData: LiveData<Boolean> = MqttRepository.internetLiveData
    val messageLiveData: LiveData<String> = MqttRepository.messageLiveData
    val tabletResponse = MutableLiveData<SetTabletResponse>()
    val checkTrackingNumResponse = SingleLiveEvent<TrackingResponse>()
    val checkOtpCodeResponse = SingleLiveEvent<OtpCheckResponse?>()
    val checkPinCodeResponse = SingleLiveEvent<String?>()
    val sentImageResponse = SingleLiveEvent<Boolean?>()
    val sentImageClick = SingleLiveEvent<View?>()
    val otpListResponse = SingleLiveEvent<OtpListResponse>()
    val onApiError = SingleLiveEvent<String?>()
    val downloadFinishedLiveData = SingleLiveEvent<File?>()



    //apiService.setTablet(SetTabletRequest("",""))
    fun setTablet(request: SetTabletRequest) {
        viewModelScope.launch {
            try {
                val response = apiService.setTablet(request)
                if (response.isSuccessful) {
                    val body = response.body()
                    if (body?.success == true) {
                        tabletResponse.postValue(body.data)
                    } else if (body != null) {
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
                    } else if (body != null) {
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
    fun getBoxType() {
        viewModelScope.launch {
            try {
                val boxID = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
                val response = apiService.getBoxType(boxID)
                if (response.isSuccessful) {
                    response.body()?.string()?.let { jsonString ->
                        val jsonObject = JSONObject(jsonString)
                        val messageObj = jsonObject.getJSONObject("message")
                        val numberOfLockers = messageObj.getInt("number_of_lockers")
                        println("Lockers: $numberOfLockers")
                        PreferencesManager.put(numberOfLockers, Keys.NUMBER_OF_LOCKERS)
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
        if (internetLiveData.value != true){
            onApiError.postValue("Internet is Not available")
            return
        }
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
        if (internetLiveData.value != true){
            onApiError.postValue("Internet is Not available")
            return
        }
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
        if (internetLiveData.value != true){
            onApiError.postValue("Internet is Not available")
            return
        }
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

    fun sendThumbnail(image: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val boxID = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
                val response = withTimeoutOrNull(60000) {
                    apiService.boxImage(BoxImageRequest(boxID, image))
                }
                Log.d(TAG, "sendThumbnail: response $response")
            } catch (e: Exception) {
                Log.d(TAG, "API Call: caught exception: ${e.localizedMessage}")
            }

        }
    }

    fun anyButtonClick(view: View) {
        sentImageClick.postValue(view)
    }


    fun downloadApk(fileUrl: String, destinationFile: File) {
        if (internetLiveData.value != true){
            onApiError.postValue("Internet is Not available")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val response = apiService.downloadApk(fileUrl)

                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    val totalBytes = body.contentLength()
                    Log.d(TAG, "downloadApk: totalBytes:: $totalBytes")

                    val buffer = ByteArray(8 * 1024)
                    var read: Int

                    body.byteStream().use { input ->
                        destinationFile.outputStream().use { output ->
                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                    Log.d(TAG, "downloadApk: finished")
                    downloadFinishedLiveData.postValue(destinationFile)
                } else {
                    downloadFinishedLiveData.postValue(null)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                downloadFinishedLiveData.postValue(null)
            }
        }
    }

    inline fun <reified T> getList(key: String): ArrayList<T> {
        return Paper.book().read(key, ArrayList<T>()) ?: ArrayList()
    }

    fun <T> putList(key: String, list: ArrayList<T>) {
        viewModelScope.launch(Dispatchers.IO) {
            Paper.book().write(key, list)
        }
    }
}