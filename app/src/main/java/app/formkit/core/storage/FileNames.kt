package app.formkit.core.storage

/** The first [length] characters, stopping early rather than cutting an emoji in half or a vowel sign off its letter. */
fun String.takeWhole(length: Int): String {
    if (this.length <= length) return this
    var end = length
    while (end > 0 && (this[end].isLowSurrogate() || this[end].category in MARKS)) end--
    return take(end)
}

private val MARKS = setOf(CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.ENCLOSING_MARK)
