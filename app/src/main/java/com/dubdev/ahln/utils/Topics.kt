package com.dubdev.ahln.utils

object Topics {
    val doorAction: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_${boxId}/doorAction"
        }
    val doorLocaked: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_${boxId}/doorLocaked"
        }
    val boxStatu: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_${boxId}/boxStatu"
        }

    val ownerBoxStatus: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanOwner/${boxId}/boxStatus"
        }
    val ownerDoorAction: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanOwner/${boxId}/doorAction"
        }
    val ownerDoorStat: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanOwner/${boxId}/doorStat"
        }
    val offlineOtp: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanOwner/$boxId/offlineOtp"
        }
    val offlineOtpBox: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_$boxId/offlineOtp"
        }
    val OTPCode: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_$boxId/OTPCode"
        }
    val pinCode: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_$boxId/pinCode"
        }

    val barcode: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_$boxId/barcode"
        }

    val mainTopic: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanOwner/$boxId"
        }

    val deliveryStream: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_${boxId}/deliveryStream"
        }
    val boxControl: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanOwner/${boxId}/box_control_command"
        }
    val updateSubscriber: String
        get() {
            return "ahlanBox/update/#"
        }
    val updateAll: String
        get() {
            return "ahlanBox/update"
        }
    val updateStatus: String
        get() {
            return "ahlanBox/update/status"
        }
    val boxInfo: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_${boxId}/boxInfo"
        }
    val updateSingle: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/update/${boxId}"
        }
    val updateSuccess: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/${boxId}/otaStatus"
        }

    val getAdminPassword: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanOwner/${boxId}/AdminPassword"
        }

    val createOTP: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanOwner/${boxId}/createOTP"
        }
    val createTN: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanOwner/${boxId}/createTN"
        }
    val updateWelcomeMessage: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanOwner/${boxId}/updateWelcomeMessage"
        }
    val getMSG: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanOwner/${boxId}/getMSG"
        }
    val sendMSG: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_${boxId}/getMSG"
        }
    val ahlanDeviceHello: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanDevice/${boxId}/Hello"
        }
    val deviceReset_INFO: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanDevice/${boxId}/deviceReset_INFO"
        }

    /**
     * ahlanBox/ahlanBox_${boxId}/OTPCode
     * ahlanBox/ahlanBox_${boxId}/pinCode
     * ahlanBox/ahlanBox_${boxId}/barcode
     * */



    fun getLiveStream(userId:String): String {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_${boxId}/${userId}/liveStream"
        }
    fun getLiveStreamImage(userId:String): String {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_${boxId}/${userId}/liveStreamImage"
        }





}