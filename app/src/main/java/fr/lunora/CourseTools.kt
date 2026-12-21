package fr.lunora

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File

typealias Scripts=Map<String,List<Pair<String,String>>>
fun scripts(source:String):Scripts {
    val obj=JSONObject(source)
    require(obj.length() in 1..465)
    return obj.keys().asSequence().associateWith {id->
        require(id.matches(Regex("[0-9]{2}-[0-9]{2}")))
        val lines=obj.getJSONArray(id)
        require(lines.length() in 1..200)
        List(lines.length()) {i->
            val row=lines.getJSONArray(i)
            val jp=row.getString(0)
            val romaji=row.getString(1)
            require(jp.isNotBlank() && jp.length<=1000 && romaji.length<=2000)
            jp to romaji
        }
    }
}

@Composable fun ScriptImport(vm:Library) {
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var info by remember { mutableStateOf("") }
    var running by remember {mutableStateOf(false)}
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri->
        if(uri!=null) {
            running=true
            scope.launch {
                try {
                    vm.dialogues=withContext(Dispatchers.IO) {
                        val input=checkNotNull(ctx.contentResolver.openInputStream(uri))
                        val data=input.bufferedReader().use { reader->
                            val buf=CharArray(4096)
                            buildString {
                                while(true) {
                                    val n=reader.read(buf)
                                    if(n<0) break
                                    require(length+n<=1500000)
                                    append(buf,0,n)
                                }
                            }
                        }
                        val parsed=scripts(data)
                        val tmp=File(ctx.filesDir,"scripts.tmp")
                        tmp.writeText(data)
                        check(tmp.renameTo(File(ctx.filesDir,"scripts.json")))
                        parsed
                    }
                    info="Transcriptions importées"
                } catch(e:Exception) { info="Import impossible. Vérifie le fichier JSON des dialogues." }
                finally { running=false }
            }
        }
    }
    OutlinedButton({launcher.launch(arrayOf("*/*"))},enabled=!running) {Text("Importer les dialogues (.json)")}
    Detail(if(running) "Import en cours…" else "${vm.dialogues.size} pistes transcrites · $info")
}

@Composable fun Bookmarks(vm:Library,onImport:()->Unit,open:(Int)->Unit) {
    val s=vm.study
    var show by rememberSaveable {mutableStateOf(false)}
    val list=remember(s.revision){s.bookmarks()}
    if(list.isEmpty()) return
    TextButton({show=!show}){Text("Marque-pages · ${list.size}")}
    if(show) list.forEach { (id,page)->
        val course=vm.courses.find {it.id==id && page in it.pages.indices}
        TextButton({
            if(course==null) onImport()
            else {vm.save(course,page);open(id)}
        }) {Text("Leçon $id · Page ${page+1}"+if(course==null) " · Réimporter" else "")}
    }
}

@Composable fun Tools(vm:Library,course:Course,page:Int,track:String) {
    val s=vm.study
    val ref="${course.id}:$page"
    var dialog by rememberSaveable {mutableStateOf("")}
    var front by rememberSaveable {mutableStateOf("")}
    var back by rememberSaveable {mutableStateOf("")}
    var origin by rememberSaveable {mutableStateOf("")}
    var added by remember {mutableStateOf(false)}
    val marked=remember(s.revision){s.text("bookmark:$ref")=="1"}
    val note=remember(s.revision){s.text("note:$ref")}
    val roman=remember(s.revision){s.text("roman","0")=="1"}
    fun newCard(value:String) {
        front=value.take(300);back="";origin=track;dialog="card";added=false
    }
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        TextButton({s.save("bookmark:$ref",if(marked) "0" else "1")}) {Text(if(marked) "★ Retirer" else "☆ Marquer")}
        TextButton({dialog="note"}) {Text(if(note.isEmpty()) "Note" else "Voir ma note")}
        TextButton({newCard("")}) {Text(if(added) "✓ Carte ajoutée" else "+ Carte")}
        if(track.isNotEmpty()) TextButton({dialog="script"}) {Text("Dialogue · $track")}
    }
    if(dialog.isEmpty()) return
    AlertDialog(onDismissRequest={dialog=""},
        title={Text(when(dialog) {
            "script"->"Dialogue · $track"
            "note"->"Note · Page ${page+1}"
            "remove"->"Supprimer cette note ?"
            else->"Créer une carte"
        })},
        text={
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when(dialog) {
                    "note"->{
                        OutlinedTextField(note,{s.save("note:$ref",it.take(10000))},minLines=4,label={Text("Enregistrement automatique")})
                        if(note.isNotEmpty()) TextButton({dialog="remove"}) {Text("Supprimer")}
                    }
                    "script"->{
                        val lines=vm.dialogues[track]
                        if(lines==null) Detail("Transcription absente. Importe les dialogues dans Cours. Certaines pistes ne contiennent pas de dialogue.")
                        else {
                            Row { Checkbox(roman,{s.save("roman",if(it)"1" else "0")});Text("Romaji",Modifier.padding(top=12.dp)) }
                            if(roman) Detail("Lecture indicative · romanisation automatique à partir de la leçon 3.")
                            for((jp,latin) in lines) {
                                Text(jp)
                                if(roman) Detail(latin)
                                TextButton({newCard(jp.substringAfter('：').trim())}) {Text("+ Carte")}
                                HorizontalDivider()
                            }
                        }
                    }
                    "card"->{
                        OutlinedTextField(front,{front=it.take(300)},label={Text("Recto")})
                        OutlinedTextField(back,{back=it.take(300)},label={Text("Verso")})
                        if(s.custom.any {it.jp==front.trim()}) Detail("Cette carte existe déjà.")
                    }
                }
            }
        },
        confirmButton={
            when(dialog) {
                "remove"->TextButton({s.save("note:$ref","");dialog=""}){Text("Supprimer")}
                "card"->TextButton({
                    if(s.custom.none {it.jp==front.trim()}) {
                        s.add(front.trim(),back.trim(),"$ref:$origin")
                        added=true
                    }
                    dialog=""
                },enabled=front.isNotBlank() && back.isNotBlank() && s.custom.none {it.jp==front.trim()}) {Text("Ajouter")}
                else->TextButton({dialog=""}){Text("Fermer")}
            }
        },
        dismissButton={if(dialog=="remove" || dialog=="card") TextButton({dialog=if(dialog=="remove") "note" else ""}){Text("Annuler")}}
    )
}
