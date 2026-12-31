package com.my.calculator.core.format

/** Optional separators that make long results readable: 1,234,567 or the lakh style 12,34,567. */
object DigitGroups {

    const val OFF = "off"
    const val THOUSAND = "thousand"
    const val LAKH = "lakh"

    private val NUMBER = Regex("""<[^>]*>|\d+([.,]\d+)?""")

    fun apply(html: String, style: String, decimalComma: Boolean): String {
        if (style == OFF) return html
        val separator = if (decimalComma) "\u00A0" else ","
        return NUMBER.replace(html) { match ->
            val text = match.value
            if (text.startsWith("<")) return@replace text
            val point = text.indexOfFirst { it == '.' || it == ',' }
            val whole = if (point < 0) text else text.substring(0, point)
            val rest = if (point < 0) "" else text.substring(point)
            group(whole, style, separator) + rest
        }
    }

    private fun group(whole: String, style: String, separator: String): String {
        if (whole.length <= 3) return whole
        var head = whole.dropLast(3)
        val groups = mutableListOf(whole.takeLast(3))
        val size = if (style == LAKH) 2 else 3
        while (head.isNotEmpty()) {
            groups.add(0, head.takeLast(size))
            head = head.dropLast(size)
        }
        return groups.joinToString(separator)
    }
}
