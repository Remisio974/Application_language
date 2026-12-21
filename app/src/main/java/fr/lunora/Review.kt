package fr.lunora

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import kotlin.math.*

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*

@Composable fun Review(s:Study,now:LocalDateTime,version:Int,task:Task?=null) {
    var moment by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(now) { while(true) {moment=System.currentTimeMillis();delay(10000)} }
    val pending=remember(moment,version,s.pins,s.week){s.pending(moment)}
    var filter by rememberSaveable {mutableStateOf("Tout")}
    val available=if(task!=null) s.remaining(task) else pending.filter {filter=="Tout" || it.group==filter}
    val c=available.firstOrNull()
    val rate=s.number("retention",90)
    var settings by rememberSaveable {mutableStateOf(false)}
    Sheet {
        Title("Révisions")
        Detail("${available.size} disponibles · ${s.number("new"+s.today)} nouvelles vues aujourd’hui")
        val decks=listOf("Tout")+s.entries.map {it.group}.distinct()
        if(task==null) Options(decks,decks.indexOf(filter)){filter=decks[it]}
        if(c==null) Panel {
            Title("À jour pour cette sélection")
            val next=s.states.values.minOfOrNull {it.due}
            if(next!=null && next>moment) Detail("Prochaine échéance · "+Instant.ofEpochMilli(next).atZone(ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM à HH:mm")))
            Detail("Les mots et kanji du programme arrivent automatiquement. Ajoute les autres fiches depuis les exercices. Les limites du jour sont communes aux paquets.")
        } else key(c.id) {
            var show by rememberSaveable {mutableStateOf(false)}
            Panel {
                Detail(c.group+" · "+if(c.id in s.states)"Révision" else "Nouvelle carte")
                if(c.group=="Perso") {
                    val ref=s.text("origin:"+c.jp).split(':')
                    if(ref.size>=2) Detail("Leçon "+ref[0]+" · Page "+((ref[1].toIntOrNull()?:0)+1)+" · "+ref.getOrNull(2).orEmpty())
                }
                Text(c.jp,fontSize=if(c.jp.length>8)22.sp else 32.sp,lineHeight=38.sp)
                if(!show) Button({show=true}) {Text("Afficher la réponse")}
                else {
                    if(!c.kana && c.group !in listOf("Perso","Grammaire")) Detail(c.sound)
                    Title(c.fr)
                    if(c.group!="Grammaire") Sound(s,c.speech)
                    val labels=listOf("À revoir","Difficile","Bien","Facile")
                    for(pair in 0..1) Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        for(g in (pair*2+1)..(pair*2+2)) {
                            val m=Fsrs.schedule(s.states[c.id],g,moment,rate)
                            val interval=if(g==1)"1 min" else "${(m.due-m.last)/86400000} j"
                            OutlinedButton({
                                if(if(task!=null) s.remaining(task).firstOrNull()?.id==c.id else s.pending(System.currentTimeMillis()).any {it.id==c.id})
                                    s.mark(c,Fsrs.schedule(s.states[c.id],g,System.currentTimeMillis(),rate),task)
                            },Modifier.weight(1f),contentPadding=PaddingValues(7.dp)) {
                                Column(horizontalAlignment=Alignment.CenterHorizontally){ Text(labels[g-1]);Text(interval,fontSize=12.sp) }
                            }
                        }
                    }
                }
            }
        }
        if(task!=null) return@Sheet
        TextButton({settings=!settings}) {Text("Limites et mémorisation")}
        if(settings) Panel {
            Stepper("Nouvelles / jour",s.number("maxNew",7),0,50){s.save("maxNew",it.toString())}
            Stepper("Révisions / jour",s.number("maxDue",80),10,300,10){s.save("maxDue",it.toString())}
            Stepper("Rétention (%)",rate,70,97){s.save("retention",it.toString())}
            Detail("FSRS-6 · À revoir dans une minute. Les autres intervalles évoluent selon tes notes.")
        }
        Personal(s)
    }
}

@Composable private fun Personal(s:Study) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var front by rememberSaveable {mutableStateOf("")}
    var back by rememberSaveable {mutableStateOf("")}
    var message by remember {mutableStateOf("")}
    var visible by rememberSaveable {mutableStateOf(false)}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/tab-separated-values")) { uri->
        if(uri!=null) scope.launch {
            val rows=s.entries.filter {it.id in s.pins || it.id in s.states || it.group=="Perso"}
            message=withContext(Dispatchers.IO) {
                runCatching {
                    requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).bufferedWriter().use { out->
                        rows.forEach { c->out.appendLine(c.jp+"\t"+c.fr) }
                    }
                    "${rows.size} cartes exportées."
                }.getOrDefault("Impossible d’écrire le fichier.")
            }
        }
    }
    val load=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri->
        if(uri!=null) scope.launch {
            val rows=withContext(Dispatchers.IO) {
                runCatching {
                    requireNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().useLines { lines->
                        lines.filterNot {it.isBlank() || it.startsWith("#")}.take(2001).map {line->
                            val a=line.trimStart('\uFEFF').split('\t')
                            require(a.size>=2 && a.take(2).all {it.isNotBlank() && it.length<=300})
                            a[0].trim() to a[1].trim()
                        }.toList().also {require(it.size in 1..2000)}
                    }
                }.getOrNull()
            }
            if(rows==null) message="Le fichier doit contenir 1 à 2 000 lignes TSV, recto puis verso."
            else {
                val fresh=rows.distinctBy {it.first}.filter { pair->s.custom.none {it.jp==pair.first}}
                s.importRows(fresh)
                message="${fresh.size} cartes ajoutées, doublons ignorés."
            }
        }
    }
    Link("Mes cartes · ${s.custom.size}","Créer ou échanger des cartes TSV","cards"){visible=!visible}
    if(visible) Panel {
        OutlinedTextField(front,{front=it.take(300).replace('\t',' ')},label={Text("Recto")},singleLine=true)
        OutlinedTextField(back,{back=it.take(300).replace('\t',' ')},label={Text("Verso")},singleLine=true)
        Button({s.add(front.trim(),back.trim());front="";back="";message="Carte enregistrée."},enabled=front.isNotBlank() && back.isNotBlank()) {
            Text(if(s.custom.any {it.jp==front.trim()})"Modifier le verso" else "Créer la carte")
        }
        Detail("TSV · UTF-8 · 2 colonnes recto et verso. Export des cartes ajoutées ou déjà étudiées, sans historique.")
        TextButton({load.launch(arrayOf("*/*"))}) {Text("Importer un TSV")}
        TextButton({export.launch("Lunora-cartes.tsv")}) {Text("Exporter en TSV")}
        Detail(message)
        s.custom.takeLast(10).reversed().forEach {c->TextButton({front=c.jp;back=c.fr}) {Text(c.jp+" · "+c.fr)}}
    }
}
