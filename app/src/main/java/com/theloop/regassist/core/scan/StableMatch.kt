package com.theloop.regassist.core.scan

/**
 * Accepts a match only once it has been read the same way in [frames] analysed frames in a row,
 * so a single misread is never offered to the user.
 */
internal class StableMatch(private val frames: Int = 2) {
    private var last: String? = null
    private var count = 0

    /** Records this frame's match and returns it once it's stable. */
    fun offer(match: String?): String? {
        count = if (match != null && match == last) count + 1 else 1
        last = match
        return match?.takeIf { count >= frames }
    }

    fun reset() {
        last = null
        count = 0
    }
}
