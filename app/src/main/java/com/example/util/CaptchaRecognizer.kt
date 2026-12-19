package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * On-device Captcha Recognizer using Google ML Kit Text Recognition with advanced multi-pass image preprocessing.
 * Accurately recognizes standard 4-character alphanumeric uppercase captchas (e.g. TJQ8, VYQA, G2VL, S39X).
 *
 * Preprocessing stages:
 * 1. 4-border dark framing detection and automatic edge-trimming (removes outer border box artifacts).
 * 2. Multi-pass recognition:
 *    - Pass 1: Crisp upscaled & white-margin padded image.
 *    - Pass 2: Color saturation & luminance separation (suppresses pastel rainbow background noise dots).
 *    - Pass 3: High-contrast binarization with adaptive thresholding (sharpens character strokes like 'Q', 'Y', '8').
 */
object CaptchaRecognizer {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    @Volatile
    var isModelDownloading: Boolean = false
        private set

    /**
     * Suspend function to recognize captcha on a background coroutine dispatcher.
     */
    suspend fun recognize(bitmap: Bitmap): String? = withContext(Dispatchers.Default) {
        val result = recognizeSync(bitmap)
        if (result != null) {
            isModelDownloading = false
        }
        result
    }

    /**
     * Synchronous recognition logic (safe to call from background threads).
     */
    fun recognizeSync(bitmap: Bitmap): String? {
        return try {
            val width = bitmap.width
            val height = bitmap.height
            if (width < 10 || height < 10) return null

            // Step 1: Crop outer border box that frequently tricks ML Kit
            val trimmedBitmap = cropOuterBorderBox(bitmap)

            // Pass 1: Cleaned and upscaled with white border
            val pass1 = createScaledPaddedBitmap(trimmedBitmap, scale = 3.5f, pad = 24)
            val resultPass1 = runOcr(pass1)
            if (resultPass1 != null && resultPass1.length == 4) {
                isModelDownloading = false
                return resultPass1
            }

            // Pass 2: Color-saturation & luminance filtered (great for separating colorful characters from rainbow noise)
            val pass2 = createDenoisedBitmap(trimmedBitmap, scale = 3.5f, pad = 24)
            val resultPass2 = runOcr(pass2)
            if (resultPass2 != null && resultPass2.length == 4) {
                isModelDownloading = false
                return resultPass2
            }

            // Pass 3: Adaptive high-contrast binarization (great for tricky letter strokes like 'Q' tail or low-contrast 'Y')
            val pass3 = createAdaptiveBinarizedBitmap(trimmedBitmap, scale = 3.5f, pad = 24)
            val resultPass3 = runOcr(pass3)
            if (resultPass3 != null && resultPass3.length == 4) {
                isModelDownloading = false
                return resultPass3
            }

            // Fallback: Pick the best 4-char candidate or longest candidate
            val candidate = listOfNotNull(resultPass1, resultPass2, resultPass3)
                .firstOrNull { it.length == 4 }
                ?: listOfNotNull(resultPass1, resultPass2, resultPass3).maxByOrNull { it.length }

            if (candidate != null) {
                isModelDownloading = false
            }
            candidate
        } catch (_: Throwable) {
            null
        }
    }

    private fun runOcr(bitmap: Bitmap): String? {
        return try {
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val task = recognizer.process(inputImage)
            val visionText = Tasks.await(task, 2500, TimeUnit.MILLISECONDS)
            val rawText = visionText.text
            if (rawText.isNullOrBlank()) return null

            // Sanitize: uppercase latin letters and digits only
            val sanitized = rawText.uppercase()
                .replace(" ", "")
                .replace("\n", "")
                .replace("\r", "")
                .filter { it in 'A'..'Z' || it in '0'..'9' }

            if (sanitized.length == 4) {
                sanitized
            } else if (sanitized.length > 4) {
                sanitized.take(4)
            } else if (sanitized.isNotEmpty()) {
                sanitized
            } else {
                null
            }
        } catch (e: Throwable) {
            val msg = (e.message ?: e.cause?.message).orEmpty().lowercase()
            if (msg.contains("download") || msg.contains("waiting") || msg.contains("not yet available") || msg.contains("module")) {
                isModelDownloading = true
            }
            null
        }
    }

    /**
     * Detects and removes the outer 1-2px dark border rectangle commonly present around JuYao captchas.
     * Prevents ML Kit from misinterpreting the border as characters (e.g. 'I', '|', '[') or distorting letters.
     */
    private fun cropOuterBorderBox(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 20 || h < 14) return src

        var topCrop = 0
        var bottomCrop = 0
        var leftCrop = 0
        var rightCrop = 0

        // Check top 2 rows
        for (y in 0 until minOf(2, h / 4)) {
            var darkCount = 0
            for (x in 0 until w) {
                if (isDarkBorderPixel(src.getPixel(x, y))) darkCount++
            }
            if (darkCount > w * 0.45) {
                topCrop = y + 1
            }
        }

        // Check bottom 2 rows
        for (y in (h - 1) downTo maxOf(h - 3, h / 2)) {
            var darkCount = 0
            for (x in 0 until w) {
                if (isDarkBorderPixel(src.getPixel(x, y))) darkCount++
            }
            if (darkCount > w * 0.45) {
                bottomCrop = h - y
            }
        }

        // Check left 2 columns
        for (x in 0 until minOf(2, w / 4)) {
            var darkCount = 0
            for (y in 0 until h) {
                if (isDarkBorderPixel(src.getPixel(x, y))) darkCount++
            }
            if (darkCount > h * 0.45) {
                leftCrop = x + 1
            }
        }

        // Check right 2 columns
        for (x in (w - 1) downTo maxOf(w - 3, w / 2)) {
            var darkCount = 0
            for (y in 0 until h) {
                if (isDarkBorderPixel(src.getPixel(x, y))) darkCount++
            }
            if (darkCount > h * 0.45) {
                rightCrop = w - x
            }
        }

        val cropX = leftCrop
        val cropY = topCrop
        val cropW = (w - leftCrop - rightCrop).coerceAtLeast(10)
        val cropH = (h - topCrop - bottomCrop).coerceAtLeast(10)

        return try {
            Bitmap.createBitmap(src, cropX, cropY, cropW, cropH)
        } catch (_: Throwable) {
            src
        }
    }

    private fun isDarkBorderPixel(pixel: Int): Boolean {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        return r < 75 && g < 75 && b < 75
    }

    private fun createScaledPaddedBitmap(src: Bitmap, scale: Float, pad: Int): Bitmap {
        val srcW = src.width
        val srcH = src.height
        val scaledW = (srcW * scale).toInt().coerceAtLeast(1)
        val scaledH = (srcH * scale).toInt().coerceAtLeast(1)

        val outBitmap = Bitmap.createBitmap(scaledW + pad * 2, scaledH + pad * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBitmap)
        canvas.drawColor(Color.WHITE)

        val scaledSrc = Bitmap.createScaledBitmap(src, scaledW, scaledH, true)
        canvas.drawBitmap(scaledSrc, pad.toFloat(), pad.toFloat(), null)
        return outBitmap
    }

    private fun createDenoisedBitmap(src: Bitmap, scale: Float, pad: Int): Bitmap {
        val cw = src.width
        val ch = src.height

        val filtered = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)
        val hsv = FloatArray(3)

        for (y in 0 until ch) {
            for (x in 0 until cw) {
                val p = src.getPixel(x, y)
                Color.colorToHSV(p, hsv)
                val saturation = hsv[1]
                val value = hsv[2]

                // JuYao captcha text features: prominent saturation (green, red, purple) or deep dark color.
                // Rainbow noise dots in background: high brightness and low-to-moderate saturation.
                val isForeground = (saturation >= 0.20f && value <= 0.88f) || (value <= 0.52f)
                if (isForeground) {
                    filtered.setPixel(x, y, Color.rgb(20, 20, 20))
                } else {
                    filtered.setPixel(x, y, Color.WHITE)
                }
            }
        }

        val scaledW = (cw * scale).toInt().coerceAtLeast(1)
        val scaledH = (ch * scale).toInt().coerceAtLeast(1)
        val outBitmap = Bitmap.createBitmap(scaledW + pad * 2, scaledH + pad * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBitmap)
        canvas.drawColor(Color.WHITE)

        val scaledSrc = Bitmap.createScaledBitmap(filtered, scaledW, scaledH, false)
        canvas.drawBitmap(scaledSrc, pad.toFloat(), pad.toFloat(), null)
        return outBitmap
    }

    private fun createAdaptiveBinarizedBitmap(src: Bitmap, scale: Float, pad: Int): Bitmap {
        val cw = src.width
        val ch = src.height

        val binarized = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)

        // Compute average luminance of background (approximated by corner pixels)
        val corners = listOf(
            src.getPixel(0, 0),
            src.getPixel(cw - 1, 0),
            src.getPixel(0, ch - 1),
            src.getPixel(cw - 1, ch - 1)
        )
        val bgLuminance = corners.map { pixelToLuminance(it) }.average().toFloat()

        for (y in 0 until ch) {
            for (x in 0 until cw) {
                val p = src.getPixel(x, y)
                val lum = pixelToLuminance(p)
                // A pixel significantly darker than background or with high chromatic contrast is text
                val diff = bgLuminance - lum
                if (diff > 35f || lum < 120f) {
                    binarized.setPixel(x, y, Color.BLACK)
                } else {
                    binarized.setPixel(x, y, Color.WHITE)
                }
            }
        }

        val scaledW = (cw * scale).toInt().coerceAtLeast(1)
        val scaledH = (ch * scale).toInt().coerceAtLeast(1)
        val outBitmap = Bitmap.createBitmap(scaledW + pad * 2, scaledH + pad * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBitmap)
        canvas.drawColor(Color.WHITE)

        val scaledSrc = Bitmap.createScaledBitmap(binarized, scaledW, scaledH, false)
        canvas.drawBitmap(scaledSrc, pad.toFloat(), pad.toFloat(), null)
        return outBitmap
    }

    private fun pixelToLuminance(pixel: Int): Float {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        return 0.299f * r + 0.587f * g + 0.114f * b
    }
}
