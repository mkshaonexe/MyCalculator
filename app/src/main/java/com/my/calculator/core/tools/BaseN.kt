package com.my.calculator.core.tools

/** Binary, octal, decimal and hexadecimal work for the college ICT syllabus. */
object BaseN {

    val BASES = listOf(2 to "BIN", 8 to "OCT", 10 to "DEC", 16 to "HEX")

    fun parse(text: String, base: Int): Long? {
        val clean = text.replace(" ", "").replace("_", "")
        return clean.toLongOrNull(base)
    }

    /** Converts a number with an optional fraction part, e.g. 101.11 in binary. */
    fun convert(text: String, from: Int, to: Int): String? {
        var clean = text.replace(" ", "").uppercase()
        val negative = clean.startsWith("-")
        if (negative) clean = clean.drop(1)
        val parts = clean.split('.')
        if (clean.isEmpty() || parts.size > 2 || parts.all { it.isEmpty() }) return null

        val whole = if (parts[0].isEmpty()) 0L else parts[0].toLongOrNull(from) ?: return null
        var fraction = 0.0
        var weight = 1.0 / from
        for (c in parts.getOrElse(1) { "" }) {
            val digit = Character.digit(c, from)
            if (digit < 0) return null
            fraction += digit * weight
            weight /= from
        }

        val result = StringBuilder(if (negative) "-" else "")
        result.append(whole.toString(to).uppercase())
        if (fraction > 0) {
            result.append('.')
            var places = 0
            while (fraction > 0 && places < 12) {
                fraction *= to
                val digit = fraction.toInt()
                result.append(Character.forDigit(digit, to).uppercaseChar())
                fraction -= digit
                places++
            }
        }
        return result.toString()
    }

    /** Two's complement in 8, 16 or 32 bits, whichever is the smallest that holds the value. */
    fun twosComplement(value: Long): Pair<Int, String>? {
        val bits = listOf(8, 16, 32).firstOrNull { value >= -(1L shl (it - 1)) && value < (1L shl (it - 1)) }
            ?: return null
        val pattern = (value and ((1L shl bits) - 1)).toString(2).padStart(bits, '0')
        return bits to pattern.chunked(4).joinToString(" ")
    }
}
