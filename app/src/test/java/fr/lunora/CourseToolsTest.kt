package fr.lunora
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.zip.ZipFile

class CourseToolsTest {
    @Test fun scriptReader() {
        val d=scripts("""{"01-02":[["こんにちは。","Konnichiwa."]]}""")
        assertEquals("Konnichiwa.",d.getValue("01-02").single().second)
        assertThrows(Exception::class.java){scripts("""{"../bad":[["a","b"]]}""")}
        assertThrows(Exception::class.java){scripts("""{"01-01":[]}""")}
    }
    @Test fun personalDataSurvivesTransfer() {
        val fields=mapOf("start" to 20111L,"note:1:4" to "Salut\n朝","bookmark:1:4" to "1","bookmark:2:4" to "0","roman" to "0","origin:朝" to "1:4:01-10","custom:朝" to "matin")
        val b=Backup("2026-12-21T18:35",listOf(1),migrate(mapOf("learning" to fields)))
        assertEquals(fields,Backup.decode(b.encode().inputStream()).rows.associate {it.name to it.unpack()})
    }
    @Test fun transcriptMatchesPrivatePacks() {
        val script=System.getenv("LUNORA_SCRIPTS")
        val path=System.getenv("LUNORA_PACKS")
        Assume.assumeNotNull(script,path)
        val data=scripts(File(requireNotNull(script)).readText())
        val first=data.filterKeys {it.startsWith("01-")}
        assertEquals(16,first.size)
        assertEquals(32,first.values.sumOf {it.size})
        for(i in 1..18) {
            val prefix=i.toString().padStart(2,'0')
            val tracks=data.filterKeys {it.startsWith("$prefix-")}
            assertTrue(tracks.isNotEmpty())
            ZipFile(File(path,"Lunora_L$prefix.zip")).use {zip->
                tracks.keys.forEach {assertNotNull(zip.getEntry("$it.mp3"))}
            }
        }
    }
}
