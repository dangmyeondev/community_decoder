package com.example.base64decode

import android.annotation.SuppressLint
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

enum class HapticResponse {
    CONFIRM,
    REJECT,
    TOGGLE_ON,
    TOGGLE_OFF
}

/**
 * Uses semantic system haptics and therefore follows the device-level haptic setting.
 * TOGGLE_ON/OFF 상수(API 34)는 API 34+에서만 사용하고, 그 이하는 CLOCK_TICK/VIRTUAL_KEY로 대체
 * (미지원 기기에 미지원 상수를 넘기면 무음 노이즈가 된다).
 */
@SuppressLint("InlinedApi")
fun View.performHapticResponse(response: HapticResponse) {
    val feedback = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> when (response) {
            HapticResponse.CONFIRM -> HapticFeedbackConstants.CONFIRM
            HapticResponse.REJECT -> HapticFeedbackConstants.REJECT
            HapticResponse.TOGGLE_ON -> HapticFeedbackConstants.TOGGLE_ON
            HapticResponse.TOGGLE_OFF -> HapticFeedbackConstants.TOGGLE_OFF
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> when (response) {
            HapticResponse.CONFIRM -> HapticFeedbackConstants.CONFIRM
            HapticResponse.REJECT -> HapticFeedbackConstants.REJECT
            HapticResponse.TOGGLE_ON, HapticResponse.TOGGLE_OFF -> HapticFeedbackConstants.CLOCK_TICK
        }
        else -> when (response) {
            HapticResponse.CONFIRM, HapticResponse.TOGGLE_ON, HapticResponse.TOGGLE_OFF ->
                HapticFeedbackConstants.VIRTUAL_KEY
            HapticResponse.REJECT -> HapticFeedbackConstants.LONG_PRESS
        }
    }
    performHapticFeedback(feedback)
}
