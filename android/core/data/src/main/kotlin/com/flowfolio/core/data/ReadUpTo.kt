package com.flowfolio.core.data

import java.io.Reader

/** The first [most] characters. The rest is never read, so an answer without end costs no more memory than that. */
internal fun Reader.readUpTo(most: Int): String {
    val text = StringBuilder()
    val buffer = CharArray(DEFAULT_BUFFER_SIZE)
    while (text.length < most) {
        val n = read(buffer, 0, minOf(buffer.size, most - text.length))
        if (n < 0) break
        text.append(buffer, 0, n)
    }
    return text.toString()
}
