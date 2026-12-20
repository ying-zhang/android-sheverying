package moe.shizuku.manager.diagnostics

import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RollingStartupJournalTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun survivesNewWriterAndKeepsUtf8() {
        val directory = temporary.newFolder()
        RollingStartupJournal().append(directory, "启动前\n")
        RollingStartupJournal().append(directory, "启动后\n")
        assertEquals("启动前\n启动后\n", File(directory, "startup.log").readText())
    }

    @Test fun rotationRetainsNewestRecordsWithinFiveFiles() {
        val directory = temporary.newFolder()
        val writer = RollingStartupJournal(limit = 10, history = 4)
        repeat(20) { writer.append(directory, "entry%02d---".format(it)) }
        assertEquals(5, directory.listFiles()!!.size)
        assertEquals("entry19---", File(directory, "startup.log").readText())
        assertEquals("entry15---", File(directory, "startup.log.4").readText())
        assertTrue(directory.listFiles()!!.all { it.length() <= 10 })
    }

    @Test fun usesUtf8BytesForRotation() {
        val directory = temporary.newFolder()
        val writer = RollingStartupJournal(limit = 6)
        writer.append(directory, "启动")
        writer.append(directory, "后")
        assertEquals("启动", File(directory, "startup.log.1").readText())
        assertEquals("后", File(directory, "startup.log").readText())
    }
}
