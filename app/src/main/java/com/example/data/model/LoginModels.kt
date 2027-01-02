package com.example.data.model

data class LoginPayload(
    val loginId: String,
    val password: String,
    val validateCode: String,
    val validateSrc: String = "",
    val schNo: String = "193302",
    val formToken: String = ""
)

sealed class LoginResult {
    data class Success(val sessionKey: String, val needResetPassword: Boolean = false) : LoginResult()
    data class Error(val message: String, val errorType: LoginErrorType = LoginErrorType.GENERAL) : LoginResult()
}

enum class LoginErrorType {
    WRONG_PASSWORD_OR_ACCOUNT,
    WRONG_VALIDATE_CODE,
    TOO_MANY_ATTEMPTS,
    REMOTE_SERVER_ERROR,
    NEED_RESET_PASSWORD,
    GENERAL
}

data class StudentInfo(
    val studentId: String = "",
    val childId: String = "",
    val name: String = "",
    val seatNumber: String = "",
    val classNumber: String = "",
    val schoolCode: String = "193302",
    val schoolName: String = "臺中一中"
)

enum class AppThemeMode(val title: String) {
    SYSTEM("跟隨系統"),
    LIGHT("淺色模式"),
    DARK("深色模式")
}

enum class AppUiTheme(val title: String, val shortTitle: String) {
    MIUIX_GLASS("Miuix 液體玻璃", "Miuix"),
    MATERIAL_3("Google Material 3", "Material 3")
}

data class ValidateCodeInfo(
    val pictureSrc: String,
    val rawBytes: ByteArray? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as ValidateCodeInfo
        return pictureSrc == other.pictureSrc
    }

    override fun hashCode(): Int {
        return pictureSrc.hashCode()
    }
}

data class NetworkDiagnosticResult(
    val targetUrl: String = "",
    val resolvedIp: String? = null,
    val publicIp: String? = null,
    val isOverseasOrCloud: Boolean = false,
    val tcpConnected: Boolean = false,
    val sslHandshakeOk: Boolean = false,
    val httpStatusCode: Int? = null,
    val message: String = ""
)
