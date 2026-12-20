package moe.shizuku.manager.diagnostics

import java.io.File

/** Five bounded UTF-8 files by default. Called only by the journal's single writer. */
internal class RollingStartupJournal(private val limit: Long = 1024 * 1024L, private val history: Int = 4) {
    fun append(directory: File, line: String) {
        check(directory.isDirectory || directory.mkdirs()) { "Cannot create journal directory" }
        val current = File(directory, "startup.log")
        if (current.length() + line.toByteArray(Charsets.UTF_8).size > limit) {
            val oldest = File(directory, "startup.log.$history")
            check(!oldest.exists() || oldest.delete()) { "Cannot delete oldest journal" }
            for (i in history - 1 downTo 1) File(directory, "startup.log.$i").let {
                check(!it.exists() || it.renameTo(File(directory, "startup.log.${i + 1}"))) { "Cannot rotate journal" }
            }
            check(!current.exists() || current.renameTo(File(directory, "startup.log.1"))) { "Cannot rotate current journal" }
        }
        current.appendText(line, Charsets.UTF_8)
    }
}
