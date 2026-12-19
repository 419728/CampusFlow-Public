package com.example.util

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Utility for handling hardware-backed biometric (fingerprint/face) authentication
 * and device credential fallback (PIN/pattern/password).
 */
object BiometricAuthManager {

    private const val AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun isBiometricOrDeviceCredentialAvailable(context: Context): Boolean {
        val biometricManager = BiometricManager.from(context)
        return biometricManager.canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun isBiometricHardwareAvailable(context: Context): Boolean {
        val biometricManager = BiometricManager.from(context)
        val bioOnly = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        return biometricManager.canAuthenticate(bioOnly) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun getBiometricStatusMessage(context: Context): String {
        val biometricManager = BiometricManager.from(context)
        return when (biometricManager.canAuthenticate(AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> "裝置已就緒支援指紋或鎖定憑證登入"
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "尚未在 Android 系統中設定指紋或螢幕鎖"
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "此裝置無生物辨識感應器"
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "生物辨識感應器目前不可用"
            else -> "生物辨識驗證暫時不可用"
        }
    }

    /**
     * Authenticates using BiometricPrompt. Supports Device Credential fallback (PIN/pattern).
     * Note: When DEVICE_CREDENTIAL is set, negativeButtonText must NOT be configured.
     */
    fun authenticate(
        activity: FragmentActivity,
        title: String = "高中校務系統身分驗證",
        subtitle: String = "請感應指紋或輸入螢幕密碼以解鎖",
        onSuccess: () -> Unit,
        onError: (errorCode: Int, errString: CharSequence) -> Unit = { _, _ -> },
        onFailed: () -> Unit = {}
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                onError(errorCode, errString)
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onFailed()
            }
        }

        // When DEVICE_CREDENTIAL is used, setAllowedAuthenticators handles cancellation/PIN fallback
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()

        val biometricPrompt = BiometricPrompt(activity, executor, callback)
        biometricPrompt.authenticate(promptInfo)
    }
}
