/*
 * CampusFlow-Public
 * Copyright (C) 2026 419728
 * SPDX-License-Identifier: GPL-2.0-only
 *
 * Portions of the school information system endpoint structures and response
 * parsing conventions in this file (login endpoint, captcha JSON `src` field,
 * and index page `userInfo` extraction) are adapted from:
 *   TNFSH-Scoreboard (https://github.com/tobiichi3227/TNFSH-Scoreboard)
 *   Licensed under the GNU General Public License v2.0 (GPL-2.0).
 */
package com.example.data.remote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import org.json.JSONObject
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class JuYaoApiService(
    var baseUrl: String = "https://tchs.mlife.org.tw",
    var schoolCode: String = "193302"
) {
    // In-memory cookie jar to maintain session cookies across requests
    private val cookieStore = HashMap<String, MutableList<Cookie>>()

    var lastFoundCaptchaUrl: String? = null

    private val client: OkHttpClient = createClient()

    private fun createClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(com.example.util.NetworkTrafficGuard.createInterceptor())
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .cookieJar(object : CookieJar {
                override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                    synchronized(cookieStore) {
                        val list = cookieStore.getOrPut(url.host) { mutableListOf() }
                        for (cookie in cookies) {
                            list.removeAll { it.name == cookie.name }
                            list.add(cookie)
                        }
                    }
                }

                override fun loadForRequest(url: HttpUrl): List<Cookie> {
                    synchronized(cookieStore) {
                        val result = mutableListOf<Cookie>()
                        for ((storedHost, list) in cookieStore) {
                            if (url.host == storedHost || url.host.endsWith(".$storedHost") || storedHost.endsWith(".${url.host}")) {
                                for (c in list) {
                                    if (c.matches(url)) {
                                        result.add(c)
                                    }
                                }
                            }
                        }
                        return result
                    }
                }
            })
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val userAgent = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

    fun normalizeUrl(path: String): String {
        var cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.equals("https://mlife.org.tw", ignoreCase = true) ||
            cleanBase.equals("http://mlife.org.tw", ignoreCase = true) ||
            cleanBase.equals("mlife.org.tw", ignoreCase = true)
        ) {
            cleanBase = "https://tchs.mlife.org.tw"
        }
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        return "$cleanBase$cleanPath"
    }

    fun clearCookies() {
        synchronized(cookieStore) {
            cookieStore.clear()
        }
    }

    /**
     * Run diagnostics on network connection, DNS, and school firewall status
     */
    suspend fun runDiagnostics(): NetworkDiagnosticResult = withContext(Dispatchers.IO) {
        val target = normalizeUrl("")
        val host = try {
            java.net.URI(target).host ?: "tchs.mlife.org.tw"
        } catch (_: Exception) {
            "tchs.mlife.org.tw"
        }

        var resolvedIp: String? = null
        var publicIp: String? = null
        var tcpConnected = false
        var isOverseas = false
        var message = ""

        // 1. Check Public IP of this device/emulator
        try {
            val ipReq = Request.Builder().url("https://api.ipify.org?format=json").get().build()
            client.newCall(ipReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    publicIp = json.optString("ip", "")
                }
            }
        } catch (_: Exception) {}

        if (publicIp != null) {
            // Google Cloud ranges often start with 34., 35., 104., etc.
            if (publicIp!!.startsWith("34.") || publicIp!!.startsWith("35.") || publicIp!!.startsWith("104.")) {
                isOverseas = true
            }
        }

        // 2. DNS Resolution
        try {
            val inet = InetAddress.getByName(host)
            resolvedIp = inet.hostAddress
        } catch (e: Exception) {
            return@withContext NetworkDiagnosticResult(
                targetUrl = target,
                resolvedIp = null,
                publicIp = publicIp,
                isOverseasOrCloud = isOverseas,
                tcpConnected = false,
                message = "主機名解析失敗 (DNS 無法找到 ${host})。請確認網址是否包含子網域 (如 https://tchs.mlife.org.tw)。"
            )
        }

        // 3. TCP Connect to port 443
        try {
            Socket().use { sock ->
                sock.connect(InetSocketAddress(resolvedIp, 443), 6000)
                tcpConnected = true
            }
        } catch (e: Exception) {
            val errStr = e.message.orEmpty()
            message = if (errStr.contains("reset") || errStr.contains("refused") || isOverseas) {
                "TCP 連線被校方伺服器阻擋或重置 (Connection reset by peer)。\n\n原因分析：高中校務系統明文限制「數位校園 (境外無法連線)」。目前 App 執行於雲端模擬器 (IP: ${publicIp ?: "海外機房"})，故被校方 HiNet 防火牆拒絕連線。\n\n建議：\n1. 請將專案匯出為 APK 安裝至手機（連接台灣本地網路）即可連線！\n2. 在瀏覽器預覽中，請直接點選「一鍵進入體驗模式」瀏覽完整功能。"
            } else {
                "無法連線至 ${resolvedIp}:443 (${e.localizedMessage})"
            }
            return@withContext NetworkDiagnosticResult(
                targetUrl = target,
                resolvedIp = resolvedIp,
                publicIp = publicIp,
                isOverseasOrCloud = isOverseas,
                tcpConnected = false,
                message = message
            )
        }

        // 4. HTTP / SSL Probe
        var statusCode: Int? = null
        try {
            val req = Request.Builder().url(normalizeUrl("/Login.action")).header("User-Agent", userAgent).get().build()
            client.newCall(req).execute().use { resp ->
                statusCode = resp.code
                message = "連線成功！伺服器回應狀態碼: ${resp.code}"
            }
        } catch (e: Exception) {
            message = "TCP 成功但 HTTP 握手異常：${e.localizedMessage}"
        }

        NetworkDiagnosticResult(
            targetUrl = target,
            resolvedIp = resolvedIp,
            publicIp = publicIp,
            isOverseasOrCloud = isOverseas,
            tcpConnected = tcpConnected,
            sslHandshakeOk = statusCode != null,
            httpStatusCode = statusCode,
            message = message
        )
    }

    suspend fun getFormToken(): String = withContext(Dispatchers.IO) {
        // From TNFSH const.py: LOGIN_URL = f'{MAIN_URL}/Login.action?schNo={config.SCHNO}'
        val paths = listOf(
            "/Login.action?schNo=$schoolCode",
            "/Login.action",
            "/login.action?schNo=$schoolCode",
            "/login.action"
        )
        for (path in paths) {
            try {
                val request = Request.Builder()
                    .url(normalizeUrl(path))
                    .header("User-Agent", userAgent)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val html = response.body?.string().orEmpty()
                        
                        // Check if the login page embeds or references a captcha image
                        val imgMatcher = Pattern.compile("<img[^>]+(?:id|name)=[\"'](?:validateCodeImg|validatePic|imgValidate|validateCode)[\"'][^>]+src=[\"'](.*?)[\"']", Pattern.CASE_INSENSITIVE).matcher(html)
                        if (imgMatcher.find()) {
                            lastFoundCaptchaUrl = imgMatcher.group(1)
                        } else {
                            val srcMatcher = Pattern.compile("<img[^>]+src=[\"']([^\"']*(?:[Vv]alidate|[Vv]erify)[^\"']*)[\"']", Pattern.CASE_INSENSITIVE).matcher(html)
                            if (srcMatcher.find()) {
                                lastFoundCaptchaUrl = srcMatcher.group(1)
                            }
                        }

                        val matcher = Pattern.compile("name=[\"']formToken[\"']\\s+value=[\"'](.*?)[\"']", Pattern.CASE_INSENSITIVE).matcher(html)
                        if (matcher.find()) {
                            return@withContext matcher.group(1) ?: ""
                        }
                        val i = html.indexOf("name=\"formToken\" value=")
                        if (i != -1) {
                            val start = i + 24
                            val end = html.indexOf("\"", start)
                            if (end != -1) {
                                return@withContext html.substring(start, end)
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }
        return@withContext ""
    }

    suspend fun getValidatePic(): Pair<ValidateCodeInfo, Bitmap> = withContext(Dispatchers.IO) {
        data class CaptchaCandidate(val path: String, val isPost: Boolean)

        val candidates = mutableListOf<CaptchaCandidate>()
        lastFoundCaptchaUrl?.let {
            candidates.add(CaptchaCandidate(it, false))
        }
        // Standards from TNFSH const.py and JuYao Struts2 system
        candidates.add(CaptchaCandidate("/Validate.action", false))
        candidates.add(CaptchaCandidate("/Validate.action", true))
        candidates.add(CaptchaCandidate("/Validate.action?schNo=$schoolCode", false))
        candidates.add(CaptchaCandidate("/Validate.action?schNo=$schoolCode", true))
        candidates.add(CaptchaCandidate("/validateCode.action", false))
        candidates.add(CaptchaCandidate("/validateCode.action", true))

        var lastErrorMsg = "校務伺服器無回應"
        var lastException: Exception? = null

        val refererUrl = normalizeUrl("/Login.action?schNo=$schoolCode")

        for (cand in candidates) {
            try {
                val fullUrl = normalizeUrl(cand.path)
                val reqBuilder = Request.Builder()
                    .url(fullUrl)
                    .header("User-Agent", userAgent)
                    .header("Referer", refererUrl)
                    .header("Accept", "image/avif,image/webp,image/apng,image/svg+xml,image/*,application/json,*/*;q=0.8")

                if (cand.isPost) {
                    reqBuilder.header("X-Requested-With", "XMLHttpRequest")
                    reqBuilder.post(FormBody.Builder().build())
                } else {
                    reqBuilder.get()
                }

                client.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        lastErrorMsg = "HTTP ${response.code} (${response.message}) at ${cand.path}"
                        return@use
                    }

                    val bytes = response.body?.bytes()
                    if (bytes != null && bytes.isNotEmpty()) {
                        // 1. Direct image binary decode
                        val directBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (directBitmap != null) {
                            return@withContext Pair(ValidateCodeInfo(pictureSrc = cand.path, rawBytes = bytes), directBitmap)
                        }

                        // 2. JSON with "src" field (as in TNFSH const.py: res["src"])
                        val responseString = String(bytes, Charsets.UTF_8).trim()
                        if (responseString.startsWith("{")) {
                            try {
                                val json = JSONObject(responseString)
                                val src = json.optString("src", "")
                                if (src.isNotBlank()) {
                                    var bitmap: Bitmap? = null
                                    var rawBytes: ByteArray? = null
                                    if (src.startsWith("data:image")) {
                                        val base64Index = src.indexOf("base64,")
                                        val cleanBase64 = if (base64Index != -1) src.substring(base64Index + 7).trim() else src.trim()
                                        rawBytes = Base64.decode(cleanBase64, Base64.DEFAULT)
                                        bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                                    } else if (!src.contains("http") && !src.contains("/")) {
                                        try {
                                            val b = Base64.decode(src.trim(), Base64.DEFAULT)
                                            bitmap = BitmapFactory.decodeByteArray(b, 0, b.size)
                                            rawBytes = b
                                        } catch (_: Exception) {}
                                    } else {
                                        // Fetch image from URL in src
                                        val imgRequest = Request.Builder()
                                            .url(normalizeUrl(src))
                                            .header("User-Agent", userAgent)
                                            .header("Referer", refererUrl)
                                            .get()
                                            .build()
                                        client.newCall(imgRequest).execute().use { imgResp ->
                                            if (imgResp.isSuccessful) {
                                                val b = imgResp.body?.bytes()
                                                if (b != null) {
                                                    rawBytes = b
                                                    bitmap = BitmapFactory.decodeByteArray(b, 0, b.size)
                                                }
                                            }
                                        }
                                    }

                                    if (bitmap != null) {
                                        return@withContext Pair(ValidateCodeInfo(pictureSrc = src, rawBytes = rawBytes), bitmap!!)
                                    }
                                }
                            } catch (jsonEx: Exception) {
                                lastErrorMsg = "解析驗證碼 JSON 失敗: ${jsonEx.message}"
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                lastException = e
                lastErrorMsg = e.localizedMessage ?: e.message ?: "連線異常"
            }
        }

        if (lastException != null) {
            throw IOException("載入校務系統驗證碼失敗：$lastErrorMsg", lastException)
        } else {
            throw IOException("無法載入驗證碼：$lastErrorMsg")
        }
    }

    internal fun parseLoginErrorFromHtml(html: String): LoginResult.Error {
        val candidates = mutableListOf<String>()

        // 1. <span id="toast">...</span> inside #toastmsg
        val toastMatcher = Pattern.compile(
            "<span[^>]+id=['\"]toast['\"][^>]*>(.*?)</span>",
            Pattern.CASE_INSENSITIVE or Pattern.DOTALL
        ).matcher(html)
        if (toastMatcher.find()) {
            val text = toastMatcher.group(1)?.replace(Regex("<[^>]*>"), "")?.trim().orEmpty()
            if (text.isNotBlank() && text != "null") candidates.add(text)
        }

        // 2. JavaScript var message = '...'; (JuYao Login.action error variable)
        val jsMsgMatcher = Pattern.compile(
            "var\\s+message\\s*=\\s*['\"]([^'\"]+)['\"]",
            Pattern.CASE_INSENSITIVE
        ).matcher(html)
        if (jsMsgMatcher.find()) {
            val text = jsMsgMatcher.group(1)?.replace("\\n", " ")?.trim().orEmpty()
            if (text.isNotBlank() && text != "null") candidates.add(text)
        }

        // 3. JavaScript alert('...') dialogs
        val alertMatcher = Pattern.compile("alert\\(['\"](.*?)['\"]\\)", Pattern.CASE_INSENSITIVE).matcher(html)
        if (alertMatcher.find()) {
            val text = alertMatcher.group(1)?.replace("\\n", " ")?.trim().orEmpty()
            if (text.isNotBlank() && text != "null") candidates.add(text)
        }

        // 4. Direct .toastdig modal body fallback
        val toastDigMatcher = Pattern.compile(
            "class=['\"][^'\"]*toastdig[^'\"]*['\"][^>]*>(.*?)</",
            Pattern.CASE_INSENSITIVE or Pattern.DOTALL
        ).matcher(html)
        if (toastDigMatcher.find()) {
            val text = toastDigMatcher.group(1)?.replace(Regex("<[^>]*>"), "")?.trim().orEmpty()
            if (text.isNotBlank() && text != "null") candidates.add(text)
        }

        val extracted = candidates.firstOrNull { it.isNotBlank() }
        if (extracted != null) {
            val errType = when {
                extracted.contains("鎖定") || extracted.contains("次數") -> LoginErrorType.TOO_MANY_ATTEMPTS
                extracted.contains("密碼") || extracted.contains("帳號") -> LoginErrorType.WRONG_PASSWORD_OR_ACCOUNT
                extracted.contains("驗證碼") -> LoginErrorType.WRONG_VALIDATE_CODE
                else -> LoginErrorType.GENERAL
            }
            return LoginResult.Error(extracted, errType)
        }

        return when {
            html.contains("鎖定") || html.contains("錯誤次數過多") ->
                LoginResult.Error("登入錯誤次數過多，帳號已被系統暫時鎖定", LoginErrorType.TOO_MANY_ATTEMPTS)
            html.contains("帳號或密碼錯誤") || html.contains("密碼錯誤") || html.contains("帳號錯誤") || html.contains("查無此帳號") ->
                LoginResult.Error("帳號或密碼錯誤，請檢查後重新輸入", LoginErrorType.WRONG_PASSWORD_OR_ACCOUNT)
            html.contains("驗證碼錯誤") || html.contains("驗證碼不符") || html.contains("驗證碼過期") ->
                LoginResult.Error("驗證碼錯誤，已為您自動更新，請重試", LoginErrorType.WRONG_VALIDATE_CODE)
            else ->
                LoginResult.Error("登入失敗，請確認學號、密碼與驗證碼是否正確", LoginErrorType.GENERAL)
        }
    }

    suspend fun getSessionKey(payload: LoginPayload): LoginResult = withContext(Dispatchers.IO) {
        val targetSchool = payload.schNo.ifBlank { schoolCode }
        val formBody = FormBody.Builder()
            .add("loginId", payload.loginId)
            .add("pas1", payload.password)
            .add("password", payload.password)
            .add("validateCode", payload.validateCode)
            .add("validateSrc", payload.validateSrc)
            .add("schNo", targetSchool)
            .add("formToken", payload.formToken)
            .add("sub", "")
            .add("idToken", "")
            .add("sessionState", "")
            .build()

        // From TNFSH const.py: LOGIN_URL = f'{MAIN_URL}/Login.action?schNo={config.SCHNO}'
        val paths = listOf(
            "/Login.action?schNo=$targetSchool",
            "/Login.action",
            "/login.action?schNo=$targetSchool",
            "/login.action"
        )
        var lastError: String? = null

        for (path in paths) {
            try {
                val request = Request.Builder()
                    .url(normalizeUrl(path))
                    .header("User-Agent", userAgent)
                    .header("Referer", normalizeUrl("/Login.action?schNo=$targetSchool"))
                    .post(formBody)
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        lastError = "學校伺服器回應異常 (${response.code})"
                        return@use
                    }

                    val html = response.body?.string().orEmpty()
                    val matcher = Pattern.compile(
                        "<input[^>]+name=['\"]session_key['\"][^>]+value=['\"](.*?)['\"]",
                        Pattern.CASE_INSENSITIVE
                    ).matcher(html)

                    var sessionKey: String? = null
                    if (matcher.find()) {
                        sessionKey = matcher.group(1)
                    } else {
                        val matcher2 = Pattern.compile(
                            "<input[^>]+value=['\"](.*?)['\"][^>]+name=['\"]session_key['\"]",
                            Pattern.CASE_INSENSITIVE
                        ).matcher(html)
                        if (matcher2.find()) {
                            sessionKey = matcher2.group(1)
                        }
                    }

                    if (sessionKey.isNullOrBlank()) {
                        return@withContext parseLoginErrorFromHtml(html)
                    }

                    val needReset = html.contains("變更密碼")
                    return@withContext LoginResult.Success(sessionKey, needReset)
                }
            } catch (e: Exception) {
                lastError = e.localizedMessage
            }
        }

        LoginResult.Error(lastError ?: "無法連線至校務系統，請檢查網路或切換為體驗模式", LoginErrorType.REMOTE_SERVER_ERROR)
    }

    suspend fun getStudentInfo(sessionKey: String, loginId: String = ""): StudentInfo = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("session_key", sessionKey)
            .build()

        // From TNFSH const.py: INDEX_URL = f'{MAIN_URL}/Index.action'
        val indexPaths = listOf("/Index.action", "/index.action")
        var html = ""
        for (path in indexPaths) {
            var foundUserInfo = false
            try {
                val request = Request.Builder()
                    .url(normalizeUrl(path))
                    .header("User-Agent", userAgent)
                    .post(formBody)
                    .build()

                client.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val candidateHtml = resp.body?.string().orEmpty()
                        if (candidateHtml.contains("userInfo")) {
                            html = candidateHtml
                            foundUserInfo = true
                        } else if (html.isEmpty()) {
                            html = candidateHtml
                        }
                    }
                }
            } catch (_: Exception) {}
            if (foundUserInfo) break
        }

        val currentSchoolName = SupportedSchool.findByCode(schoolCode).fullName
        var childId = loginId
        val i = html.indexOf("id=\"userInfo\">")
        if (i != -1) {
            val start = i + 14
            val end = html.indexOf("<", start)
            val base64Str = if (end != -1) html.substring(start, end).trim() else ""
            if (base64Str.isNotBlank()) {
                try {
                    val decodedJsonStr = String(Base64.decode(base64Str, Base64.DEFAULT), Charsets.UTF_8)
                    val userJson = JSONObject(decodedJsonStr)
                    val cid = userJson.optString("childId", "")
                    if (cid.isNotBlank()) childId = cid
                } catch (_: Exception) {}
            }
        }

        var seat = ""
        var clsNo = ""
        try {
            val classReqBody = FormBody.Builder()
                .add("session_key", sessionKey)
                .add("pId", childId.ifBlank { loginId })
                .build()

            val classRequest = Request.Builder()
                .url(normalizeUrl("/B0410S_StdSemeView_select0410.action"))
                .header("User-Agent", userAgent)
                .post(classReqBody)
                .build()

            client.newCall(classRequest).execute().use { resp ->
                if (resp.isSuccessful) {
                    val respJson = JSONObject(resp.body?.string().orEmpty())
                    val dataObj = respJson.optJSONObject("data")
                    if (dataObj != null) {
                        seat = dataObj.optString("seat", "")
                        clsNo = dataObj.optString("clsNo", "")
                    }
                }
            }
        } catch (_: Exception) {}

        val formattedClass = if (clsNo.length > 3) clsNo.substring(3) else clsNo
        StudentInfo(
            studentId = loginId.ifBlank { childId },
            childId = childId,
            name = "",
            seatNumber = seat,
            classNumber = formattedClass,
            schoolCode = schoolCode,
            schoolName = currentSchoolName
        )
    }

    suspend fun getAllSemesterInfo(
        sessionKey: String,
        primaryId: String,
        fallbackId: String = ""
    ): List<SemesterInfo> = withContext(Dispatchers.IO) {
        val idsToTry = listOf(primaryId, fallbackId).filter { it.isNotBlank() }.distinct()
        for (stdId in idsToTry) {
            try {
                val formBody = FormBody.Builder()
                    .add("session_key", sessionKey)
                    .add("stdId", stdId)
                    .add("statusM", "15")
                    .build()

                val request = Request.Builder()
                    .url(normalizeUrl("/A0410S_StdSemeView_select.action"))
                    .header("User-Agent", userAgent)
                    .post(formBody)
                    .build()

                client.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val json = JSONObject(resp.body?.string().orEmpty())
                        val rows = json.optJSONArray("dataRows")
                        if (rows != null && rows.length() > 0) {
                            val list = mutableListOf<SemesterInfo>()
                            for (idx in 0 until rows.length()) {
                                val item = rows.optJSONObject(idx) ?: continue
                                list.add(
                                    SemesterInfo(
                                        stdSemeId = item.optString("id", ""),
                                        syear = item.optInt("syear", 0),
                                        seme = item.optInt("seme", 0),
                                        grade = item.optInt("grade", 0)
                                    )
                                )
                            }
                            if (list.isNotEmpty()) {
                                return@withContext list.sortedWith(
                                    compareByDescending<SemesterInfo> { it.syear }.thenByDescending { it.seme }
                                )
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }
        emptyList()
    }

    suspend fun getSchoolYearExams(sessionKey: String, year: Int, seme: Int): List<ExamItem> = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("session_key", sessionKey)
            .add("sidx", "syear,seme,itemNo")
            .add("syear", year.toString())
            .add("seme", seme.toString())
            .build()

        val request = Request.Builder()
            .url(normalizeUrl("/A0410S_Item_select.action"))
            .header("User-Agent", userAgent)
            .post(formBody)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext emptyList()
            val json = JSONObject(resp.body?.string().orEmpty())
            val rows = json.optJSONArray("dataRows") ?: return@withContext emptyList()
            val list = mutableListOf<ExamItem>()
            for (idx in 0 until rows.length()) {
                val item = rows.getJSONObject(idx)
                list.add(
                    ExamItem(
                        itemId = item.optString("id", ""),
                        year = item.optInt("syear", year),
                        semester = item.optInt("seme", seme),
                        examName = item.optString("name", "考試 $idx")
                    )
                )
            }
            list
        }
    }

    suspend fun getSingleExamScores(sessionKey: String, itemId: String, stdSemeId: String): List<SubjectScore> = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("session_key", sessionKey)
            .add("itemId", itemId)
            .add("stdSemeId", stdSemeId)
            .build()

        val request = Request.Builder()
            .url(normalizeUrl("/A0410S_OpenItemScoreView_selectA0410s.action"))
            .header("User-Agent", userAgent)
            .post(formBody)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext emptyList()
            val json = JSONObject(resp.body?.string().orEmpty())
            val rows = json.optJSONArray("dataRows") ?: return@withContext emptyList()
            val list = mutableListOf<SubjectScore>()
            for (idx in 0 until rows.length()) {
                val item = rows.optJSONObject(idx) ?: continue
                val rawSubject = item.optString("subjName", "").ifBlank {
                    item.optString("subjId", "")
                }
                val rawScore = if (item.isNull("score")) "" else item.optString("score", "").trim()
                val classAvg = if (item.isNull("yl")) "" else item.optString("yl", "").trim()
                val highMark = if (item.isNull("yh")) "" else item.optString("yh", "").trim()
                val passRate = if (item.isNull("passRate")) "" else item.optString("passRate", "").trim()
                val sd = if (item.isNull("sd")) "" else item.optString("sd", "").trim()
                val scorePg = if (item.isNull("scorePg")) "" else item.optString("scorePg", "").trim()

                val distribution = ScoreDistribution(
                    t95 = item.optInt("t95", 0),
                    t90 = item.optInt("t90", 0),
                    t85 = item.optInt("t85", 0),
                    t80 = item.optInt("t80", 0),
                    t75 = item.optInt("t75", 0),
                    t70 = item.optInt("t70", 0),
                    t65 = item.optInt("t65", 0),
                    t60 = item.optInt("t60", 0),
                    t55 = item.optInt("t55", 0),
                    t50 = item.optInt("t50", 0),
                    t45 = item.optInt("t45", 0),
                    t40 = item.optInt("t40", 0),
                    t35 = item.optInt("t35", 0),
                    t30 = item.optInt("t30", 0),
                    t25 = item.optInt("t25", 0),
                    t20 = item.optInt("t20", 0),
                    t0 = item.optInt("t0", 0)
                )

                val detailStat = SubjectDetailStat(
                    classAverage = classAvg,
                    classHighMark = highMark,
                    passRate = passRate,
                    standardDeviation = sd,
                    percentileRank = scorePg,
                    distribution = distribution
                )

                list.add(
                    SubjectScore(
                        subject = rawSubject,
                        examName = item.optString("itemId", ""),
                        score = rawScore,
                        classAverage = classAvg,
                        isParticipated = item.optString("noExamMark", ""),
                        credits = item.optString("credits", ""),
                        detailStat = detailStat
                    )
                )
            }
            list
        }
    }

    suspend fun getExamStats(sessionKey: String, itemId: String, stdSemeId: String): ExamStats = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("session_key", sessionKey)
            .add("itemId", itemId)
            .add("stdSemeId", stdSemeId)
            .build()

        val request = Request.Builder()
            .url(normalizeUrl("/A0410S_ItemScoreStat_select.action"))
            .header("User-Agent", userAgent)
            .post(formBody)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext ExamStats()
            val json = JSONObject(resp.body?.string().orEmpty())
            val rows = json.optJSONArray("dataRows") ?: return@withContext ExamStats()
            if (rows.length() == 0) return@withContext ExamStats()

            val r = rows.getJSONObject(0)
            ExamStats(
                classRank = r.optNonNullString("orderC"),
                classCount = r.optNonNullString("pnmC"),
                groupRank = r.optNonNullString("orderS"),
                groupCount = r.optNonNullString("pnmS"),
                allRank = r.optNonNullString("orderG"),
                allCount = r.optNonNullString("pnmG"),
                scoreSum = r.optNonNullString("scoreT"),
                average = r.optNonNullString("scoreV")
            )
        }
    }

    suspend fun getSubjectTermScores(sessionKey: String, stdSemeId: String): List<SubjectTermScore> = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("session_key", sessionKey)
            .add("pId", stdSemeId)
            .build()

        val request = Request.Builder()
            .url(normalizeUrl("/A0410S_OpenStdView_selectA0410s.action"))
            .header("User-Agent", userAgent)
            .post(formBody)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext emptyList()
            val json = JSONObject(resp.body?.string().orEmpty())
            val rows = json.optJSONArray("dataRows") ?: return@withContext emptyList()
            val list = mutableListOf<SubjectTermScore>()
            for (idx in 0 until rows.length()) {
                val item = rows.getJSONObject(idx)
                val classAvg = item.optNonNullString("yl").trim()
                val highMark = item.optNonNullString("yh").trim()
                val passRate = item.optNonNullString("passRate").trim()
                val sd = item.optNonNullString("sd").trim()
                val scorePg = item.optNonNullString("scorePg").trim()

                val distribution = ScoreDistribution(
                    t95 = item.optInt("t95", 0),
                    t90 = item.optInt("t90", 0),
                    t85 = item.optInt("t85", 0),
                    t80 = item.optInt("t80", 0),
                    t75 = item.optInt("t75", 0),
                    t70 = item.optInt("t70", 0),
                    t65 = item.optInt("t65", 0),
                    t60 = item.optInt("t60", 0),
                    t55 = item.optInt("t55", 0),
                    t50 = item.optInt("t50", 0),
                    t45 = item.optInt("t45", 0),
                    t40 = item.optInt("t40", 0),
                    t35 = item.optInt("t35", 0),
                    t30 = item.optInt("t30", 0),
                    t25 = item.optInt("t25", 0),
                    t20 = item.optInt("t20", 0),
                    t0 = item.optInt("t0", 0)
                )

                list.add(
                    SubjectTermScore(
                        subject = item.optNonNullString("subjId"),
                        courseType = item.optNonNullString("courseType"),
                        credits = item.optNonNullString("credits"),
                        isPass = item.optNonNullString("passYn") == "是",
                        score = item.optNonNullString("score"),
                        scoreOriginal = item.optNonNullString("scoreSrc"),
                        scoreExamed = item.optNonNullString("scoreExam"),
                        scoreRetake = item.optNonNullString("scoreRem"),
                        classAverage = classAvg,
                        classRank = item.optNonNullString("orderC"),
                        groupRank = item.optNonNullString("orderS"),
                        allRank = item.optNonNullString("orderG"),
                        classHighMark = highMark,
                        passRate = passRate,
                        standardDeviation = sd,
                        percentileRank = scorePg,
                        distribution = distribution
                    )
                )
            }
            list
        }
    }

    suspend fun getTermScoresRanking(sessionKey: String, stdSemeId: String): TermRanking = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("session_key", sessionKey)
            .add("pId", stdSemeId)
            .build()

        val request = Request.Builder()
            .url(normalizeUrl("/A0410S_OpenStdView_selectA0410s.action"))
            .header("User-Agent", userAgent)
            .post(formBody)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext TermRanking()
            val json = JSONObject(resp.body?.string().orEmpty())
            val rows = json.optJSONArray("dataRows") ?: return@withContext TermRanking()
            if (rows.length() == 0) return@withContext TermRanking()
            val r = rows.getJSONObject(0)
            TermRanking(
                classRank = r.optNonNullString("orderCQ"),
                groupRank = r.optNonNullString("orderSQ"),
                allRank = r.optNonNullString("orderGQ")
            )
        }
    }

    private fun JSONObject.optNonNullString(key: String, fallback: String = ""): String {
        return if (isNull(key)) fallback else optString(key, fallback)
    }

    suspend fun getRewardsRecord(sessionKey: String): List<RewardRecord> = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("session_key", sessionKey)
            .build()

        val request = Request.Builder()
            .url(normalizeUrl("/B0305S_Reward_select.action"))
            .header("User-Agent", userAgent)
            .post(formBody)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext emptyList()
            val json = JSONObject(resp.body?.string().orEmpty())
            val rows = json.optJSONArray("dataRows") ?: return@withContext emptyList()
            val list = mutableListOf<RewardRecord>()
            for (idx in 0 until rows.length()) {
                val item = rows.getJSONObject(idx)
                list.add(
                    RewardRecord(
                        syear = item.optInt("syear", 0),
                        seme = item.optInt("seme", 0),
                        fact = item.optString("fact", ""),
                        desc = item.optString("rewardArticleId", ""),
                        majorMerit = item.optInt("reward1", 0),
                        minorMerit = item.optInt("reward2", 0),
                        commendation = item.optInt("reward3", 0),
                        majorDemerit = item.optInt("reward4", 0),
                        minorDemerit = item.optInt("reward5", 0),
                        warning = item.optInt("reward6", 0),
                        cancel = item.optString("cancelYn", ""),
                        cancelDate = item.optString("cancelDt", "")
                    )
                )
            }
            list.sortedWith(compareByDescending<RewardRecord> { it.syear }.thenByDescending { it.seme })
        }
    }

    suspend fun getAbsenceRecord(sessionKey: String): List<AbsenceRecord> = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("session_key", sessionKey)
            .add("rows", "1095")
            .build()

        val request = Request.Builder()
            .url(normalizeUrl("/B0209S_Absence_select.action"))
            .header("User-Agent", userAgent)
            .post(formBody)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext emptyList()
            val json = JSONObject(resp.body?.string().orEmpty())
            val rows = json.optJSONArray("dataRows") ?: return@withContext emptyList()
            val list = mutableListOf<AbsenceRecord>()
            for (idx in 0 until rows.length()) {
                val item = rows.getJSONObject(idx)
                val lessons = (1..8).map { item.optString("lesson$it", "") }
                list.add(
                    AbsenceRecord(
                        syear = item.optInt("syear", 0),
                        seme = item.optInt("seme", 0),
                        date = item.optString("absenceDt", ""),
                        morning = item.optString("morn", ""),
                        flagRaising = item.optString("raiseFlag", ""),
                        lessons = lessons,
                        rest = item.optString("rest", "")
                    )
                )
            }
            list.sortedByDescending { it.date }
        }
    }

    suspend fun getGraduationCredits(sessionKey: String, stdSemeId: String): List<GraduationCreditItem> = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("session_key", sessionKey)
            .add("stdSemeId", stdSemeId)
            .add("pId", "2")
            .build()

        val request = Request.Builder()
            .url(normalizeUrl("/A0410S_GradCredit_select.action"))
            .header("User-Agent", userAgent)
            .post(formBody)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext emptyList()
            val json = JSONObject(resp.body?.string().orEmpty())
            val rows = json.optJSONArray("dataRows") ?: return@withContext emptyList()
            val list = mutableListOf<GraduationCreditItem>()
            for (idx in 0 until rows.length()) {
                val item = rows.getJSONObject(idx)
                val type = when (item.optString("areaM", "")) {
                    "C1" -> "總應修學分"
                    "C2" -> "畢業學分"
                    "C4" -> "部定必修學分"
                    "C9" -> "選修學分"
                    else -> item.optString("areaM", "其他學分")
                }
                list.add(
                    GraduationCreditItem(
                        typeName = type,
                        requiredCredits = item.optString("credSum", ""),
                        observedCredits = item.optString("credits", "")
                    )
                )
            }
            list
        }
    }

    suspend fun getWeeklyLessons(sessionKey: String, dateString: String? = null): WeeklyTimetable? = withContext(Dispatchers.IO) {
        val targetDate = if (!dateString.isNullOrBlank()) {
            dateString.trim()
        } else {
            val sdf = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.TAIWAN).apply {
                timeZone = java.util.TimeZone.getTimeZone("Asia/Taipei")
            }
            sdf.format(java.util.Date())
        }

        val formBody = FormBody.Builder()
            .add("session_key", sessionKey)
            .add("d", targetDate)
            .build()

        val request = Request.Builder()
            .url(normalizeUrl("/myLessons.action"))
            .header("User-Agent", userAgent)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Accept", "application/json, text/javascript, */*; q=0.01")
            .post(formBody)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val bodyStr = resp.body?.string().orEmpty()
            parseTimetableResponse(bodyStr)
        }
    }

    internal fun parsePeriodNumber(rawNo: String, rowIndex: Int): Int {
        val trimmed = rawNo.trim()
        if (trimmed.contains("午休") || trimmed == "午") return 9
        if (trimmed.contains("早修") || trimmed == "早" || trimmed.contains("朝會")) return 0
        trimmed.toIntOrNull()?.let { return it }
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isNotEmpty()) {
            digits.toIntOrNull()?.let { return it }
        }
        val chineseMap = mapOf(
            '一' to 1, '二' to 2, '三' to 3, '四' to 4,
            '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9
        )
        trimmed.firstOrNull { it in chineseMap }?.let { return chineseMap.getValue(it) }
        return rowIndex + 1
    }

    internal fun parseTimetableResponse(bodyStr: String): WeeklyTimetable? {
        if (bodyStr.isBlank()) return null
        val json = try {
            JSONObject(bodyStr)
        } catch (_: Exception) {
            return null
        }

        val dataObj = json.optJSONObject("data")
        val pw = dataObj?.optString("pw", "").orEmpty()
        val nw = dataObj?.optString("nw", "").orEmpty()
        val pm = dataObj?.optString("pm", "").orEmpty()
        val nm = dataObj?.optString("nm", "").orEmpty()
        val mh = dataObj?.optString("mh", "").orEmpty()
        val yr = dataObj?.optString("yr", "").orEmpty()

        val dsArr = dataObj?.optJSONArray("ds")
        val datesList = mutableListOf<String>()
        if (dsArr != null) {
            for (i in 0 until dsArr.length()) {
                val dVal = dsArr.optString(i, "").trim()
                if (dVal.isNotBlank()) datesList.add(dVal)
            }
        }

        val startDate = datesList.firstOrNull() ?: ""
        val endDate = datesList.lastOrNull() ?: ""

        val rows = json.optJSONArray("dataRows") ?: return null
        val lessons = mutableListOf<LessonItem>()

        for (rowIndex in 0 until rows.length()) {
            val rowObj = rows.optJSONObject(rowIndex) ?: continue
            // 'no' can be numeric string "1".."9" or localized labels like "午休" / "第5節" / "早修"
            val rawNo = rowObj.optString("no", "").ifBlank { (rowIndex + 1).toString() }
            val periodNo = parsePeriodNumber(rawNo, rowIndex)
            val startTime = rowObj.optString("b", "").trim()
            val endTime = rowObj.optString("e", "").trim()

            // Primary parser based on real TCFSH / JuYao system: o1..o5, t1..t5, c1..c5
            for (dayIdx in 1..7) {
                val subj = rowObj.optString("o$dayIdx", "").trim()
                val teacher = rowObj.optString("t$dayIdx", "").trim()
                val code = rowObj.optString("c$dayIdx", "").trim()

                if (subj.isNotBlank()) {
                    lessons.add(
                        LessonItem(
                            periodNo = periodNo,
                            dayOfWeek = dayIdx,
                            subjectName = subj,
                            roomOrTeacher = teacher,
                            courseCode = code,
                            startTime = startTime,
                            endTime = endTime
                        )
                    )
                }
            }

            // Secondary fallback for legacy/alternate formats: check sYYYYMMDD or d1..d7 if no o1..o5 matched
            if (lessons.none { it.periodNo == periodNo }) {
                val totalDays = maxOf(7, datesList.size)
                for (dayIdx in 0 until totalDays) {
                    val dayOfWeek = dayIdx + 1
                    var cellText = ""

                    if (dayIdx < datesList.size) {
                        val rawDate = datesList[dayIdx]
                        val cleanDate = if (rawDate.startsWith("s")) rawDate.substring(1) else rawDate
                        cellText = rowObj.optString("s$cleanDate", "").trim()
                        if (cellText.isBlank()) {
                            cellText = rowObj.optString(rawDate, "").trim()
                        }
                    }

                    if (cellText.isBlank()) {
                        cellText = rowObj.optString("d$dayOfWeek", "")
                            .ifBlank { rowObj.optString("w$dayOfWeek", "") }
                            .ifBlank { rowObj.optString("day$dayOfWeek", "") }
                            .trim()
                    }

                    if (cellText.isNotBlank()) {
                        val cleaned = cellText
                            .replace("<br>", "\n")
                            .replace("<br/>", "\n")
                            .replace("<br />", "\n")
                        val parts = cleaned.split("\n").map { it.trim() }.filter { it.isNotBlank() }
                        val subjectName = parts.getOrNull(0) ?: ""
                        val roomOrTeacher = parts.drop(1).joinToString(" · ")

                        if (subjectName.isNotBlank()) {
                            lessons.add(
                                LessonItem(
                                    periodNo = periodNo,
                                    dayOfWeek = dayOfWeek,
                                    subjectName = subjectName,
                                    roomOrTeacher = roomOrTeacher,
                                    startTime = startTime,
                                    endTime = endTime
                                )
                            )
                        }
                    }
                }
            }
        }

        val snippet = if (bodyStr.length > 2000) bodyStr.take(2000) + "..." else bodyStr

        return WeeklyTimetable(
            schoolYear = yr.toIntOrNull() ?: 0,
            semester = mh.toIntOrNull() ?: 0,
            startDate = startDate,
            endDate = endDate,
            monthLabel = mh,
            yearLabel = yr,
            prevWeekDay = pw,
            nextWeekDay = nw,
            prevMonthDay = pm,
            nextMonthDay = nm,
            rawDates = datesList,
            lessons = lessons,
            lastSyncTimestamp = System.currentTimeMillis(),
            rawJsonSnippet = snippet
        )
    }

    /**
     * V4.2.0-beta.2 Experimental: Downloads midterm exam report from JuYao `/A0452R1.action`
     * ("列印期中考成績通知單") in any user-selected format (PDF, RTF, DOCX, XLS, CSV, XML, HTML, or custom).
     */
    suspend fun downloadExamReport(
        sessionKey: String,
        syear: Int,
        seme: Int,
        itemId: String,
        options: com.example.util.ExamReportRequestOptions
    ): com.example.util.RawExamReportResponse = withContext(Dispatchers.IO) {
        val formBuilder = FormBody.Builder()
        val fields = options.toFormFields(
            sessionKey = sessionKey,
            syear = syear,
            seme = seme,
            itemId = itemId
        )
        for ((k, v) in fields) {
            formBuilder.add(k, v)
        }

        val request = Request.Builder()
            .url(normalizeUrl("/A0452R1.action"))
            .header("User-Agent", userAgent)
            .header("Referer", normalizeUrl("/Index.action"))
            .post(formBuilder.build())
            .build()

        client.newCall(request).execute().use { resp ->
            val rawBytes = resp.body?.bytes() ?: ByteArray(0)
            com.example.util.RawExamReportResponse(
                httpCode = resp.code,
                isSuccessful = resp.isSuccessful,
                contentType = resp.header("Content-Type").orEmpty(),
                contentDisposition = resp.header("Content-Disposition").orEmpty(),
                bytes = rawBytes
            )
        }
    }

    /**
     * V4.2.0-beta.3 Experimental: Downloads midterm exam group score distribution sheet
     * from JuYao `/A0457R1.action` ("列印期中考類組組距一覽表").
     */
    suspend fun downloadGroupDistributionReport(
        sessionKey: String,
        syear: Int,
        seme: Int,
        itemId: String,
        options: com.example.util.GroupDistributionRequestOptions
    ): com.example.util.RawExamReportResponse = withContext(Dispatchers.IO) {
        val formBuilder = FormBody.Builder()
        val fields = options.toFormFields(
            sessionKey = sessionKey,
            syear = syear,
            seme = seme,
            itemId = itemId
        )
        for ((k, v) in fields) {
            formBuilder.add(k, v)
        }

        val request = Request.Builder()
            .url(normalizeUrl("/A0457R1.action"))
            .header("User-Agent", userAgent)
            .header("Referer", normalizeUrl("/Index.action"))
            .post(formBuilder.build())
            .build()

        client.newCall(request).execute().use { resp ->
            val rawBytes = resp.body?.bytes() ?: ByteArray(0)
            com.example.util.RawExamReportResponse(
                httpCode = resp.code,
                isSuccessful = resp.isSuccessful,
                contentType = resp.header("Content-Type").orEmpty(),
                contentDisposition = resp.header("Content-Disposition").orEmpty(),
                bytes = rawBytes
            )
        }
    }
}
