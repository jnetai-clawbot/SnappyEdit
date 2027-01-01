package com.jnet.snappyedit.render

import android.graphics.Bitmap
import com.jnet.snappyedit.model.HealSpot
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min

/**
 * Touch-up / blemish remover.
 *
 * Each [HealSpot] (normalised centre and radius relative to the shorter image side) is healed by
 * cloning texture from the ring around the spot towards its centre (mirrored across the circular
 * boundary): a pixel at distance d from the centre samples the source image at distance 2R - d in
 * the same direction, which keeps surrounding texture and is feathered at the spot boundary so
 * there is no hard seam. Pixels are sampled bilinearly.
 */
object HealProcessor {

    private fun channel(p: Int, shift: Int): Int = (p ushr shift) and 0xFF

    fun apply(src: Bitmap, spots: List<HealSpot>): Bitmap {
        if (spots.isEmpty()) return src
        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0) return src
        val source = IntArray(w * h)
        src.getPixels(source, 0, w, 0, 0, w, h)
        val working = source.copyOf()
        val minDim = min(w, h).toFloat().coerceAtLeast(1f)

        for (spot in spots) {
            val radius = spot.radius.coerceIn(0.002f, 0.25f) * minDim
            if (radius < 1.5f) continue
            val cx = spot.x.coerceIn(0f, 1f) * w
            val cy = spot.y.coerceIn(0f, 1f) * h
            val x0 = (cx - radius).toInt().coerceAtLeast(0)
            val x1 = (cx + radius).toInt().coerceAtMost(w - 1)
            val y0 = (cy - radius).toInt().coerceAtLeast(0)
            val y1 = (cy + radius).toInt().coerceAtMost(h - 1)
            val featherStart = radius * 0.72f
            for (y in y0..y1) {
                for (x in x0..x1) {
                    val dx = x + 0.5f - cx
                    val dy = y + 0.5f - cy
                    val d = hypot(dx, dy)
                    if (d > radius) continue
                    val feather = 1f - smoothstep(featherStart, radius, d)
                    if (feather <= 0.001f) continue
                    val sampleR: Float
                    val sampleG: Float
                    val sampleB: Float
                    if (d < 0.5f) {
                        // centre pixel: average four samples on the surrounding ring
                        var sr = 0f
                        var sg = 0f
                        var sb = 0f
                        val dist = radius + 2f
                        for (k in 0 until 4) {
                            val angle = Math.toRadians((k * 90 + 45).toDouble())
                            val sx = cx + (Math.cos(angle) * dist).toFloat()
                            val sy = cy + (Math.sin(angle) * dist).toFloat()
                            val sampled = sampleBilinear(source, w, h, sx, sy)
                            sr += sampled[0]
                            sg += sampled[1]
                            sb += sampled[2]
                        }
                        sampleR = sr / 4f
                        sampleG = sg / 4f
                        sampleB = sb / 4f
                    } else {
                        val ux = dx / d
                        val uy = dy / d
                        val srcDist = 2f * radius - d
                        val sx = cx + ux * srcDist
                        val sy = cy + uy * srcDist
                        val sampled = sampleBilinear(source, w, h, sx, sy)
                        sampleR = sampled[0]
                        sampleG = sampled[1]
                        sampleB = sampled[2]
                    }
                    val index = y * w + x
                    val original = working[index]
                    val or = channel(original, 16).toFloat()
                    val og = channel(original, 8).toFloat()
                    val ob = channel(original, 0).toFloat()
                    val nr = (or + (sampleR - or) * feather).toInt().coerceIn(0, 255)
                    val ng = (og + (sampleG - og) * feather).toInt().coerceIn(0, 255)
                    val nb = (ob + (sampleB - ob) * feather).toInt().coerceIn(0, 255)
                    working[index] = (original and 0xFF000000.toInt()) or (nr shl 16) or (ng shl 8) or nb
                }
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(working, 0, w, 0, 0, w, h)
        return out
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun sampleBilinear(
        pixels: IntArray,
        w: Int,
        h: Int,
        sx: Float,
        sy: Float
    ): FloatArray {
        val x = sx.coerceIn(0f, (w - 1).toFloat())
        val y = sy.coerceIn(0f, (h - 1).toFloat())
        val x0 = floor(x).toInt().coerceIn(0, w - 1)
        val y0 = floor(y).toInt().coerceIn(0, h - 1)
        val x1 = (x0 + 1).coerceAtMost(w - 1)
        val y1 = (y0 + 1).coerceAtMost(h - 1)
        val fx = x - x0
        val fy = y - y0
        val p00 = pixels[y0 * w + x0]
        val p10 = pixels[y0 * w + x1]
        val p01 = pixels[y1 * w + x0]
        val p11 = pixels[y1 * w + x1]
        val r = lerp(lerp(channel(p00, 16).toFloat(), channel(p10, 16).toFloat(), fx),
            lerp(channel(p01, 16).toFloat(), channel(p11, 16).toFloat(), fx), fy)
        val g = lerp(lerp(channel(p00, 8).toFloat(), channel(p10, 8).toFloat(), fx),
            lerp(channel(p01, 8).toFloat(), channel(p11, 8).toFloat(), fx), fy)
        val b = lerp(lerp(channel(p00, 0).toFloat(), channel(p10, 0).toFloat(), fx),
            lerp(channel(p01, 0).toFloat(), channel(p11, 0).toFloat(), fx), fy)
        return floatArrayOf(r, g, b)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
