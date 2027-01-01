package com.example.notify.domain

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrInviteCodec {
    private const val URI_PREFIX = "groupsync://join?code="

    fun buildPayload(groupId: String): String {
        val clean = groupId.trim()
        require(clean.isNotEmpty()) { "Group ID cannot be empty for QR generation." }
        return "$URI_PREFIX$clean"
    }

    fun extractInviteCode(scannedRaw: String?): String? {
        val raw = scannedRaw?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return if (raw.startsWith(URI_PREFIX, ignoreCase = true)) {
            raw.substring(URI_PREFIX.length).trim().takeIf { it.isNotEmpty() }
        } else {
            raw
        }
    }

    fun encodeMatrix(groupId: String, size: Int = 65): Array<BooleanArray> {
        val payload = buildPayload(groupId)
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 1
        )
        val bitMatrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, size, size, hints)
        return Array(bitMatrix.height) { y ->
            BooleanArray(bitMatrix.width) { x ->
                bitMatrix.get(x, y)
            }
        }
    }

    fun decodeMatrixForVerification(matrix: Array<BooleanArray>): String? {
        if (matrix.isEmpty() || matrix[0].isEmpty()) return null
        val height = matrix.size
        val width = matrix[0].size
        val scale = 4
        val scaledW = width * scale
        val scaledH = height * scale
        val luminance = ByteArray(scaledW * scaledH) { idx ->
            val sx = (idx % scaledW) / scale
            val sy = (idx / scaledW) / scale
            if (matrix[sy][sx]) 0.toByte() else 255.toByte()
        }

        val source = object : LuminanceSource(scaledW, scaledH) {
            override fun getRow(y: Int, row: ByteArray?): ByteArray {
                val target = if (row == null || row.size < scaledW) ByteArray(scaledW) else row
                System.arraycopy(luminance, y * scaledW, target, 0, scaledW)
                return target
            }

            override fun getMatrix(): ByteArray = luminance
        }

        val bitmap = BinaryBitmap(HybridBinarizer(source))
        val decodedText = QRCodeReader().decode(bitmap).text
        return extractInviteCode(decodedText)
    }
}
