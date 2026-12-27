package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.sqrt

object ImageProEngine {

    /**
     * Removes uniform or edge-connected background pixels using corner color sampling,
     * BFS edge flood-fill, Euclidean RGB tolerance, and soft alpha feathering.
     */
    fun removeBackground(
        source: Bitmap,
        tolerance: Float = 42f,
        globalChromaKey: Boolean = false
    ): ProcessedImageResult {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        // Average the 4 corner pixels as background reference color
        val corners = intArrayOf(
            pixels[0],
            pixels[w - 1],
            pixels[(h - 1) * w],
            pixels[(h - 1) * w + (w - 1)]
        )
        val refR = corners.map { Color.red(it) }.average()
        val refG = corners.map { Color.green(it) }.average()
        val refB = corners.map { Color.blue(it) }.average()

        fun colorDist(c: Int): Double {
            val dr = Color.red(c) - refR
            val dg = Color.green(c) - refG
            val db = Color.blue(c) - refB
            return sqrt(dr * dr + dg * dg + db * db)
        }

        val tol = tolerance.toDouble().coerceIn(8.0, 180.0)
        val feather = tol * 0.35

        if (globalChromaKey) {
            for (i in pixels.indices) {
                val c = pixels[i]
                val d = colorDist(c)
                if (d <= tol) {
                    pixels[i] = Color.argb(0, Color.red(c), Color.green(c), Color.blue(c))
                } else if (d < tol + feather) {
                    val alpha = (((d - tol) / feather) * 255.0).toInt().coerceIn(0, 255)
                    pixels[i] = Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c))
                }
            }
        } else {
            val visited = BooleanArray(w * h)
            val queue = ArrayDeque<Int>()
            fun tryPush(x: Int, y: Int) {
                if (x < 0 || y < 0 || x >= w || y >= h) return
                val idx = y * w + x
                if (visited[idx]) return
                visited[idx] = true
                if (colorDist(pixels[idx]) <= tol + feather) {
                    queue.add(idx)
                }
            }
            for (x in 0 until w) { tryPush(x, 0); tryPush(x, h - 1) }
            for (y in 0 until h) { tryPush(0, y); tryPush(w - 1, y) }

            while (queue.isNotEmpty()) {
                val idx = queue.removeFirst()
                val c = pixels[idx]
                val d = colorDist(c)
                if (d <= tol) {
                    pixels[idx] = Color.argb(0, Color.red(c), Color.green(c), Color.blue(c))
                    val x = idx % w
                    val y = idx / w
                    tryPush(x + 1, y); tryPush(x - 1, y); tryPush(x, y + 1); tryPush(x, y - 1)
                } else {
                    val alpha = (((d - tol) / feather) * Color.alpha(c)).toInt().coerceIn(0, 255)
                    pixels[idx] = Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c))
                }
            }
        }

        val out = createBitmap(w, h)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        val bos = ByteArrayOutputStream()
        out.compress(Bitmap.CompressFormat.PNG, 100, bos)
        return ProcessedImageResult(out, bos.toByteArray(), w, h, "PNG")
    }

    /**
     * Progressive 2x/4x upscaler with unsharp-mask clarity sharpening (capped safely at 4096 px).
     */
    fun upscaleImage(source: Bitmap, factor: Int = 2, sharpenAmount: Float = 0.55f): ProcessedImageResult {
        val safeFactor = if (factor >= 4) 4 else 2
        val maxSide = 3072
        val rawW = source.width * safeFactor
        val rawH = source.height * safeFactor
        val clampScale = minOf(1f, maxSide.toFloat() / maxOf(rawW, rawH).coerceAtLeast(1))
        val targetW = (rawW * clampScale).toInt().coerceAtLeast(16)
        val targetH = (rawH * clampScale).toInt().coerceAtLeast(16)

        // Two-stage scaling produces noticeably smoother edges than a single jump
        val midW = ((source.width + targetW) / 2).coerceAtLeast(source.width)
        val midH = ((source.height + targetH) / 2).coerceAtLeast(source.height)
        val mid = source.scale(midW, midH)
        val up = mid.scale(targetW, targetH)
        if (mid !== source && mid !== up) mid.recycle()

        val resultBmp = if (sharpenAmount > 0.05f && targetW * targetH <= 4_200_000) {
            applyUnsharpSharpen(up, sharpenAmount.coerceIn(0f, 1.2f)).also {
                if (it !== up && up !== source) up.recycle()
            }
        } else up

        val bos = ByteArrayOutputStream()
        resultBmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
        return ProcessedImageResult(resultBmp, bos.toByteArray(), resultBmp.width, resultBmp.height, "PNG")
    }

    private fun applyUnsharpSharpen(src: Bitmap, amount: Float): Bitmap {
        val w = src.width
        val h = src.height
        val inp = IntArray(w * h)
        val out = IntArray(w * h)
        src.getPixels(inp, 0, w, 0, 0, w, h)
        System.arraycopy(inp, 0, out, 0, inp.size)

        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                val c = inp[i]
                val t = inp[i - w]; val b = inp[i + w]; val l = inp[i - 1]; val r = inp[i + 1]
                val rr = Color.red(c)
                val gg = Color.green(c)
                val bb = Color.blue(c)
                val lapR = rr * 4 - Color.red(t) - Color.red(b) - Color.red(l) - Color.red(r)
                val lapG = gg * 4 - Color.green(t) - Color.green(b) - Color.green(l) - Color.green(r)
                val lapB = bb * 4 - Color.blue(t) - Color.blue(b) - Color.blue(l) - Color.blue(r)
                val nr = (rr + (lapR * amount * 0.25f).toInt()).coerceIn(0, 255)
                val ng = (gg + (lapG * amount * 0.25f).toInt()).coerceIn(0, 255)
                val nb = (bb + (lapB * amount * 0.25f).toInt()).coerceIn(0, 255)
                out[i] = Color.argb(Color.alpha(c), nr, ng, nb)
            }
        }
        return createBitmap(w, h).apply {
            setPixels(out, 0, w, 0, 0, w, h)
        }
    }
}
