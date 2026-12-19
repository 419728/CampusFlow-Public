package com.example.util

import android.content.Context
import com.example.data.model.SystemLogCategory
import com.example.data.model.SystemLogEntry
import com.example.data.model.SystemLogSeverity
import kotlinx.coroutines.ThreadContextElement
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import java.io.IOException
import kotlin.coroutines.CoroutineContext

enum class TrafficOrigin(val label: String) {
    USER_FOREGROUND("前景使用者操作"),
    AUTHORIZED_SCORE_WORKER("授權背景成績檢查"),
    AUTHORIZED_CALENDAR_SYNC_WORKER("授權背景行事曆同步"),
    OFFLINE_WORKER("純本機排程任務"),
    UNKNOWN_BACKGROUND("未授權背景請求")
}

class BlockedBackgroundTrafficException(message: String) : IOException(message)

/**
 * Coroutine context element propagating [TrafficOrigin] across coroutine dispatchers.
 */
class NetworkTrafficOriginElement(
    private val origin: TrafficOrigin
) : ThreadContextElement<TrafficOrigin?> {

    companion object Key : CoroutineContext.Key<NetworkTrafficOriginElement>

    override val key: CoroutineContext.Key<*> = Key

    override fun updateThreadContext(context: CoroutineContext): TrafficOrigin? {
        val previous = NetworkTrafficGuard.currentOriginOrNull()
        NetworkTrafficGuard.setThreadOrigin(origin)
        return previous
    }

    override fun restoreThreadContext(context: CoroutineContext, oldState: TrafficOrigin?) {
        NetworkTrafficGuard.setThreadOrigin(oldState)
    }
}

/**
 * Central guard against unauthorized background network consumption.
 * Allows background requests ONLY for:
 *  1) [TrafficOrigin.AUTHORIZED_SCORE_WORKER] when `score_notification_enabled` is ON
 *  2) [TrafficOrigin.AUTHORIZED_CALENDAR_SYNC_WORKER] when `calendar_auto_sync_enabled` is ON with a valid iCal URL
 * Strictly blocks all other background requests and records BOTH blocked and permitted background connections to system logs.
 */
object NetworkTrafficGuard {
    private val threadOrigin = ThreadLocal<TrafficOrigin?>()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var logRecorder: ((SystemLogEntry) -> Unit)? = null

    fun bind(context: Context, recorder: (SystemLogEntry) -> Unit) {
        appContext = context.applicationContext
        logRecorder = recorder
    }

    internal fun setThreadOrigin(origin: TrafficOrigin?) {
        if (origin == null) {
            threadOrigin.remove()
        } else {
            threadOrigin.set(origin)
        }
    }

    fun currentOriginOrNull(): TrafficOrigin? = threadOrigin.get()

    fun resolveEffectiveOrigin(): TrafficOrigin {
        threadOrigin.get()?.let { return it }
        val threadName = Thread.currentThread().name
        if (threadName.contains("WM.task", ignoreCase = true) ||
            threadName.contains("WorkManager", ignoreCase = true) ||
            threadName.contains("androidx.work", ignoreCase = true)
        ) {
            return TrafficOrigin.UNKNOWN_BACKGROUND
        }
        return TrafficOrigin.USER_FOREGROUND
    }

    suspend fun <T> withOrigin(
        origin: TrafficOrigin,
        block: suspend () -> T
    ): T = withContext(NetworkTrafficOriginElement(origin)) {
        block()
    }

    fun isScoreBackgroundMonitoringEnabled(): Boolean {
        val ctx = appContext ?: return false
        val prefs = ctx.getSharedPreferences("school_system_prefs", Context.MODE_PRIVATE)
        return prefs.getBoolean("score_notification_enabled", false)
    }

    fun isCalendarBackgroundSyncEnabled(): Boolean {
        val ctx = appContext ?: return false
        val prefs = ctx.getSharedPreferences("school_system_prefs", Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean("calendar_auto_sync_enabled", false)
        val url = prefs.getString("ical_subscription_url", "")?.trim().orEmpty()
        return enabled && url.isNotBlank()
    }

    /**
     * Checks whether the current network call is authorized to execute.
     * Throws [BlockedBackgroundTrafficException] and records a TRAFFIC_GUARD log if rejected.
     */
    fun assertRequestAllowed(url: String, method: String = "GET") {
        val origin = resolveEffectiveOrigin()
        val path = extractPath(url)

        when (origin) {
            TrafficOrigin.USER_FOREGROUND -> return
            TrafficOrigin.AUTHORIZED_SCORE_WORKER -> {
                if (appContext == null || isScoreBackgroundMonitoringEnabled()) {
                    return
                }
                val msg = "已嚴格攔截背景成績連線（未開啟背景檢查新成績開關）：$method $path"
                recordLog(
                    category = SystemLogCategory.TRAFFIC_GUARD,
                    severity = SystemLogSeverity.BLOCKED,
                    title = msg,
                    detail = "來源：${origin.label} · 目標：$url"
                )
                throw BlockedBackgroundTrafficException(msg)
            }
            TrafficOrigin.AUTHORIZED_CALENDAR_SYNC_WORKER -> {
                if (appContext == null || isCalendarBackgroundSyncEnabled()) {
                    return
                }
                val msg = "已嚴格攔截背景行事曆同步（未開啟自動同步或缺少訂閱網址）：$method $path"
                recordLog(
                    category = SystemLogCategory.TRAFFIC_GUARD,
                    severity = SystemLogSeverity.BLOCKED,
                    title = msg,
                    detail = "來源：${origin.label} · 目標：$url"
                )
                throw BlockedBackgroundTrafficException(msg)
            }
            TrafficOrigin.OFFLINE_WORKER, TrafficOrigin.UNKNOWN_BACKGROUND -> {
                val msg = "已嚴格封鎖未授權背景網路請求：$method $path"
                recordLog(
                    category = SystemLogCategory.TRAFFIC_GUARD,
                    severity = SystemLogSeverity.BLOCKED,
                    title = msg,
                    detail = "來源：${origin.label} · 執行緒：${Thread.currentThread().name} · 目標：$url"
                )
                throw BlockedBackgroundTrafficException(msg)
            }
        }
    }

    private fun extractPath(url: String): String {
        return try {
            java.net.URI(url).path?.ifBlank { "/" } ?: url
        } catch (_: Exception) {
            url
        }
    }

    private fun extractHost(url: String): String {
        return try {
            java.net.URI(url).host?.ifBlank { url } ?: url
        } catch (_: Exception) {
            url
        }
    }

    private fun recordLog(
        category: SystemLogCategory,
        severity: SystemLogSeverity,
        title: String,
        detail: String,
        durationMs: Long? = null
    ) {
        try {
            logRecorder?.invoke(
                SystemLogEntry(
                    category = category,
                    severity = severity,
                    title = title,
                    detail = detail,
                    durationMs = durationMs
                )
            )
        } catch (_: Exception) {
            // Safe no-op if recorder unavailable
        }
    }

    private fun logAuthorizedBackgroundHttpResult(
        origin: TrafficOrigin,
        method: String,
        url: String,
        httpCode: Int,
        isSuccessful: Boolean,
        durationMs: Long
    ) {
        val category = when (origin) {
            TrafficOrigin.AUTHORIZED_SCORE_WORKER -> SystemLogCategory.SCORE_CHECK
            TrafficOrigin.AUTHORIZED_CALENDAR_SYNC_WORKER -> SystemLogCategory.CALENDAR_WIDGET
            else -> SystemLogCategory.SCHOOL_SYNC
        }
        val severity = if (isSuccessful) SystemLogSeverity.INFO else SystemLogSeverity.WARNING
        val path = extractPath(url)
        val host = extractHost(url)
        recordLog(
            category = category,
            severity = severity,
            title = "背景連線完成：$method $path (HTTP $httpCode)",
            detail = "授權通道：${origin.label} · 主機：$host · 完整目標：$url",
            durationMs = durationMs
        )
    }

    private fun logAuthorizedBackgroundHttpError(
        origin: TrafficOrigin,
        method: String,
        url: String,
        errorMessage: String,
        durationMs: Long
    ) {
        val path = extractPath(url)
        val host = extractHost(url)
        recordLog(
            category = SystemLogCategory.ERROR,
            severity = SystemLogSeverity.ERROR,
            title = "背景連線失敗：$method $path",
            detail = "授權通道：${origin.label} · 主機：$host · 錯誤：$errorMessage",
            durationMs = durationMs
        )
    }

    fun createInterceptor(): Interceptor = Interceptor { chain ->
        val request = chain.request()
        val url = request.url.toString()
        val method = request.method
        val origin = resolveEffectiveOrigin()

        assertRequestAllowed(url, method)

        if (origin == TrafficOrigin.USER_FOREGROUND) {
            return@Interceptor chain.proceed(request)
        }

        // All permitted background HTTP connections MUST leave an explicit audit entry
        val startNs = System.nanoTime()
        return@Interceptor try {
            val response = chain.proceed(request)
            val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
            logAuthorizedBackgroundHttpResult(
                origin = origin,
                method = method,
                url = url,
                httpCode = response.code,
                isSuccessful = response.isSuccessful,
                durationMs = durationMs
            )
            response
        } catch (e: Exception) {
            val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
            logAuthorizedBackgroundHttpError(
                origin = origin,
                method = method,
                url = url,
                errorMessage = e.localizedMessage ?: e.javaClass.simpleName,
                durationMs = durationMs
            )
            throw e
        }
    }
}
