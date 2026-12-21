package fr.lunora

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import org.json.*
import java.time.*
import java.io.*
import java.security.MessageDigest

data class Backup(val date:String,val packs:List<Int>,val rows:List<Record>) {
    fun encode():ByteArray {
        val records=JSONArray()
        rows.forEach { records.put(JSONArray(listOf(it.section,it.name,it.kind,it.value))) }
        val payload=JSONObject().put("version",1).put("date",date).put("packs",JSONArray(packs))
            .put("records",records).toString().toByteArray()
        require(payload.size<=LIMIT)
        return magic+digest(payload)+payload
    }
    companion object {
        const val LIMIT=32*1024*1024
        private val magic="LUNORA01".toByteArray()
        private fun digest(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes)
        fun decode(input:InputStream):Backup {
            val stream=DataInputStream(input)
            val head=ByteArray(8);stream.readFully(head);require(head.contentEquals(magic))
            val hash=ByteArray(32);stream.readFully(hash)
            val buf=ByteArray(8192)
            val out=ByteArrayOutputStream()
            while(true) {
                val n=stream.read(buf)
                if(n<0) break
                require(out.size()+n<=LIMIT)
                out.write(buf,0,n)
            }
            val payload=out.toByteArray()
            require(hash.contentEquals(digest(payload)))
            val obj=JSONObject(String(payload,Charsets.UTF_8))
            require(obj.getInt("version")==1)
            val date=LocalDateTime.parse(obj.getString("date")).toString()
            val ids=obj.getJSONArray("packs")
            val packs=List(ids.length()){ids.getInt(it).also {id->require(id in 0..18)}}
            val a=obj.getJSONArray("records")
            require(a.length() in 1..250000)
            val rows=List(a.length()){i->
                val r=a.getJSONArray(i)
                Record(r.getString(0),r.getString(1),r.getString(2),r.getString(3)).also { item->
                    require(item.section in setOf("learning","lunora"))
                    val value=item.unpack()
                    val k=item.name
                    if(item.section=="learning") when {
                        k=="start"->LocalDate.ofEpochDay(value as Long)
                        k=="pins"->require(value is Set<*>)
                        k.startsWith("m:")->{
                            val fields=item.value.split('|')
                            require(fields.size==6 && fields.take(2).all { it.toDouble().isFinite() })
                            fields[2].toLong();fields[3].toLong();fields[4].toInt()
                            require(fields[5].toInt() in 1..4)
                        }
                        k.startsWith("task:") && k.endsWith(":cards")->JSONArray(item.value)
                        k.startsWith("task:") && k.endsWith(":week")->require(item.value.toInt() in 1..26)
                        k.matches(Regex("route[0-9]+"))->require(item.value.toInt() in 0..7)
                        else->require(value is String)
                    }
                }
            }
            require(rows.map {it.section to it.name}.distinct().size==rows.size)
            require(rows.any {it.section=="learning" && it.name=="start"})
            return Backup(date,packs,rows)
        }
    }
}

@Composable fun Backups(vm:Library) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var info by remember { mutableStateOf("") }
    var preview by remember {mutableStateOf<Backup?>(null)}
    var running by remember {mutableStateOf(false)}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {uri->
        if(uri!=null) {
            running=true
            val copy=Backup(LocalDateTime.now().withNano(0).toString(),vm.courses.map {it.id},vm.storage.snapshot())
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val bytes=copy.encode()
                        checkNotNull(context.contentResolver.openOutputStream(uri,"wt")).use {it.write(bytes)}
                        checkNotNull(context.contentResolver.openInputStream(uri)).use { Backup.decode(it) }
                    }
                    info="Sauvegarde vérifiée · ${copy.rows.size} entrées"
                } catch(e:Exception) { info="Échec de la sauvegarde. Vérifie la destination et l’espace disponible." }
                finally {running=false}
            }
        }
    }
    val restore=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri->
        if(uri!=null) {
            running=true
            scope.launch {
                try {preview=withContext(Dispatchers.IO) { checkNotNull(context.contentResolver.openInputStream(uri)).use { Backup.decode(it) } }}
                catch(e:Exception) { info="Fichier illisible, incomplet ou incompatible. Progression inchangée." }
                finally {running=false}
            }
        }
    }
    Panel {
        Title("Sauvegarde locale")
        Detail("Inclus · progression, cartes, carnet et réglages. Les packs et les dialogues restent à importer séparément. Fichier non chiffré, à conserver dans un dossier privé.")
        Button({export.launch("Lunora-${LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))}.lunora")},enabled=!vm.busy && !running){Text("Sauvegarder")}
        OutlinedButton({restore.launch(arrayOf("*/*"))},enabled=!vm.busy && !running){Text("Restaurer un fichier")}
        if(running) LinearProgressIndicator() else if(info.isNotEmpty()) Detail(info)
    }
    preview?.let { b->
        val missing=b.packs-vm.courses.map {it.id}.toSet()
        AlertDialog(onDismissRequest={preview=null},title={Text("Remplacer la progression ?")},
            text={Text("${b.date.replace('T',' ')} · ${b.rows.size} entrées · ${b.rows.count {it.name.startsWith("m:")}} cartes étudiées.\nLeçons à réimporter · ${missing.joinToString().ifEmpty {"aucune"}}\nLes données actuelles seront remplacées. Les packs installés sont conservés.")},
            confirmButton={TextButton({preview=null;vm.restore(b.rows)},enabled=!vm.busy){Text("Remplacer")}},
            dismissButton={TextButton({preview=null}){Text("Annuler")}})
    }
}
