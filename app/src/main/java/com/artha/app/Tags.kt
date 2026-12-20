/*
 * Artha - Tags.kt
 *
 * Tags are plain #words typed in a transaction's note, so they work everywhere the note does.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

object Tags {
    private val rx = Regex("#[\\p{L}\\p{N}_]+")

    /** The tags in [note], lower-case, without repeats. */
    fun of(note: String): List<String> = rx.findAll(note).map { it.value.lowercase() }.distinct().toList()

    /** The most used tags in [recs], most used first. */
    fun top(recs: List<Rec>, n: Int, all: Boolean = false): List<String> {
        val counts = HashMap<String, Int>()
        for (r in recs) for (t in of(r.note)) counts[t] = (counts[t] ?: 0) + 1
        return counts.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(n).map { it.key }
    }
}
