package ir.rakhsh.dl.util

/**
 * Text matching for the download search.
 *
 * Persian typing gives the same word several spellings — Arabic yaa/kaf, different alef
 * forms, the zero-width non-joiner, Eastern Arabic digits — so both sides are folded to one
 * shape before comparing. A query with several words matches when every word is present,
 * in any order, which is how people actually search a file list.
 */
object SearchText {

    private val spaces = Regex("\\s+")

    fun normalize(value: String): String = buildString(value.length) {
        for (raw in value) {
            // A non-joiner is not a word break: "می‌خواهم" must find "میخواهم".
            if (raw == '\u200C' || raw == '\u0640') continue
            append(
                when (raw) {
                    'ي', 'ى', 'ئ' -> 'ی'
                    'ك' -> 'ک'
                    'أ', 'إ', 'آ' -> 'ا'
                    'ۀ', 'ة' -> 'ه'
                    'ؤ' -> 'و'
                    '\u200F', '\u200E' -> ' '
                    in '۰'..'۹' -> '0' + (raw - '۰')
                    in '٠'..'٩' -> '0' + (raw - '٠')
                    else -> raw
                },
            )
        }
    }.lowercase()

    /** True when the query is blank, or every word of it appears in the text. */
    fun matches(text: String, query: String): Boolean {
        val wanted = normalize(query).trim()
        if (wanted.isEmpty()) return true
        val haystack = normalize(text)
        return wanted.split(spaces).all { haystack.contains(it) }
    }
}
