package dev.tristan.freshwall

import android.content.Context
import android.util.Log
import java.io.IOException

/**
 * "Strict term matching": checks that an image is tagged with the search term itself, not just a
 * tag that mentions it. Wallhaven's search matches words inside tags, so "space" also finds an
 * aircraft photo tagged "National Air and Space Museum".
 *
 * An image matches when one of its tags (or a tag's alias) is the term, or ends with it:
 * "Carina Nebula" counts for nebula and "outer space" for space, but "Space Needle" and
 * "space rocket" don't count for space. Results are remembered per term, so an image is only
 * looked up once; each check is one Wallhaven request, so a change makes at most [MAX_CHECKS].
 */
class TagCheck(context: Context, term: String) {
    private val cache = context.getSharedPreferences("tagchecks", Context.MODE_PRIVATE)
    private val termWords = words(term)
    private val prefix = termWords.joinToString(" ") + "|"
    private var budget = MAX_CHECKS

    /** Whether a check could still be made; when it can't, only remembered results are known. */
    val canCheck get() = budget > 0

    /**
     * Whether image [id] is tagged with the term. Remembered results are free; otherwise it's
     * looked up only when [lookUp] is true and checks are left. Unknown counts as no match.
     */
    fun matches(id: String, lookUp: Boolean): Boolean {
        val key = prefix + id
        if (cache.contains(key)) return cache.getBoolean(key, false)
        if (!lookUp || budget <= 0) return false
        budget--
        val tags = try {
            WallhavenSource.tags(id)
        } catch (e: IOException) {
            Log.w(TAG, "Tag check for $id failed: ${e.message}")
            budget = 0 // rate limited or offline: stop checking for this change
            return false
        }
        val result = termWords.isNotEmpty() && tags.any { names -> names.any { words(it).takeLast(termWords.size) == termWords } }
        if (cache.all.size > MAX_REMEMBERED) cache.edit().clear().apply()
        cache.edit().putBoolean(key, result).apply()
        return result
    }

    companion object {
        private const val TAG = "TagCheck"
        private const val MAX_CHECKS = 20
        private const val MAX_REMEMBERED = 5000
        private val WORD = Regex("[\\p{L}\\p{N}]+")

        fun words(s: String) = WORD.findAll(s.lowercase()).map { it.value }.toList()
    }
}
