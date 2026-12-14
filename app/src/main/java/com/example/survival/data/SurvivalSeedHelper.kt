package com.example.survival.data

import java.security.SecureRandom
import java.util.UUID
import kotlin.math.abs

object SurvivalSeedHelper {

    private val secureRandom = SecureRandom()

    /**
     * Parses a user-entered world seed.
     * - Blank string -> null (caller generates a random seed).
     * - Signed 64-bit integer string -> exact Long value.
     * - Any text string -> deterministic 64-bit FNV-1a hash so the same phrase always creates the same world.
     */
    fun parseSeedInput(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        trimmed.toLongOrNull()?.let { numeric ->
            return if (numeric == 0L) 101L else numeric
        }
        var hash = -3750763034362895579L // 0xcbf29ce484222325L
        val prime = 1099511628211L
        for (ch in trimmed) {
            hash = hash xor ch.code.toLong()
            hash *= prime
        }
        return if (hash == 0L) 20261215L else hash
    }

    fun generateRandomSeed(): Long {
        val uuid = UUID.randomUUID()
        val mixed = secureRandom.nextLong() xor
            uuid.mostSignificantBits xor
            (uuid.leastSignificantBits * 0x9E3779B97F4A7C15UL.toLong()) xor
            System.nanoTime()
        val bounded = 100_000_000L + (abs(mixed and Long.MAX_VALUE) % 8_999_999_999_900L)
        return if (bounded == 0L) 20261215L else bounded
    }
}
