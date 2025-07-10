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
    val mainTopic: String
        get() {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanOwner/$boxId"
        }

    fun getLiveStream(userId:String): String {
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            return "ahlanBox/ahlanBox_${boxId}/${userId}/liveStream"
        }





}