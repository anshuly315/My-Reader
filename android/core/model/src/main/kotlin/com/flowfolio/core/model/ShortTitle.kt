package com.flowfolio.core.model

/**
 * [title] without its second name: "Frankenstein; or, The Modern Prometheus" is "Frankenstein" where there is little
 * room. Old books are often named twice, joined by "or" after a semicolon or colon, or set off by commas.
 */
fun shortTitle(title: String): String {
    val first = title.split(SECOND_NAME, limit = 2).first().trim()
    return first.ifEmpty { title }
}

private val SECOND_NAME = Regex("""(?:\s*[;:]\s*or\b[,:]?|,?\s+or,)\s+""", RegexOption.IGNORE_CASE)
