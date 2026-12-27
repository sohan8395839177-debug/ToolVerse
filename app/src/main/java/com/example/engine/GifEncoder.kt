package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.scale
import java.io.OutputStream

/**
 * Pure-Kotlin Animated GIF89a encoder with a 256-entry web-safe color table (6×6×6 RGB cube +
 * 40 grayscale shades) and full LZW compression. Produces looping GIFs readable everywhere.
 */
object GifEncoder {

    fun encodeAnimatedGif(frames: List<Bitmap>, delayCs: Int, output: OutputStream) {
        require(frames.isNotEmpty()) { "At least one frame is required to build a GIF." }
        val w = frames[0].width
        val h = frames[0].height

        val palette = ByteArray(256 * 3)
        var pIdx = 0
        for (r in 0..5) for (g in 0..5) for (b in 0..5) {
            palette[pIdx++] = (r * 51).toByte()
            palette[pIdx++] = (g * 51).toByte()
            palette[pIdx++] = (b * 51).toByte()
        }
        for (i in 0 until 40) {
            val v = (i * 255 / 39).toByte()
            palette[pIdx++] = v; palette[pIdx++] = v; palette[pIdx++] = v
        }

        // GIF89a header + Logical Screen Descriptor (Global Color Table, 256 colors)
        output.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(output, w)
        writeShort(output, h)
        output.write(0xF7) // GCT flag=1, color res=7, sort=0, size=7 (256 entries)
        output.write(0)    // background color index
        output.write(0)    // pixel aspect ratio
        output.write(palette)

        // NETSCAPE2.0 looping application extension (infinite loop)
        output.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
        output.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        output.write(byteArrayOf(0x03, 0x01, 0x00, 0x00, 0x00))

        val pixels = IntArray(w * h)
        val indexed = ByteArray(w * h)

        for (rawFrame in frames) {
            val frame = if (rawFrame.width != w || rawFrame.height != h) {
                rawFrame.scale(w, h)
            } else rawFrame
            frame.getPixels(pixels, 0, w, 0, 0, w, h)
            for (i in pixels.indices) {
                val c = pixels[i]
                val r = Color.red(c)
                val g = Color.green(c)
                val b = Color.blue(c)
                val ri = (r + 25) / 51
                val gi = (g + 25) / 51
                val bi = (b + 25) / 51
                indexed[i] = (ri * 36 + gi * 6 + bi).toByte()
            }
            if (frame !== rawFrame) frame.recycle()

            // Graphic Control Extension
            output.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04, 0x04))
            writeShort(output, delayCs.coerceIn(2, 500))
            output.write(byteArrayOf(0x00, 0x00))

            // Image Descriptor
            output.write(0x2C)
            writeShort(output, 0)
            writeShort(output, 0)
            writeShort(output, w)
            writeShort(output, h)
            output.write(0x00)

            // LZW-encoded image data (min code size = 8)
            encodeLzw(output, indexed, 8)
        }
        output.write(0x3B) // Trailer
    }

    private fun writeShort(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }

    private fun encodeLzw(out: OutputStream, pixels: ByteArray, initCodeSize: Int) {
        out.write(initCodeSize)
        val clearCode = 1 shl initCodeSize
        val eofCode = clearCode + 1
        var codeSize = initCodeSize + 1
        var nextCode = eofCode + 1
        val maxTableSize = 4096

        val dict = HashMap<Int, Int>(4096)
        val subBlock = ByteArray(255)
        var blockLen = 0
        var bitBuf = 0
        var bitCount = 0

        fun flushBlock() {
            if (blockLen > 0) {
                out.write(blockLen)
                out.write(subBlock, 0, blockLen)
                blockLen = 0
            }
        }

        fun emit(code: Int) {
            bitBuf = bitBuf or (code shl bitCount)
            bitCount += codeSize
            while (bitCount >= 8) {
                subBlock[blockLen++] = (bitBuf and 0xFF).toByte()
                bitBuf = bitBuf ushr 8
                bitCount -= 8
                if (blockLen == 255) flushBlock()
            }
        }

        emit(clearCode)
        var prefix = pixels[0].toInt() and 0xFF
        for (i in 1 until pixels.size) {
            val k = pixels[i].toInt() and 0xFF
            val key = (prefix shl 8) or k
            val match = dict[key]
            if (match != null) {
                prefix = match
            } else {
                emit(prefix)
                if (nextCode < maxTableSize) {
                    dict[key] = nextCode++
                    if (nextCode > (1 shl codeSize) && codeSize < 12) codeSize++
                } else {
                    emit(clearCode)
                    dict.clear()
                    codeSize = initCodeSize + 1
                    nextCode = eofCode + 1
                }
                prefix = k
            }
        }
        emit(prefix)
        emit(eofCode)
        if (bitCount > 0) {
            subBlock[blockLen++] = (bitBuf and 0xFF).toByte()
        }
        flushBlock()
        out.write(0) // Block terminator
    }
}
