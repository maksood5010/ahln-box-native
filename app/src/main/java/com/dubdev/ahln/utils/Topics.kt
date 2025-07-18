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
    fun getLiveStream(userId:String): String {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_${boxId}/${userId}/liveStream"
        }





}