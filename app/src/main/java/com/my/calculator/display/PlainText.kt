package com.my.calculator.display

/** Turns a displayed line into text that can be pasted elsewhere, e.g. (65)/(96)×69. */
object PlainText {

    fun of(html: String): String = write(HtmlToDisplayNode.parse(html)).replace('\u00A0', ' ').trim()

    private fun group(node: DisplayNode): String {
        val text = write(node)
        val simple = text.all { it.isLetterOrDigit() || it == '.' || it == ',' || it == 'π' }
        return if (simple) text else "($text)"
    }

    private fun write(node: DisplayNode): String = when (node) {
        is DisplayNode.Row -> node.children.joinToString("") { write(it) }
        is DisplayNode.Text -> node.text
        is DisplayNode.Frac -> group(node.top) + "/" + group(node.bottom)
        is DisplayNode.Sqrt -> "√" + group(node.radicand)
        is DisplayNode.Pow -> group(node.base) + "^" + group(node.exp)
        is DisplayNode.SubScript -> "_" + write(node.content)
        is DisplayNode.SupScript -> "^" + group(node.content)
        is DisplayNode.Integral ->
            "∫[" + write(node.lower) + ", " + write(node.upper) + "] " + write(node.body)
        is DisplayNode.Small -> write(node.content)
        is DisplayNode.Bracket -> if (node.open) "(" else ")"
        DisplayNode.LineBreak -> " "
        DisplayNode.Placeholder, DisplayNode.Cursor -> ""
    }
}
