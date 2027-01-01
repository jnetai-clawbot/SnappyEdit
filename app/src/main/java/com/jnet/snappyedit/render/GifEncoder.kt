package com.jnet.snappyedit.render

import android.graphics.Bitmap
import java.io.OutputStream
import java.util.PriorityQueue
import kotlin.math.roundToInt

/**
 * Dependency-free animated GIF89a encoder with a per-frame adaptive 256 colour palette built by
 * median-cut quantisation and LZW compression. No native libraries are required.
 *
 * Each frame gets its own local colour table computed from that frame's actual pixels, which
 * keeps exported colours close to the 24-bit on-screen preview instead of the old fixed web-safe
 * palette (which produced a posterised/cartoon look).
 */
class GifEncoder(
    private val out: OutputStream,
    private val width: Int,
    private val height: Int,
    loop: Boolean = true
) {
    private val globalPalette = IntArray(256)
    private val framePalette = IntArray(256)
    private var framePaletteCount = 0
    private val blockWriter = BlockWriter(out)
    private var bitBuffer = 0
    private var bitCount = 0
    private var codeSize = 9
    private var nextCode = 258
    private val dictionary = HashMap<Int, Int>()

    // RGB555 histogram buffers reused between frames to limit allocations.
    private val counts = IntArray(32768)
    private val sumR = IntArray(32768)
    private val sumG = IntArray(32768)
    private val sumB = IntArray(32768)
    private val nearestCache = IntArray(32768)

    private data class ColorEntry(val color: Int, val count: Int)

    private class Box(
        val start: Int,
        val end: Int
    ) {
        var minR = 256
        var maxR = -1
        var minG = 256
        var maxG = -1
        var minB = 256
        var maxB = -1
        var totalCount = 0L

        val maxRange: Int get() = maxOf(maxR - minR, maxG - minG, maxB - minB)
        val splitChannel: Int
            get() {
                val rr = maxR - minR
                val gr = maxG - minG
                val br = maxB - minB
                return when {
                    rr >= gr && rr >= br -> 0
                    gr >= br -> 1
                    else -> 2
                }
            }
    }

    init {
        require(width > 0 && height > 0) { "GIF dimensions must be positive" }
        buildGlobalPalette()
        writeHeader(loop)
    }

    private fun buildGlobalPalette() {
        // Global colour table is required by the header but frames use their own local palettes.
        val levels = intArrayOf(0, 51, 102, 153, 204, 255)
        var index = 0
        for (r in levels) {
            for (g in levels) {
                for (b in levels) {
                    globalPalette[index++] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }
        for (i in 0 until 40) {
            val gray = i * 255 / 39
            globalPalette[216 + i] = (0xFF shl 24) or (gray shl 16) or (gray shl 8) or gray
        }
    }

    private fun writeHeader(loop: Boolean) {
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(out, width)
        writeShort(out, height)
        out.write(0xF7) // global colour table, 256 entries, 8-bit colour resolution
        out.write(0) // background colour index
        out.write(0) // pixel aspect ratio
        for (color in globalPalette) {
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

    /**
     * Median-cut quantisation of the frame's pixels to at most 256 colours. Returns one palette
     * index per pixel (as bytes) and fills [framePalette] with ARGB colours.
     */
    private fun quantizeToIndices(pixels: IntArray): ByteArray {
        counts.fill(0)
        sumR.fill(0)
        sumG.fill(0)
        sumB.fill(0)
        for (p in pixels) {
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val bucket = ((r ushr 3) shl 10) or ((g ushr 3) shl 5) or (b ushr 3)
            counts[bucket]++
            sumR[bucket] += r
            sumG[bucket] += g
            sumB[bucket] += b
        }
        val entries = ArrayList<ColorEntry>(512)
        for (bucket in 0 until 32768) {
            val c = counts[bucket]
            if (c > 0) {
                val r = sumR[bucket] / c
                val g = sumG[bucket] / c
                val b = sumB[bucket] / c
                entries.add(ColorEntry((0xFF shl 24) or (r shl 16) or (g shl 8) or b, c))
            }
        }
        if (entries.isEmpty()) {
            framePalette[0] = 0xFF000000.toInt()
            framePaletteCount = 1
            return ByteArray(pixels.size)
        }
        if (entries.size <= 256) {
            framePaletteCount = entries.size
            for (i in entries.indices) framePalette[i] = entries[i].color
        } else {
            val boxes = ArrayList<Box>(256)
            boxes.add(makeBox(entries, 0, entries.size))
            while (boxes.size < 256) {
                var bestIndex = -1
                var bestRange = 0
                for (i in boxes.indices) {
                    val box = boxes[i]
                    if (box.end - box.start > 1 && box.maxRange > bestRange) {
                        bestRange = box.maxRange
                        bestIndex = i
                    }
                }
                if (bestIndex < 0) break
                val box = boxes.removeAt(bestIndex)
                val channel = box.splitChannel
                val comparator = when (channel) {
                    0 -> Comparator<ColorEntry> { a, b -> compareChannel(a, b, 16) }
                    1 -> Comparator<ColorEntry> { a, b -> compareChannel(a, b, 8) }
                    else -> Comparator<ColorEntry> { a, b -> compareChannel(a, b, 0) }
                }
                entries.subList(box.start, box.end).sortWith(comparator)
                val total = box.totalCount
                val half = total / 2
                var cumulative = 0L
                var split = box.start + 1
                for (i in box.start until box.end - 1) {
                    cumulative += entries[i].count
                    if (cumulative >= half) {
                        split = i + 1
                        break
                    }
                }
                split = split.coerceIn(box.start + 1, box.end - 1)
                boxes.add(makeBox(entries, box.start, split))
                boxes.add(makeBox(entries, split, box.end))
            }
            framePaletteCount = boxes.size.coerceAtLeast(1)
            for (i in boxes.indices) {
                val box = boxes[i]
                var rSum = 0L
                var gSum = 0L
                var bSum = 0L
                var cSum = 0L
                for (j in box.start until box.end) {
                    val e = entries[j]
                    val c = e.count.toLong()
                    rSum += ((e.color ushr 16) and 0xFF) * c
                    gSum += ((e.color ushr 8) and 0xFF) * c
                    bSum += (e.color and 0xFF) * c
                    cSum += c
                }
                if (cSum <= 0L) cSum = 1L
                val r = (rSum / cSum).toInt().coerceIn(0, 255)
                val g = (gSum / cSum).toInt().coerceIn(0, 255)
                val b = (bSum / cSum).toInt().coerceIn(0, 255)
                framePalette[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        for (i in framePaletteCount until 256) {
            framePalette[i] = framePalette[framePaletteCount - 1]
        }

        nearestCache.fill(-1)
        val indices = ByteArray(pixels.size)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val bucket = ((r ushr 3) shl 10) or ((g ushr 3) shl 5) or (b ushr 3)
            var paletteIndex = nearestCache[bucket]
            if (paletteIndex < 0) {
                paletteIndex = findNearest(r, g, b)
                nearestCache[bucket] = paletteIndex
            }
            indices[i] = paletteIndex.toByte()
        }
        return indices
    }

    private fun compareChannel(a: ColorEntry, b: ColorEntry, shift: Int): Int {
        val av = (a.color ushr shift) and 0xFF
        val bv = (b.color ushr shift) and 0xFF
        return av.compareTo(bv)
    }

    private fun makeBox(entries: ArrayList<ColorEntry>, start: Int, end: Int): Box {
        val box = Box(start, end)
        for (i in start until end) {
            val e = entries[i]
            val r = (e.color ushr 16) and 0xFF
            val g = (e.color ushr 8) and 0xFF
            val b = e.color and 0xFF
            if (r < box.minR) box.minR = r
            if (r > box.maxR) box.maxR = r
            if (g < box.minG) box.minG = g
            if (g > box.maxG) box.maxG = g
            if (b < box.minB) box.minB = b
            if (b > box.maxB) box.maxB = b
            box.totalCount += e.count
        }
        return box
    }

    private fun findNearest(r: Int, g: Int, b: Int): Int {
        var best = 0
        var bestDist = Long.MAX_VALUE
        for (i in 0 until framePaletteCount) {
            val c = framePalette[i]
            val dr = r - ((c ushr 16) and 0xFF)
            val dg = g - ((c ushr 8) and 0xFF)
            val db = b - (c and 0xFF)
            val dist = (dr * dr + dg * dg + db * db).toLong()
            if (dist < bestDist) {
                bestDist = dist
                best = i
                if (dist == 0L) break
            }
        }
        return best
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
            for (i in pixels.indices) {
                val p = pixels[i]
                val a = (p ushr 24) and 0xFF
                if (a < 255) {
                    val r = (((p ushr 16) and 0xFF) * a / 255)
                    val g = (((p ushr 8) and 0xFF) * a / 255)
                    val b = ((p and 0xFF) * a / 255)
                    pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                } else {
                    pixels[i] = p
                }
            }
            val indices = quantizeToIndices(pixels)
            writeGraphicControl(delayMs)
            out.write(0x2C)
            writeShort(out, 0)
            writeShort(out, 0)
            writeShort(out, width)
            writeShort(out, height)
            out.write(0x87) // local colour table, 256 entries, not interlaced
            for (i in 0 until 256) {
                val color = framePalette[i]
                out.write((color ushr 16) and 0xFF)
                out.write((color ushr 8) and 0xFF)
                out.write(color and 0xFF)
            }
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
                    if (nextCode > (1 shl codeSize) && codeSize < 12) {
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
