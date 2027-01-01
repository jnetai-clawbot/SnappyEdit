package com.jnet.snappyedit.render

import android.graphics.Bitmap
import java.io.OutputStream
import kotlin.math.roundToInt

/**
 * Dependency-free animated GIF89a encoder with a fixed 256 colour palette (216 colour web cube +
 * 40 greys) and LZW compression. No native libraries are required.
 */
class GifEncoder(
    private val out: OutputStream,
    private val width: Int,
    private val height: Int,
    loop: Boolean = true
) {
    private val palette = IntArray(256)
    private val blockWriter = BlockWriter(out)
    private var bitBuffer = 0
    private var bitCount = 0
    private var codeSize = 9
    private var nextCode = 258
    private val dictionary = HashMap<Int, Int>()

    init {
        require(width > 0 && height > 0) { "GIF dimensions must be positive" }
        buildPalette()
        writeHeader(loop)
    }

    private fun buildPalette() {
        // 6 x 6 x 6 colour cube = 216 entries
        val levels = intArrayOf(0, 51, 102, 153, 204, 255)
        var index = 0
        for (r in levels) {
            for (g in levels) {
                for (b in levels) {
                    palette[index++] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }
        // 40 greys = 256 entries total
        for (i in 0 until 40) {
            val gray = (i * 255 / 39)
            palette[216 + i] = (0xFF shl 24) or (gray shl 16) or (gray shl 8) or gray
        }
    }

    private fun writeHeader(loop: Boolean) {
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(out, width)
        writeShort(out, height)
        out.write(0xF7) // global colour table, 256 entries, 8-bit colour resolution
        out.write(0) // background colour index
        out.write(0) // pixel aspect ratio
        for (color in palette) {
            out.write((color ushr 16) and 0xFF)
            out.write((color ushr 8) and 0xFF)
            out.write(color and 0xFF)
        }
        if (loop) {
            out.write(0x21)
            out.write(0xFF)
            out.write(0x0B)
            out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
            out.write(0x03)
            out.write(0x01)
            writeShort(out, 0) // 0 = loop forever
            out.write(0x00)
        }
    }

    private fun writeShort(stream: OutputStream, value: Int) {
        stream.write(value and 0xFF)
        stream.write((value ushr 8) and 0xFF)
    }

    private fun mapColor(r: Int, g: Int, b: Int): Int {
        val mx = maxOf(r, g, b)
        val mn = minOf(r, g, b)
        if (mx - mn < 20) {
            val grayIndex = ((mx * 39 + 127) / 255).coerceIn(0, 39)
            return 216 + grayIndex
        }
        val ri = ((r * 5 + 127) / 255).coerceIn(0, 5)
        val gi = ((g * 5 + 127) / 255).coerceIn(0, 5)
        val bi = ((b * 5 + 127) / 255).coerceIn(0, 5)
        return ri * 36 + gi * 6 + bi
    }

    fun addFrame(frame: Bitmap, delayMs: Int): Unit {
        val bitmap = if (frame.width == width && frame.height == height) {
            frame
        } else {
            Bitmap.createScaledBitmap(frame, width, height, true)
        }
        try {
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val indices = ByteArray(width * height)
            for (i in pixels.indices) {
                val p = pixels[i]
                val a = (p ushr 24) and 0xFF
                var r = (p ushr 16) and 0xFF
                var g = (p ushr 8) and 0xFF
                var b = p and 0xFF
                if (a < 255) {
                    // composite over black so transparency does not become a random palette colour
                    r = r * a / 255
                    g = g * a / 255
                    b = b * a / 255
                }
                indices[i] = mapColor(r, g, b).toByte()
            }
            writeGraphicControl(delayMs)
            out.write(0x2C)
            writeShort(out, 0)
            writeShort(out, 0)
            writeShort(out, width)
            writeShort(out, height)
            out.write(0x00) // no local colour table, not interlaced
            out.write(0x08) // LZW minimum code size for 256 colour palette
            blockWriter.reset()
            compressLzw(indices)
            blockWriter.finishBlock()
            out.write(0x00) // block terminator
        } finally {
            if (bitmap !== frame) bitmap.recycle()
        }
    }

    private fun writeGraphicControl(delayMs: Int) {
        val delayCs = (delayMs / 10f).roundToInt().coerceAtLeast(1)
        out.write(0x21)
        out.write(0xF9)
        out.write(0x04)
        out.write(0x04) // disposal method 1 (do not dispose), no transparency
        writeShort(out, delayCs)
        out.write(0x00)
        out.write(0x00)
    }

    private fun resetDictionary() {
        dictionary.clear()
        codeSize = 9
        nextCode = 258
    }

    private fun compressLzw(data: ByteArray) {
        resetDictionary()
        bitBuffer = 0
        bitCount = 0
        writeCode(256)
        if (data.isEmpty()) {
            writeCode(257)
            flushBits()
            return
        }
        var prefix = data[0].toInt() and 0xFF
        for (i in 1 until data.size) {
            val c = data[i].toInt() and 0xFF
            val key = (prefix shl 8) or c
            val existing = dictionary[key]
            if (existing != null) {
                prefix = existing
            } else {
                writeCode(prefix)
                if (nextCode < 4096) {
                    dictionary[key] = nextCode
                    nextCode++
                    if (nextCode == (1 shl codeSize) && codeSize < 12) {
                        codeSize++
                    }
                } else {
                    writeCode(256)
                    resetDictionary()
                }
                prefix = c
            }
        }
        writeCode(prefix)
        writeCode(257)
        flushBits()
    }

    private fun writeCode(code: Int) {
        bitBuffer = bitBuffer or (code shl bitCount)
        bitCount += codeSize
        while (bitCount >= 8) {
            blockWriter.writeByte(bitBuffer and 0xFF)
            bitBuffer = bitBuffer ushr 8
            bitCount -= 8
        }
    }

    private fun flushBits() {
        if (bitCount > 0) {
            blockWriter.writeByte(bitBuffer and 0xFF)
            bitBuffer = 0
            bitCount = 0
        }
    }

    fun finish() {
        out.write(0x3B)
        out.flush()
    }

    private class BlockWriter(private val out: OutputStream) {
        private val buffer = ByteArray(255)
        private var length = 0

        fun reset() {
            length = 0
        }

        fun writeByte(value: Int) {
            buffer[length++] = (value and 0xFF).toByte()
            if (length == 255) {
                finishBlock()
            }
        }

        fun finishBlock() {
            if (length > 0) {
                out.write(length)
                out.write(buffer, 0, length)
                length = 0
            }
        }
    }
}
