package com.example.util

import android.content.Context
import android.content.MutableContextWrapper
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPasswordOption
import androidx.credentials.PasswordCredential
import androidx.credentials.exceptions.CreateCredentialCancellationException
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException

sealed interface GooglePasswordFetchResult {
    data class Success(val studentId: String, val password: String) : GooglePasswordFetchResult
    data object NoCredentials : GooglePasswordFetchResult
    data object Cancelled : GooglePasswordFetchResult
    data class Error(val message: String) : GooglePasswordFetchResult
}

/**
 * Helper for invoking Google Password Manager via Jetpack Credential Manager
 * ONLY on explicit user interaction (button tap or post-login save prompt).
 */
object CredentialPasswordHelper {

    suspend fun getSavedPasswordFromGoogle(activityContext: Context): GooglePasswordFetchResult {
        return try {
            val safeContext = MutableContextWrapper(activityContext)
            val credentialManager = CredentialManager.create(safeContext)
            val request = GetCredentialRequest(
                credentialOptions = listOf(GetPasswordOption())
            )
            val response = credentialManager.getCredential(
                context = safeContext,
                request = request
            )
            val credential = response.credential
            if (credential is PasswordCredential) {
                GooglePasswordFetchResult.Success(
                    studentId = credential.id,
                    password = credential.password
                )
            } else {
                GooglePasswordFetchResult.Error("取得的憑證格式非學號密碼類型")
            }
        } catch (_: GetCredentialCancellationException) {
            GooglePasswordFetchResult.Cancelled
        } catch (_: NoCredentialException) {
            GooglePasswordFetchResult.NoCredentials
        } catch (e: GetCredentialException) {
            GooglePasswordFetchResult.Error(e.errorMessage?.toString() ?: e.localizedMessage ?: "無法讀取 Google 密碼庫")
        } catch (e: Exception) {
            GooglePasswordFetchResult.Error(e.localizedMessage ?: "讀取密碼庫發生異常")
        }
    }

    suspend fun savePasswordToGoogle(
        activityContext: Context,
        studentId: String,
        password: String
    ): Result<Unit> {
        if (studentId.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("帳號或密碼為空"))
        }
        return try {
            val safeContext = MutableContextWrapper(activityContext)
            val credentialManager = CredentialManager.create(safeContext)
            val createRequest = CreatePasswordRequest(
                id = studentId.trim(),
                password = password
            )
            credentialManager.createCredential(
                context = safeContext,
                request = createRequest
            )
            Result.success(Unit)
        } catch (e: CreateCredentialCancellationException) {
            Result.failure(e)
        } catch (e: CreateCredentialException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
