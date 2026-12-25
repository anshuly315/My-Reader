package com.flowfolio.core.catalog

import java.io.File
import java.security.MessageDigest

/**
 * Keeps what [fetch] brings in [dir], so a page opened today comes from the phone, and one opened before still shows
 * with no connection. An answer older than [maxAge] milliseconds is asked for again; when that fails, it is used.
 * One that is not [good] (an error page where a picture should be) is asked for again after a day at most.
 */
class CachedHttp(
    private val dir: File,
    private val maxAge: Long = DAY,
    private val now: () -> Long = System::currentTimeMillis,
    private val good: (ByteArray) -> Boolean = { true },
    private val fetch: (String) -> ByteArray = UrlHttp::bytes
) : Http {
    override fun get(url: String): String = bytes(url).toString(Charsets.UTF_8)

    fun bytes(url: String): ByteArray {
        val file = File(dir, name(url))
        val kept = if (file.exists()) file.readBytes() else null
        val age = now() - file.lastModified()
        if (kept != null && lasts(kept, age)) return kept
        val fresh = runCatching { fetch(url) }
        fresh.getOrNull()?.let { save(file, it) }
        return fresh.getOrElse { kept ?: throw it }
    }

    /** Looks into the answer only once a day has passed: until then it is used whatever it is. */
    private fun lasts(kept: ByteArray, age: Long) = age < maxAge && (age < DAY || good(kept))

    /** Written aside and then renamed, so a half-written file is never read. A full disk only costs the copy. */
    private fun save(file: File, bytes: ByteArray) {
        runCatching {
            dir.mkdirs()
            val part = File.createTempFile("part", null, dir)
            part.writeBytes(bytes)
            if (!part.renameTo(file)) {
                file.delete()
                part.renameTo(file)
            }
            file.setLastModified(now())
        }
    }

    /** Deletes the oldest files past the newest [most]. */
    fun tidy(most: Int) {
        dir.listFiles().orEmpty().sortedByDescending { it.lastModified() }.drop(most).forEach { it.delete() }
    }

    private fun name(url: String) = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        .joinToString("") { "%02x".format(it) }

    companion object {
        const val DAY = 24L * 60 * 60 * 1000
    }
}
