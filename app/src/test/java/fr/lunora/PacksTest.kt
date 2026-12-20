package fr.lunora

import java.io.*
import java.util.zip.*
import org.junit.*
import org.junit.Assert.*
import org.junit.rules.TemporaryFolder

class PacksTest {
    @get:Rule val folder = TemporaryFolder()
    private fun archive(name:String,data:ByteArray):InputStream {
        val out=ByteArrayOutputStream()
        ZipOutputStream(out).use { it.putNextEntry(ZipEntry(name)); it.write(data) }
        return out.toByteArray().inputStream()
    }
    @Test fun refusesTraversal() {
        assertThrows(IllegalArgumentException::class.java) {
            Packs.install(folder.root,archive("../outside.mp3",byteArrayOf(1)))
        }
        assertTrue(folder.root.list()!!.isEmpty())
    }
    @Test fun limitsExpandedSize() {
        assertThrows(IllegalArgumentException::class.java) {
            Packs.install(folder.root,archive("manifest.json",ByteArray(1048577)))
        }
        assertTrue(folder.root.list()!!.isEmpty())
    }
    @Test fun fullBundle() {
        val path=System.getenv("LUNORA_BUNDLE")
        Assume.assumeNotNull(path)
        val zip=File(requireNotNull(path))
        assertEquals(19,zip.inputStream().use { Packs.importZip(folder.root,it) })
        assertEquals(0,zip.inputStream().use { Packs.importZip(folder.root,it) })
        assertEquals(19,folder.root.list()!!.size)
    }
    @Test fun importPersonalLibrary() {
        val path=System.getenv("LUNORA_PACKS")
        Assume.assumeNotNull(path)
        val courses=(0..18).map { id ->
            val file=File(path,"Lunora_L"+id.toString().padStart(2,'0')+".zip")
            val c=file.inputStream().use { Packs.install(folder.root,it) }
            assertEquals(id,c.id)
            assertEquals(c,Packs.read(c.dir))
            c
        }
        assertEquals(465,courses.sumOf { it.tracks.size })
        assertEquals(464,courses.sumOf { it.pages.size })
        assertEquals(976,courses.sumOf { it.pages.flatten().size })
        assertEquals(35,courses[1].tracks.size)
        val file=File(path,"Lunora_L01.zip")
        assertThrows(IllegalArgumentException::class.java) {
            file.inputStream().use { Packs.install(folder.root,it) }
        }
        assertEquals(courses[1],Packs.read(courses[1].dir))
    }
}
