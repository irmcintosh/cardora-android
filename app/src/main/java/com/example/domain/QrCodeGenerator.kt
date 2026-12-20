package com.example.domain

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.nio.charset.StandardCharsets

enum class QrContext(val displayTitle: String) {
    FULL_CONTACT("Full Contact QR"),
    CUSTOM_SHARE("Custom Share QR"),
    HOSTED_URL("Hosted Card Link QR")
}

sealed class QrGenerationResult {
    data class Success(
        val bitmap: Bitmap,
        val payload: String,
        val payloadBytes: Int,
        val isDenseWarning: Boolean
    ) : QrGenerationResult()

    data class PayloadTooLarge(
        val payloadBytes: Int,
        val maxRecommendedBytes: Int,
        val message: String
    ) : QrGenerationResult()

    data class Error(val message: String) : QrGenerationResult()
}

object QrCodeGenerator {
    // Practical reliable scanning limit on mobile cameras (QR Version ~24 at ECL L/M)
    const val MAX_RELIABLE_QR_BYTES = 1200
    const val DENSE_WARNING_BYTES = 750

    /**
     * Generates a high-contrast QR code Bitmap with pure white background (#FFFFFF),
     * deep near-black foreground (#0B1220), and a 4-module white quiet zone so it
     * remains reliably scannable in both light and dark modes.
     *
     * Never silently truncates contact data.
     */
    fun generateQrBitmap(
        payload: String,
        sizePx: Int = 1024
    ): QrGenerationResult {
        if (payload.isBlank()) {
            return QrGenerationResult.Error("No contact information available to encode.")
        }

        val byteCount = payload.toByteArray(StandardCharsets.UTF_8).size
        if (byteCount > MAX_RELIABLE_QR_BYTES) {
            return QrGenerationResult.PayloadTooLarge(
                payloadBytes = byteCount,
                maxRecommendedBytes = MAX_RELIABLE_QR_BYTES,
                message = "This business card contains $byteCount bytes of contact data, which exceeds the reliable scanning limit ($MAX_RELIABLE_QR_BYTES bytes) for a QR code. Use Custom Share to select essential fields, share a VCF contact file, or publish a Hosted Business Card URL instead."
            )
        }

        return try {
            val ecl = if (byteCount > DENSE_WARNING_BYTES) {
                ErrorCorrectionLevel.L
            } else {
                ErrorCorrectionLevel.M
            }
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ecl,
                EncodeHintType.MARGIN to 4 // Standard 4-module white quiet zone
            )

            val matrix = QRCodeWriter().encode(
                payload,
                BarcodeFormat.QR_CODE,
                sizePx,
                sizePx,
                hints
            )

            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            val fgColor = Color.rgb(11, 18, 32) // #0B1220 high contrast on white
            val bgColor = Color.WHITE

            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix[x, y]) fgColor else bgColor
                }
            }

            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height)

            QrGenerationResult.Success(
                bitmap = bitmap,
                payload = payload,
                payloadBytes = byteCount,
                isDenseWarning = byteCount > DENSE_WARNING_BYTES
            )
        } catch (e: Exception) {
            QrGenerationResult.Error(e.message ?: "Unable to generate QR code.")
        }
    }
}
