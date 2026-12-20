package fr.lunora

import java.io.*
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import org.json.JSONObject

data class Zone(val rect: List<Float>, val ids: List<String>)
data class Course(val id: Int, val dir: File, val pages: List<List<Zone>>) {
    val title get() = if (id == 0) "Le japonais en classe" else "Leçon %02d".format(java.util.Locale.ROOT,id)
    val tracks get() = pages.flatten().flatMap { it.ids }.distinct().sorted()
}

object Packs {
    private const val MB = 1024 * 1024
    fun read(dir: File): Course {
        val json = JSONObject(dir.resolve("manifest.json").readText())
        val lesson = json.getInt("lesson")
        val pages = json.getJSONArray("pages")
        require(json.getInt("version")==1 && lesson in 0..18 && pages.length() in 1..60)
        val prefix = lesson.toString().padStart(2,'0') + "-"
        val result = List(pages.length()) { i ->
            val zs = pages.getJSONArray(i)
            require(zs.length() <= 100)
            List(zs.length()) { j ->
                val z = zs.getJSONObject(j)
                val r = List(4) { z.getJSONArray("rect").getDouble(it).toFloat() }
                require(r.all { it in 0f..1f } && r[0]<r[2] && r[1]<r[3])
                val ids = z.getJSONArray("ids")
                require(ids.length() in 1..99)
                val keys = List(ids.length()) { ids.getString(it) }
                require(keys.all { it.startsWith(prefix) && it.matches(Regex("[0-9]{2}-[0-9]{2}")) })
                Zone(r,keys)
            }
        }
        return Course(lesson,dir,result)
    }

    // The full library contains only stored (uncompressed) lesson archives.
    @Synchronized fun importZip(root: File, source: InputStream): Int {
        val stream = source.buffered()
        stream.mark(131072)
        val first = ZipInputStream(stream).nextEntry?.name ?: error("Archive vide")
        stream.reset()
        if (!first.endsWith(".zip")) {
            install(root,stream)
            return 1
        }
        val scratch = root.resolve(".bundle")
        scratch.deleteRecursively()
        check(scratch.mkdirs())
        try {
            var bytes=0L
            val ids=mutableSetOf<Int>()
            ZipInputStream(stream).use { outer ->
                while (true) {
                    val entry=outer.nextEntry ?: break
                    val match=Regex("Lunora_L([0-9]{2})[.]zip").matchEntire(entry.name)
                    require(match!=null && entry.method==0 && entry.size in 1L..128L*MB) { "Archive A1 invalide" }
                    val id=match.groupValues[1].toInt()
                    bytes+=entry.size
                    require(bytes<=512L*MB && id in 0..18 && ids.add(id))
                    val nested=object:FilterInputStream(outer) { override fun close() {} }
                    require(install(scratch,nested).id==id)
                    outer.closeEntry()
                }
            }
            require(ids.size==19) { "Archive A1 incomplète" }
            var count=0
            for (id in ids) {
                val dest=root.resolve("L$id")
                if (!dest.exists()) {
                    check(scratch.resolve("L$id").renameTo(dest))
                    count++
                }
            }
            return count
        } finally {
            scratch.deleteRecursively()
        }
    }

    // Only the staging directory is writable until the entire pack has been verified.
    @Synchronized fun install(root: File, input: InputStream): Course {
        val tmp = root.resolve(".incoming")
        tmp.deleteRecursively()
        check(tmp.mkdirs())
        try {
            val hashes = mutableMapOf<String,String>()
            val pattern = Regex("manifest[.]json|p[1-9][0-9]?[.]webp|[0-9]{2}-[0-9]{2}[.]mp3")
            var total = 0L
            ZipInputStream(input.buffered()).use { zip ->
                val buf = ByteArray(32768)
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name
                    require(pattern.matches(name) && name !in hashes && hashes.size<161) { "Entrée ZIP invalide" }
                    val digest = MessageDigest.getInstance("SHA-256")
                    val limit = if (name=="manifest.json") MB else 12*MB
                    var size = 0
                    tmp.resolve(name).outputStream().use { out ->
                        while (true) {
                            val n = zip.read(buf)
                            if (n<0) break
                            size+=n
                            total+=n
                            require(size<=limit && total<=128L*MB) { "Pack trop volumineux" }
                            digest.update(buf,0,n)
                            out.write(buf,0,n)
                        }
                    }
                    require(size>0)
                    hashes[name] = java.math.BigInteger(1,digest.digest()).toString(16).padStart(64,'0')
                }
            }
            val course = read(tmp)
            val expected = (course.pages.indices.map { "p${it+1}.webp" } + course.tracks.map { "$it.mp3" }).toSet()
            hashes.remove("manifest.json")
            val sums = JSONObject(tmp.resolve("manifest.json").readText()).getJSONObject("sha256")
            require(course.tracks.isNotEmpty() && hashes.keys==expected && sums.length()==expected.size &&
                hashes.all { (key,value) -> sums.optString(key)==value }) { "Pack incomplet ou altéré" }
            val target = root.resolve("L${course.id}")
            require(!target.exists()) { "Leçon déjà installée" }
            check(tmp.renameTo(target)) { "Stockage indisponible" }
            return course.copy(dir=target)
        } finally {
            tmp.deleteRecursively()
        }
    }
}
