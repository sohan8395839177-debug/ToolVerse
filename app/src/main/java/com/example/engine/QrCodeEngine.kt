package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import kotlin.math.abs

object QrCodeEngine {
    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataBytes: Int,
        val ecBytesPerBlock: Int,
        val blocks: Int,
        val alignmentCenters: IntArray
    )

    private val specs = listOf(
        VersionSpec(1, 21, 16, 10, 1, intArrayOf()),
        VersionSpec(2, 25, 28, 16, 1, intArrayOf(6, 18)),
        VersionSpec(3, 29, 44, 26, 1, intArrayOf(6, 22)),
        VersionSpec(4, 33, 64, 18, 2, intArrayOf(6, 26)),
        VersionSpec(5, 37, 86, 24, 2, intArrayOf(6, 30)),
        VersionSpec(6, 41, 108, 16, 4, intArrayOf(6, 34))
    )

    fun maxUtf8Bytes(): Int = 106

    fun generateBitmap(
        content: String,
        pixelSize: Int = 720,
        fgColor: Int = "#121526".toColorInt(),
        bgColor: Int = Color.WHITE,
        quietZone: Int = 4
    ): Result<Bitmap> {
        val bytes = content.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) return Result.failure(IllegalArgumentException("Enter text or a URL to encode."))
        val spec = specs.firstOrNull { bytes.size + 2 <= it.dataBytes }
            ?: return Result.failure(IllegalArgumentException("Text exceeds ${maxUtf8Bytes()} bytes for on-device QR mode."))
        return try {
            val matrix = encodeMatrix(bytes, spec)
            val totalModules = spec.size + quietZone * 2
            val scale = (pixelSize / totalModules).coerceAtLeast(2)
            val dim = totalModules * scale
            val bmp = createBitmap(dim, dim)
            val pixels = IntArray(dim * dim) { bgColor }
            for (r in 0 until spec.size) {
                for (c in 0 until spec.size) {
                    if (matrix[r][c]) {
                        val baseY = (r + quietZone) * scale
                        val baseX = (c + quietZone) * scale
                        for (dy in 0 until scale) {
                            val rowOffset = (baseY + dy) * dim + baseX
                            for (dx in 0 until scale) pixels[rowOffset + dx] = fgColor
                        }
                    }
                }
            }
            bmp.setPixels(pixels, 0, dim, 0, 0, dim, dim)
            Result.success(bmp)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun encodeMatrix(payload: ByteArray, spec: VersionSpec): Array<BooleanArray> {
        val bits = BitBuffer()
        bits.append(0b0100, 4)
        bits.append(payload.size, 8)
        for (b in payload) bits.append(b.toInt() and 0xFF, 8)
        val capacityBits = spec.dataBytes * 8
        bits.append(0, minOf(4, capacityBits - bits.length))
        while (bits.length % 8 != 0) bits.append(0, 1)
        var padIndex = 0
        while (bits.length < capacityBits) {
            bits.append(if (padIndex % 2 == 0) 0xEC else 0x11, 8)
            padIndex++
        }
        val dataBytes = bits.toByteArray()
        val blockSize = spec.dataBytes / spec.blocks
        val dataBlocks = Array(spec.blocks) { i -> dataBytes.copyOfRange(i * blockSize, (i + 1) * blockSize) }
        val gen = rsGenerator(spec.ecBytesPerBlock)
        val ecBlocks = Array(spec.blocks) { i -> rsRemainder(dataBlocks[i], gen) }
        val interleaved = mutableListOf<Int>()
        for (i in 0 until blockSize) for (b in 0 until spec.blocks) interleaved.add(dataBlocks[b][i].toInt() and 0xFF)
        for (i in 0 until spec.ecBytesPerBlock) for (b in 0 until spec.blocks) interleaved.add(ecBlocks[b][i].toInt() and 0xFF)

        val size = spec.size
        val modules = Array(size) { BooleanArray(size) }
        val isFunc = Array(size) { BooleanArray(size) }
        fun setFunc(r: Int, c: Int, v: Boolean) {
            if (r in 0 until size && c in 0 until size) { modules[r][c] = v; isFunc[r][c] = true }
        }
        fun drawFinder(top: Int, left: Int) {
            for (dr in -1..7) for (dc in -1..7) {
                val r = top + dr; val c = left + dc
                if (r !in 0 until size || c !in 0 until size) continue
                val inBox = dr in 0..6 && dc in 0..6
                setFunc(r, c, inBox && (dr == 0 || dr == 6 || dc == 0 || dc == 6 || (dr in 2..4 && dc in 2..4)))
            }
        }
        drawFinder(0, 0); drawFinder(0, size - 7); drawFinder(size - 7, 0)
        for (i in 8 until size - 8) { setFunc(6, i, i % 2 == 0); setFunc(i, 6, i % 2 == 0) }
        for (cy in spec.alignmentCenters) for (cx in spec.alignmentCenters) {
            if ((cy == 6 && cx == 6) || (cy == 6 && cx == size - 7) || (cy == size - 7 && cx == 6)) continue
            for (dr in -2..2) for (dc in -2..2) setFunc(cy + dr, cx + dc, maxOf(abs(dr), abs(dc)) != 1)
        }
        setFunc(size - 8, 8, true)
        for (i in 0..8) { if (!isFunc[8][i]) setFunc(8, i, false); if (!isFunc[i][8]) setFunc(i, 8, false) }
        for (i in size - 8 until size) { if (!isFunc[8][i]) setFunc(8, i, false); if (!isFunc[i][8]) setFunc(i, 8, false) }

        val allBits = BitBuffer()
        for (cw in interleaved) allBits.append(cw, 8)
        var bitIdx = 0; var upward = true; var col = size - 1
        while (col > 0) {
            if (col == 6) col--
            val rows = if (upward) (size - 1 downTo 0) else (0 until size)
            for (row in rows) for (dc in 0..1) {
                val c = col - dc
                if (!isFunc[row][c]) modules[row][c] = if (bitIdx < allBits.length) allBits.getBit(bitIdx++) else false
            }
            col -= 2; upward = !upward
        }

        var bestPenalty = Int.MAX_VALUE
        var bestMatrix = modules
        for (mask in 0..7) {
            val cand = Array(size) { r -> modules[r].clone() }
            for (r in 0 until size) for (c in 0 until size) {
                if (!isFunc[r][c] && maskBit(mask, r, c)) cand[r][c] = !cand[r][c]
            }
            applyFormatBits(cand, mask, size)
            val p = penaltyScore(cand, size)
            if (p < bestPenalty) { bestPenalty = p; bestMatrix = cand }
        }
        return bestMatrix
    }

    private fun maskBit(mask: Int, r: Int, c: Int): Boolean = when (mask) {
        0 -> (r + c) % 2 == 0; 1 -> r % 2 == 0; 2 -> c % 3 == 0; 3 -> (r + c) % 3 == 0
        4 -> ((r / 2) + (c / 3)) % 2 == 0; 5 -> (r * c) % 2 + (r * c) % 3 == 0
        6 -> ((r * c) % 2 + (r * c) % 3) % 2 == 0; 7 -> ((r + c) % 2 + (r * c) % 3) % 2 == 0
        else -> false
    }

    private fun applyFormatBits(m: Array<BooleanArray>, mask: Int, size: Int) {
        val data = mask
        var rem = data shl 10
        for (i in 4 downTo 0) if (((rem shr (i + 10)) and 1) != 0) rem = rem xor (0x537 shl i)
        val bits = ((data shl 10) or rem) xor 0x5412
        fun bit(i: Int) = ((bits shr i) and 1) != 0
        for (i in 0..5) m[i][8] = bit(i)
        m[7][8] = bit(6); m[8][8] = bit(7); m[8][7] = bit(8)
        for (i in 9..14) m[8][14 - i] = bit(i)
        for (i in 0..7) m[8][size - 1 - i] = bit(i)
        for (i in 8..14) m[size - 15 + i][8] = bit(i)
        m[size - 8][8] = true
    }

    private fun penaltyScore(m: Array<BooleanArray>, size: Int): Int {
        var score = 0
        for (r in 0 until size) {
            var run = 1
            for (c in 1 until size) { if (m[r][c] == m[r][c - 1]) run++ else { if (run >= 5) score += 3 + (run - 5); run = 1 } }
            if (run >= 5) score += 3 + (run - 5)
        }
        for (c in 0 until size) {
            var run = 1
            for (r in 1 until size) { if (m[r][c] == m[r - 1][c]) run++ else { if (run >= 5) score += 3 + (run - 5); run = 1 } }
            if (run >= 5) score += 3 + (run - 5)
        }
        for (r in 0 until size - 1) for (c in 0 until size - 1) {
            val v = m[r][c]
            if (m[r][c + 1] == v && m[r + 1][c] == v && m[r + 1][c + 1] == v) score += 3
        }
        return score
    }

    private fun gfMul(a: Int, b: Int): Int {
        var x = a; var y = b; var res = 0
        while (y > 0) { if ((y and 1) != 0) res = res xor x; x = x shl 1; if ((x and 0x100) != 0) x = x xor 0x11D; y = y shr 1 }
        return res
    }

    private fun rsGenerator(degree: Int): IntArray {
        var poly = intArrayOf(1); var root = 1
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            for (j in poly.indices) { next[j] = next[j] xor poly[j]; next[j + 1] = next[j + 1] xor gfMul(poly[j], root) }
            poly = next; root = gfMul(root, 2)
        }
        return poly
    }

    private fun rsRemainder(data: ByteArray, generator: IntArray): ByteArray {
        val rem = IntArray(generator.size - 1)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor rem[0]
            System.arraycopy(rem, 1, rem, 0, rem.size - 1)
            rem[rem.size - 1] = 0
            for (i in rem.indices) rem[i] = rem[i] xor gfMul(generator[i + 1], factor)
        }
        return ByteArray(rem.size) { rem[it].toByte() }
    }

    private class BitBuffer {
        private val bits = ArrayList<Boolean>()
        val length: Int get() = bits.size
        fun append(value: Int, count: Int) { for (i in count - 1 downTo 0) bits.add(((value shr i) and 1) != 0) }
        fun getBit(index: Int): Boolean = bits[index]
        fun toByteArray(): ByteArray {
            val out = ByteArray((bits.size + 7) / 8)
            for (i in bits.indices) if (bits[i]) out[i / 8] = (out[i / 8].toInt() or (1 shl (7 - (i % 8)))).toByte()
            return out
        }
    }
}
