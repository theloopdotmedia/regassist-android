package com.theloop.regassist.feature.documents.domain

/** Text with every Aadhaar number and VID masked, and the first one found, masked; null if none. */
data class MaskedText(val text: String, val maskedIdNumber: String?)

/**
 * Hides Aadhaar numbers (12 digits, the first 2–9) and Aadhaar VIDs (16 digits) behind X's, all
 * but their last four digits. Groups of four may be split by a space. Only numbers that pass the
 * Verhoeff check are taken, so phone and invoice numbers are left as they are.
 */
object AadhaarMasking {

    // Not part of a longer run of digits.
    private val vid = Regex("(?<!\\d)\\d{4} ?\\d{4} ?\\d{4} ?\\d{4}(?!\\d)")
    private val aadhaar = Regex("(?<!\\d)[2-9]\\d{3} ?\\d{4} ?\\d{4}(?!\\d)")

    fun mask(text: String): MaskedText {
        // VIDs first, so none of their digits are mistaken for an Aadhaar number.
        var firstVid: String? = null
        val withoutVids = vid.replace(text) { match ->
            maskIfValid(match.value)?.also { if (firstVid == null) firstVid = it } ?: match.value
        }
        var firstAadhaar: String? = null
        val masked = aadhaar.replace(withoutVids) { match ->
            maskIfValid(match.value)?.also { if (firstAadhaar == null) firstAadhaar = it } ?: match.value
        }
        return MaskedText(masked, firstAadhaar ?: firstVid)
    }

    /** "XXXX XXXX 1234" for a valid number, null otherwise. */
    private fun maskIfValid(number: String): String? {
        val digits = number.filter(Char::isDigit)
        if (!Verhoeff.isValid(digits)) return null
        return List(digits.length / 4 - 1) { "XXXX" }.plus(digits.takeLast(4)).joinToString(" ")
    }
}

/** The Verhoeff checksum, which Aadhaar numbers and VIDs carry in their last digit. */
object Verhoeff {
    private val multiplication = arrayOf(
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9),
        intArrayOf(1, 2, 3, 4, 0, 6, 7, 8, 9, 5),
        intArrayOf(2, 3, 4, 0, 1, 7, 8, 9, 5, 6),
        intArrayOf(3, 4, 0, 1, 2, 8, 9, 5, 6, 7),
        intArrayOf(4, 0, 1, 2, 3, 9, 5, 6, 7, 8),
        intArrayOf(5, 9, 8, 7, 6, 0, 4, 3, 2, 1),
        intArrayOf(6, 5, 9, 8, 7, 1, 0, 4, 3, 2),
        intArrayOf(7, 6, 5, 9, 8, 2, 1, 0, 4, 3),
        intArrayOf(8, 7, 6, 5, 9, 3, 2, 1, 0, 4),
        intArrayOf(9, 8, 7, 6, 5, 4, 3, 2, 1, 0),
    )
    private val permutation = arrayOf(
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9),
        intArrayOf(1, 5, 7, 6, 2, 8, 3, 0, 9, 4),
        intArrayOf(5, 8, 0, 3, 7, 9, 6, 1, 4, 2),
        intArrayOf(8, 9, 1, 6, 0, 4, 3, 5, 2, 7),
        intArrayOf(9, 4, 5, 3, 1, 2, 8, 7, 0, 6),
        intArrayOf(4, 2, 8, 6, 5, 7, 3, 9, 0, 1),
        intArrayOf(2, 7, 9, 3, 8, 0, 6, 4, 1, 5),
        intArrayOf(7, 0, 4, 6, 9, 1, 3, 2, 5, 8),
    )

    /** Whether [digits], check digit last, pass. */
    fun isValid(digits: String): Boolean {
        if (digits.isEmpty() || !digits.all(Char::isDigit)) return false
        var check = 0
        digits.reversed().forEachIndexed { i, c -> check = multiplication[check][permutation[i % 8][c - '0']] }
        return check == 0
    }
}
