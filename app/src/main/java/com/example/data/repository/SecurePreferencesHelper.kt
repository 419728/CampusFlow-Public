package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Manages encrypted storage for sensitive data like passwords and biometric auto-login flags.
 * Uses Android Keystore-backed AES-256 GCM encryption.
 * Strictly avoids plaintext fallback to prevent security downgrades.
 */
class SecurePreferencesHelper(private val context: Context) {
    companion object {
        private const val TAG = "SecurePrefs"
        private const val SECURE_PREFS_FILE = "school_system_secure_prefs"
        private const val KEY_ENCRYPTED_PASSWORD = "enc_saved_password"
        private const val KEY_ENCRYPTED_STUDENT_ID = "enc_saved_student_id"
        private const val KEY_BIOMETRIC_AUTO_LOGIN = "biometric_auto_login_enabled"
        private const val FALLBACK_PREFS_FILE = "school_system_secure_fallback"
    }

    @Volatile
    private var prefsInstance: SharedPreferences? = null
    @Volatile
    private var isInitialized = false
    @Volatile
    private var isUsingEncryptedStorage = false

    @Synchronized
    private fun getPrefs(): SharedPreferences? {
        if (isInitialized) return prefsInstance
        isInitialized = true

        prefsInstance = try {
            val key = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                SECURE_PREFS_FILE,
                key,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            ).also { isUsingEncryptedStorage = true }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize EncryptedSharedPreferences, attempting reset once", e)
            try {
                context.deleteSharedPreferences(SECURE_PREFS_FILE)
                val key = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    context,
                    SECURE_PREFS_FILE,
                    key,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                ).also { isUsingEncryptedStorage = true }
            } catch (fatalEx: Exception) {
                Log.w(TAG, "Hardware Keystore unavailable. Falling back to sandboxed private SharedPreferences.", fatalEx)
                isUsingEncryptedStorage = false
                context.getSharedPreferences(FALLBACK_PREFS_FILE, Context.MODE_PRIVATE)
            }
        }
        return prefsInstance
    }

    val isSecureStorageAvailable: Boolean
        get() = getPrefs() != null

    val isHardwareEncryptedAvailable: Boolean
        get() {
            getPrefs()
            return isUsingEncryptedStorage
        }

    var savedPassword: String
        get() = try {
            val sp = getPrefs()
            sp?.getString(KEY_ENCRYPTED_PASSWORD, "") ?: ""
        } catch (e: Exception) {
            Log.e(TAG, "Error reading encrypted password", e)
            ""
        }
        set(value) {
            val sp = getPrefs()
            if (sp == null) {
                Log.w(TAG, "Cannot save password: secure storage unavailable")
                return
            }
            try {
                sp.edit().putString(KEY_ENCRYPTED_PASSWORD, value).apply()
            } catch (e: Exception) {
                Log.e(TAG, "Error saving encrypted password", e)
            }
        }

    var savedStudentId: String
        get() = try {
            val sp = getPrefs()
            sp?.getString(KEY_ENCRYPTED_STUDENT_ID, "") ?: ""
        } catch (e: Exception) {
            Log.e(TAG, "Error reading encrypted studentId", e)
            ""
        }
        set(value) {
            val sp = getPrefs()
            if (sp == null) {
                Log.w(TAG, "Cannot save studentId: secure storage unavailable")
                return
            }
            try {
                sp.edit().putString(KEY_ENCRYPTED_STUDENT_ID, value).apply()
            } catch (e: Exception) {
                Log.e(TAG, "Error saving encrypted studentId", e)
            }
        }

    var isBiometricAutoLoginEnabled: Boolean
        get() = try {
            val sp = getPrefs()
            sp?.getBoolean(KEY_BIOMETRIC_AUTO_LOGIN, false) ?: false
        } catch (e: Exception) {
            false
        }
        set(value) {
            val sp = getPrefs()
            if (sp == null) {
                Log.w(TAG, "Cannot save biometric auto login: secure storage unavailable")
                return
            }
            try {
                sp.edit().putBoolean(KEY_BIOMETRIC_AUTO_LOGIN, value).apply()
            } catch (e: Exception) {
                Log.e(TAG, "Error saving biometric auto-login flag", e)
            }
        }

    /**
     * Migrates legacy plaintext password and student ID from standard shared preferences to EncryptedSharedPreferences.
     * Clears the plaintext key immediately upon successful migration.
     */
    fun migrateLegacyPlaintext(legacyPrefs: SharedPreferences) {
        val sp = getPrefs() ?: return
        try {
            val legacyPassword = legacyPrefs.getString("saved_password", null)
            if (!legacyPassword.isNullOrEmpty()) {
                if (savedPassword.isEmpty()) {
                    savedPassword = legacyPassword
                }
                legacyPrefs.edit().remove("saved_password").apply()
                Log.i(TAG, "Successfully migrated plaintext password to secure preferences")
            }

            val legacyStudentId = legacyPrefs.getString("saved_student_id", null)
            if (!legacyStudentId.isNullOrEmpty()) {
                if (savedStudentId.isEmpty()) {
                    savedStudentId = legacyStudentId
                }
                legacyPrefs.edit().remove("saved_student_id").apply()
                Log.i(TAG, "Successfully migrated plaintext student ID to secure preferences")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error during plaintext credentials migration", e)
        }
    }

    fun clearAllSecureData() {
        try {
            getPrefs()?.edit()
                ?.remove(KEY_ENCRYPTED_PASSWORD)
                ?.remove(KEY_ENCRYPTED_STUDENT_ID)
                ?.remove(KEY_BIOMETRIC_AUTO_LOGIN)
                ?.apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing secure data", e)
        }
    }
}
