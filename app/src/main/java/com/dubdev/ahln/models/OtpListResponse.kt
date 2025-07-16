package com.dubdev.ahln.models

data class OtpListResponse(
    val id: Int,
    val createdat: String,
    val updatedat: String,
    val locker1_list: String,
    val locker2_list: String,
    val locker3_list: String,
    val box_id: String
)
