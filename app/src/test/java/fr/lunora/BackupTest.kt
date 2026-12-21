package fr.lunora
import org.junit.*
import org.junit.Assert.*
class BackupTest {
    private val source=mapOf("learning" to mapOf("start" to 20000L,"pins" to setOf("Perso:朝"),"journal2026-12-20" to "朝\nLe matin","m:Perso:朝" to "1.1|2.4|5|6|1|3"),
        "lunora" to mapOf("day" to "2026-12-20","blocks" to 5,"page1" to 7,"speed" to 1.25f,"darkPages" to true))
    private fun sample()=Backup("2026-12-21T18:35",listOf(1,2),migrate(source))
    @Test fun previousVersion() {
        val values=migrate(source).associate { it.name to it.unpack() }
        assertEquals(7,values["page1"])
        assertEquals("done",values["task:2026-12-20:2"])
        assertNull(values["task:2026-12-20:3"])
        assertEquals(setOf("Perso:朝"),values["pins"])
    }
    @Test fun roundTrip() {
        val b=sample()
        assertEquals(b,Backup.decode(b.encode().inputStream()))
    }
    @Test fun damage() {
        val bytes=sample().encode()
        assertThrows(Exception::class.java){Backup.decode(bytes.dropLast(2).toByteArray().inputStream())}
        bytes[42]=0
        assertThrows(Exception::class.java){Backup.decode(bytes.inputStream())}
    }
    @Test fun duplicateRows() {
        val b=sample()
        assertThrows(Exception::class.java){Backup.decode(b.copy(rows=b.rows+b.rows).encode().inputStream())}
    }
}
