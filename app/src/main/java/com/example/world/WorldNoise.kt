package com.example.world

import kotlin.math.floor

object WorldNoise {
    fun hash2D(x: Int, y: Int, seed: Long): Long {
        var h = seed xor (x.toLong() * 374761393L) xor (y.toLong() * 668265263L)
        h = (h xor (h ushr 13)) * 1274126177L
        return h xor (h ushr 16)
    }

    fun hashFloat01(x: Int, y: Int, seed: Long): Float {
        val h = hash2D(x, y, seed) and 0xFFFFFFL
        return h.toFloat() / 16777215f
    }

    private fun smoothstep(t: Float): Float = t * t * (3f - 2f * t)

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun valueNoise(x: Float, y: Float, seed: Long): Float {
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        val xf = smoothstep(x - xi)
        val yf = smoothstep(y - yi)

        val v00 = hashFloat01(xi, yi, seed)
        val v10 = hashFloat01(xi + 1, yi, seed)
        val v01 = hashFloat01(xi, yi + 1, seed)
        val v11 = hashFloat01(xi + 1, yi + 1, seed)

        val nx0 = lerp(v00, v10, xf)
        val nx1 = lerp(v01, v11, xf)
        return lerp(nx0, nx1, yf)
    }

    fun fbm(x: Float, y: Float, seed: Long, octaves: Int = 3): Float {
        var total = 0f
        var frequency = 1f
        var amplitude = 1f
        var maxAmplitude = 0f

        for (i in 0 until octaves) {
            total += valueNoise(x * frequency, y * frequency, seed + i * 977L) * amplitude
            maxAmplitude += amplitude
            amplitude *= 0.5f
            frequency *= 2.03f
        }
        return total / maxAmplitude
    }
}
