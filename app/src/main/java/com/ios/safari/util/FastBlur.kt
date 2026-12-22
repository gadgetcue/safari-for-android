package com.ios.safari.util

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min

/**
 * Fast multi-pass separable box blur for genuine frosted backdrop refraction across all Android versions
 * (complementing RenderEffect / Compose Modifier.blur on Android 12+).
 */
object FastBlur {

    fun blurDownscaled(source: Bitmap, radius: Int = 8, passes: Int = 2): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 2 || h <= 2 || radius <= 0) return source
        val pix = IntArray(w * h)
        source.getPixels(pix, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        val r = radius.coerceIn(1, 20)
        val window = r * 2 + 1

        repeat(passes) {
            // Horizontal pass
            for (y in 0 until h) {
                var rSum = 0; var gSum = 0; var bSum = 0
                val rowOff = y * w
                for (i in -r..r) {
                    val c = pix[rowOff + min(w - 1, max(0, i))]
                    rSum += (c ushr 16) and 0xFF
                    gSum += (c ushr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (x in 0 until w) {
                    tmp[rowOff + x] = (0xFF shl 24) or
                        ((rSum / window) shl 16) or
                        ((gSum / window) shl 8) or
                        (bSum / window)
                    val outIdx = rowOff + max(0, x - r)
                    val inIdx = rowOff + min(w - 1, x + r + 1)
                    val cOut = pix[outIdx]
                    val cIn = pix[inIdx]
                    rSum += ((cIn ushr 16) and 0xFF) - ((cOut ushr 16) and 0xFF)
                    gSum += ((cIn ushr 8) and 0xFF) - ((cOut ushr 8) and 0xFF)
                    bSum += (cIn and 0xFF) - (cOut and 0xFF)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                var rSum = 0; var gSum = 0; var bSum = 0
                for (i in -r..r) {
                    val c = tmp[min(h - 1, max(0, i)) * w + x]
                    rSum += (c ushr 16) and 0xFF
                    gSum += (c ushr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (y in 0 until h) {
                    pix[y * w + x] = (0xFF shl 24) or
                        ((rSum / window) shl 16) or
                        ((gSum / window) shl 8) or
                        (bSum / window)
                    val outIdx = max(0, y - r) * w + x
                    val inIdx = min(h - 1, y + r + 1) * w + x
                    val cOut = tmp[outIdx]
                    val cIn = tmp[inIdx]
                    rSum += ((cIn ushr 16) and 0xFF) - ((cOut ushr 16) and 0xFF)
                    gSum += ((cIn ushr 8) and 0xFF) - ((cOut ushr 8) and 0xFF)
                    bSum += (cIn and 0xFF) - (cOut and 0xFF)
                }
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }
}
