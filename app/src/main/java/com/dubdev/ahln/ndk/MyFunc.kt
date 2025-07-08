package com.dubdev.ahln.ndk

import java.util.Locale

/**
 * @author Maksood
 */
object MyFunc {
    fun isOdd(num: Int): Int {
        return num and 0x1
    }

    //-------------------------------------------------------
    fun HexToInt(inHex: String): Int {
        return inHex.toInt(16)
    }

    //-------------------------------------------------------
    fun HexToByte(inHex: String): Byte {
        return inHex.toInt(16).toByte()
    }

    //-------------------------------------------------------
    fun Byte2Hex(inByte: Byte): String {
        return String.format("%02x", inByte).uppercase(Locale.getDefault())
    }

    //-------------------------------------------------------
    fun ByteArrToHex(inBytArr: ByteArray): String {
        val strBuilder = StringBuilder()
        val j = inBytArr.size
        for (i in 0..<j) {
            strBuilder.append(Byte2Hex(inBytArr[i]))
            strBuilder.append(" ")
        }
        return strBuilder.toString()
    }

    //-------------------------------------------------------
    fun ByteArrToHex(inBytArr: ByteArray, offset: Int, byteCount: Int): String {
        val strBuilder = StringBuilder()
        val j = byteCount
        for (i in offset..<j) {
            strBuilder.append(Byte2Hex(inBytArr[i]))
        }
        return strBuilder.toString()
    }

    //-------------------------------------------------------
    fun HexToByteArr(inHex: String): ByteArray {
        var inHex = inHex
        var hexlen = inHex.length
        val result: ByteArray
        if (isOdd(hexlen) == 1) {
            hexlen++
            result = ByteArray((hexlen / 2))
            inHex = "0$inHex"
        } else {
            result = ByteArray((hexlen / 2))
        }
        var j = 0
        var i = 0
        while (i < hexlen) {
            result[j] = HexToByte(inHex.substring(i, i + 2))
            j++
            i += 2
        }
        return result
    }
}