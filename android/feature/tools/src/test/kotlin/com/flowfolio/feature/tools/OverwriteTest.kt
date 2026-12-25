package com.flowfolio.feature.tools

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A result saved over a longer PDF kept the old file's end, because the file was opened without a mode and Android has
 * not emptied it for that since version 10. Every place that writes to a file the reader chose must say "wt".
 */
class OverwriteTest {
    @Test
    fun aChosenFileIsAlwaysEmptiedBeforeItIsWritten() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .first { File(it, "settings.gradle.kts").exists() }
        val sources = root.walkTopDown()
            .onEnter { it.name != "build" && it.name != ".gradle" }
            .filter { it.extension == "kt" && "/src/main/" in it.invariantSeparatorsPath }
            .toList()
        assertTrue("no sources under $root", sources.size > SOME)
        val wrong = sources.flatMap { file ->
            CALL.findAll(file.readText()).filter { "\"wt\"" !in it.value }.map { "${file.name}: ${it.value}" }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    private companion object {
        val CALL = Regex("openOutputStream\\([^)]*\\)")
        const val SOME = 100
    }
}
