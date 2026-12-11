package com.example.survival.data

import kotlin.random.Random

object SurvivalSeedHelper {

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
        val candidate = Random(System.nanoTime() xor System.currentTimeMillis()).nextLong(100_000L, 9_999_999_999L)
        return if (candidate == 0L) 20261215L else candidate
    }
}
