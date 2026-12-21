package fr.lunora

import android.app.Application
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.*
import java.time.LocalDate

class Study(app:Application,private val p:Section) {
    val route=mutableStateListOf("menu")
    fun go(page:String) { route.add(page) }
    fun back() { if(route.size>1) route.removeAt(route.lastIndex) }
    fun root(page:String="menu") { route.clear(); route.add("menu"); if(page!="menu") go(page) }
    var round by mutableStateOf(Round("",emptyList()))
    fun test(title:String,list:List<Question>) { round=Round(title,list); go("quiz") }
    val data=Catalog { n->app.assets.open("$n.tsv").bufferedReader().use { it.readLines() } }
    val curves by lazy { app.assets.open("strokes.tsv").bufferedReader().useLines { lines->
        lines.associate { line->line.substringBefore('\t') to line.split('\t').drop(1) }
    } }

    var revision by mutableIntStateOf(0)
    val today get()=LocalDate.now()
    var start by mutableLongStateOf(p.getLong("start",today.toEpochDay()))
    var week:Int
        get()=weekNumber(start,today)
        set(n) {
            start=today.toEpochDay()-(n-1)*7L
            p.edit().putLong("start",start).apply()
        }
    fun text(k:String,default:String="")=p.getString(k,default)
    fun save(k:String,v:String) { p.edit().putString(k,v).apply(); revision++ }
    fun number(k:String,d:Int=0)=text(k).toIntOrNull()?:d
    fun journalEdit(date:String,value:String,task:Task?) {
        val edit=p.edit().putString("journal$date",value)
        if(task!=null && value.isNotBlank() && value!=text("journal$date")) edit.putString(task.key,"done")
        edit.apply()
        revision++
    }
    fun writtenCount()=p.all.keys.count { it.startsWith("written:") }
    fun journal()=p.all.filterKeys { it.startsWith("journal") }.map { it.key.drop(7) to it.value.toString() }.filter {it.second.isNotBlank()}.sortedByDescending {it.first}
    fun goal(n:Int)=text("goal$n",data.weeks[n-1])
    fun lesson(n:Int)=number("lesson$n",((n-1)*18/26)+1)
    val states=mutableStateMapOf<String,Memory>()
    var pins by mutableStateOf(p.getStringSet("pins",emptySet()).orEmpty().toSet())
    var custom by mutableStateOf(listOf<Entry>())
    val entries get()=data.all+custom
    fun importRows(rows:List<Pair<String,String>>) {
        val cards=rows.map { Entry("Perso",it.first,it.first,it.second,week) }
        custom=custom+cards
        pins=pins+cards.map {it.id}
        val editor=p.edit().putStringSet("pins",pins)
        cards.forEach {editor.putString("custom:"+it.jp,it.fr)}
        editor.apply()
    }
    fun bookmarks()=p.all.filter { (k,v)->k.startsWith("bookmark:") && v=="1" }.keys.mapNotNull {
        val fields=it.split(':')
        runCatching { fields[1].toInt() to fields[2].toInt() }.getOrNull()
    }.sortedWith(compareBy({ it.first },{ it.second }))
    fun add(front:String,back:String,origin:String?=null) {
        val c=Entry("Perso",front,front,back,week)
        val rest=custom.filterNot { it.id==c.id }
        custom=rest+c
        pins=pins+c.id
        val edit=p.edit().putString("custom:$front",back).putStringSet("pins",pins)
        if(origin!=null) edit.putString("origin:$front",origin)
        edit.apply()
        revision++
    }
    fun pin(c:Entry) {
        pins=pins+c.id
        p.edit().putStringSet("pins",pins).apply()
    }
    fun pending(now:Long)=queue(entries,states,pins,week,now,
        number("maxNew",7)-number("new$today"),number("maxDue",80)-number("due$today"))
    fun mark(c:Entry,m:Memory,task:Task?=null) {
        val day=task?.day?:today.toString()
        val key=if(c.id in states)"due$day" else "new$day"
        val hit="recall$day"
        val e=p.edit().putString("m:"+c.id,listOf(m.stability,m.difficulty,m.last,m.due,m.seen,m.grade).joinToString("|"))
            .putString(key,(number(key)+1).toString())
            .putString("worked:"+c.id,today.toEpochDay().toString())
            .putString("log:"+m.last,"${c.id}\t${m.grade}\t${m.due}")
        if(m.seen>1 && m.grade>1) e.putString(hit,(number(hit)+1).toString())
        val activeBatch=task?:Task(today.toString(),0).takeIf {text(it.key)=="open" && remaining(it).any { row->row.id==c.id }}
        if(activeBatch!=null) {
            val task=activeBatch
            val rest=remaining(task).map {it.id}-c.id
            e.putString(task.key+":cards",org.json.JSONArray(rest).toString())
            if(rest.isEmpty()) e.putString(task.key,"done")
        }
        e.apply()
        states[c.id]=m
        revision++
    }
    fun answer(id:String,ok:Boolean) {
        val e=p.edit()
        for(k in listOf("total","total$today","tries:$id")) e.putString(k,(number(k)+1).toString())
        if(ok) for(k in listOf("correct","correct$today","right:$id")) e.putString(k,(number(k)+1).toString())
        e.putString("run:$id",if(ok)(number("run:$id")+1).toString() else "0")
            .putString("worked:$id",today.toEpochDay().toString()).apply()
        revision++
    }
    fun missed(id:String)=number("tries:$id")>0 && number("run:$id")==0
    fun mastered(c:Entry)=number("run:"+c.id)>=3 || states[c.id]?.let { it.seen>=2 && it.grade>=3 && it.stability>=7 }==true
    var voice by mutableStateOf("Initialisation de la voix…")
    private var engine:TextToSpeech?=null
    fun speak(s:String) {
        if(voice.isEmpty() && engine?.speak(s,TextToSpeech.QUEUE_FLUSH,null,"lunora")==TextToSpeech.ERROR)
            voice="La lecture audio a échoué. Vérifie la voix japonaise Android."
    }
    fun stop() { engine?.stop() }
    fun close() { engine?.shutdown();engine=null }
    init {
        if(!p.contains("start")) p.edit().putLong("start",start).apply()
        for((k,v) in p.all) {
            if(k.startsWith("m:")) {
                val m=v.toString().split('|')
                states[k.drop(2)]=Memory(m[0].toDouble(),m[1].toDouble(),m[2].toLong(),m[3].toLong(),m[4].toInt(),m[5].toInt())
            }
            if(k.startsWith("custom:")) custom=custom+Entry("Perso",k.drop(7),k.drop(7),v.toString(),1)
        }
        engine=runCatching { TextToSpeech(app) { status->
            android.os.Handler(app.mainLooper).post {
                val t=engine
                val local=if(status==TextToSpeech.SUCCESS) runCatching { t?.voices?.firstOrNull {
                    it.locale.language=="ja" && !it.isNetworkConnectionRequired &&
                        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
                } }.getOrNull() else null
                voice=if(local!=null && t?.setVoice(local)==TextToSpeech.SUCCESS) {
                    t?.setSpeechRate(.85f); ""
                } else "Installe une voix japonaise hors ligne dans Android puis relance Lunora."
            }
        } }.getOrElse { voice="Synthèse vocale indisponible sur cet appareil.";null }
    }
}
