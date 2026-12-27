package com.bleudev.modsync.http.serverbound

import java.util.*
import kotlin.random.Random

class TokenStorage<T : Any> private constructor(private val chars: Collection<Char>, private val length: Int, private val random: Random) {
    private fun generate(): String {
        val s = StringBuilder(length)
        repeat(length) {
            s.append(chars.random(random))
        }
        return s.toString()
    }

    private val map = hashMapOf<T, String>()

    operator fun get(key: T): String {
        return this.map.computeIfAbsent(key) { generate() }
    }

    fun test(key: T, token: String, removeIfSuccess: Boolean = false, removeIfFail: Boolean = true): Boolean {
        val right = this.map[key] ?: return true
        val bl = right == token
        if ((bl && removeIfSuccess) || (!bl && removeIfFail)) this.remove(key)
        return bl
    }

    fun remove(key: T): Boolean {
        return this.map.remove(key) != null
    }

    companion object {
        private val DEFAULT_CHARS = buildList {
            addAll(('a'..'z').toList())
            addAll(('A'..'Z').toList())
            addAll(('0'..'9').toList())
        }

        fun createDefault(): TokenStorage<UUID> {
            return TokenStorage(DEFAULT_CHARS, 1 shl 5, Random(Random.nextLong()))
        }

        val MOD_UPDATE: TokenStorage<UUID> = createDefault()
    }
}