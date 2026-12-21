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

@Composable fun Title(s:String)=Text(s,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
@Composable fun Detail(s:String)=Text(s,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
@Composable fun Panel(body:@Composable ColumnScope.()->Unit) {
    Surface(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.surfaceContainer,shape=RoundedCornerShape(20.dp),border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp),content=body)
    }
}
@Composable fun Link(title:String,detail:String,icon:String="book",click:()->Unit) {
    Surface(onClick=click,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceContainer,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) { Glyph(icon) }
            Column(Modifier.weight(1f)) {
                Text(title,fontWeight=FontWeight.Bold)
                if(detail.isNotEmpty()) Detail(detail)
            }
            Glyph("arrow")
        }
    }
}
@Composable fun Sheet(content:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
}
@Composable fun Options(names:List<String>,index:Int,select:(Int)->Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        names.forEachIndexed { i,name->FilterChip(index==i,{select(i)},{Text(name)}) }
    }
}
@Composable fun Sound(s:Study,jp:String) {
    if(s.voice.isEmpty()) OutlinedButton({s.speak(jp)}) { Glyph("audio");Text("  Écouter") }
    else Detail(s.voice)
}

@Composable fun Classroom(s:Study,now:LocalDateTime,home:()->Unit,lesson:(Int)->Unit) {
    val page=s.route.last()
    val n=page.substringAfter(':',"").toIntOrNull()?:s.week
    val version=s.revision
    DisposableEffect(page) { onDispose { s.stop() } }
    Column(Modifier.fillMaxSize()) {
        if(page!="menu") TextButton({if(page.startsWith("daily:")) home() else s.back()},Modifier.padding(start=10.dp)) { Text("‹  Retour") }
        key(page) {
            when(page.substringBefore(':')) {
                "daily" -> Task.parse(page)?.let { task->
                    if(task.index==0) Review(s,now,version,task)
                    else Reading(s,s.number(task.key+":week",s.week),task)
                }
                "plan" -> Plan(s,lesson,version)
                "deck" -> Deck(s,page.substringAfter(':'),version)
                "card" -> CardView(s,page.substringAfter(':'))
                "draw" -> Writing(s,page.substringAfter(':'))
                "quiz" -> Quiz(s,s.round)
                "review" -> Review(s,now,version)
                "grammar" -> Grammar(s)
                "read" -> Reading(s,n)
                "library" -> LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    item { Title("Lecture et écriture") }
                    items(s.data.texts) { t-> Link(t[1],"Semaine "+t[0],"pen") { s.go("read:"+t[0]) } }
                }
                else -> Sheet {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Text("Exercices",fontWeight=FontWeight.Bold,style=MaterialTheme.typography.headlineMedium,modifier=Modifier.weight(1f))
                        Nolu(Modifier.width(85.dp))
                    }
                    Link("Semaine ${s.week} sur 26",s.goal(s.week),"book") { s.go("plan") }
                    Link("Révisions du jour","${s.pending(System.currentTimeMillis()).size} cartes disponibles","repeat"){s.go("review")}
                    val tiles=listOf(Triple("あ","Hiragana","deck:Hiragana"),Triple("ア","Katakana","deck:Katakana"),
                        Triple("月","Kanji","deck:Kanji"),Triple("言","Vocabulaire","deck:Mot"),
                        Triple("文","Grammaire","grammar"),Triple("本","Lecture et écriture","library"))
                    tiles.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            pair.forEach { (sign,title,route) ->
                                Surface(onClick={s.go(route)},modifier=Modifier.weight(1f).heightIn(min=112.dp),
                                    shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surfaceContainer,
                                    border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) {
                                    Column(Modifier.padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally,
                                        verticalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterVertically)) {
                                        Text(sign,fontSize=38.sp,color=MaterialTheme.colorScheme.primary)
                                        Text(title,fontWeight=FontWeight.Medium,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                                    }
                                }
                            }
                        }
                    }
                    Detail("Tracés adaptés de KanjiVG © Ulrich Apel · CC BY-SA 3.0 · kanjivg.tagaini.net · @madcat/kanjivg 5.0.0. Planification FSRS-6 © Open Spaced Repetition, MIT.")
                    var show by remember { mutableStateOf(false) }
                    TextButton({show=!show}) { Text("Licences des ressources") }
                    if(show) {
                        val assets=androidx.compose.ui.platform.LocalContext.current.assets
                        for(f in listOf("KanjiVG","FSRS")) Detail(remember(f){assets.open("$f-LICENSE.txt").bufferedReader().use {it.readText()}})
                    }
                }
            }
        }
    }
}

@Composable private fun Plan(s:Study,lesson:(Int)->Unit,version:Int) {
    var focus by rememberSaveable { mutableIntStateOf(s.week) }
    val list=rememberLazyListState(if(s.week==1) 0 else s.week)
    LazyColumn(state=list,contentPadding=PaddingValues(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item { Title("Programme de 26 semaines"); Detail("Début le ${LocalDate.ofEpochDay(s.start).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))} · Semaine ${s.week}") }
        items(26) { i->
            val n=i+1
            val active=n==s.week
            if(focus!=n) Link((if(active)"En cours · " else "")+"Semaine $n",s.goal(n)) { focus=n }
            else Panel {
                Title("Semaine $n"+if(active)" · En cours" else "")
                var goal by rememberSaveable(n) { mutableStateOf(s.goal(n)) }
                var course by rememberSaveable(n) { mutableIntStateOf(s.lesson(n)) }
                var route by rememberSaveable(n) { mutableIntStateOf(s.number("route$n",when(n) {
                    1,2->0;3,4->1;5->2;6,7,23->3;8,13->5;in 9..20->4;26->7;else->6
                })) }
                val modules=listOf("Hiragana","Katakana","Kanji","Mots","Grammaire","Révisions","Lecture","Évaluation")
                val routes=listOf("deck:Hiragana","deck:Katakana","deck:Kanji","deck:Mot","grammar","review","read:$n")
                Detail(s.goal(n))
                Button({
                    if(route==7) s.test("Bilan",s.exam()) else s.go(routes[route])
                }) {Text("Commencer · "+modules[route])}
                OutlinedButton({lesson(course)}) { Text("Irodori · Leçon $course") }
                TextButton({s.go("read:$n")}) {Text("Lecture · "+s.data.texts[i][1])}
                if(n<=4) TextButton({
                    val pool=s.data.base.filter {it.kana && (n==4 || it.week==n)}
                    s.test("Kana · S$n",pool.shuffled().sortedByDescending { s.missed(it.id) }.take(if(n==4)20 else 10).map {s.data.quiz(it)})
                }) {Text(if(n==4)"Bilan des deux alphabets" else "Quiz des kana de la semaine")}
                if(n>=5) TextButton({ s.test("Entraînement S$n",s.data.grammar.indices.filter { s.data.grammar[it][0].toInt()==n }.map {s.data.grammarQuiz(it)}) }) {Text("Grammaire de la semaine")}
                if(!active) TextButton({ s.week=n }) {Text("Définir comme semaine actuelle")}
                var edit by remember {mutableStateOf(false)}
                TextButton({edit=!edit}) {Text("Modifier le programme")}
                if(edit) {
                    OutlinedTextField(goal,{goal=it},label={Text("Objectif")})
                    Options(modules,route){route=it}
                    Stepper("Leçon",course,1,18){course=it}
                    Button({s.save("goal$n",goal.trim());s.save("lesson$n",course.toString());s.save("route$n",route.toString());edit=false},enabled=goal.isNotBlank()) {Text("Enregistrer")}
                }
                TextButton({focus=0}) {Text("Replier")}
            }
        }
    }
}

@Composable fun Stepper(label:String,value:Int,min:Int,max:Int,step:Int=1,change:(Int)->Unit) {
    Row(verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f))
        IconButton({change((value-step).coerceAtLeast(min))},enabled=value>min){Text("−",fontSize=22.sp)}
        Text("$value")
        IconButton({change((value+step).coerceAtMost(max))},enabled=value<max){Text("+",fontSize=22.sp)}
    }
}

@Composable private fun Deck(s:Study,group:String,version:Int) {
    var search by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val all=remember {s.data.base.filter {it.group==group}}
    val kana=all.first().kana
    val options=if(kana)listOf("Base","Voisés","Combinés","Tout","Erreurs") else listOf("Tout","Semaine","Erreurs")
    val pool=remember(search,mode,version,s.week) {
        val subset=when {
            mode==options.lastIndex->all.filter {s.missed(it.id)}
            kana && mode==0->all.take(46)
            kana && mode==1->all.subList(46,71)
            kana && mode==2->all.drop(71)
            !kana && mode==1->all.filter {it.week==s.week}
            else->all
        }
        subset.filter { c->listOf(c.jp,c.fr,c.sound).any {it.contains(search.trim(),true)} }
    }
    val list=rememberLazyListState()
    LazyColumn(state=list,contentPadding=PaddingValues(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        item {
            Title(if(group=="Mot") "Vocabulaire" else group)
            OutlinedTextField(search,{search=it},Modifier.fillMaxWidth(),singleLine=true,label={Text("Rechercher dans les fiches")})
            Options(options,mode){mode=it}
            Detail("${pool.size} fiches · ${pool.count(s::mastered)} maîtrisées")
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                val modes=if(kana)listOf("Lecture","Romaji","Écoute") else listOf("Sens","Japonais")
                modes.forEachIndexed { i,name->
                    val eligible=if(i!=2) pool else pool.filter {it.fr !in listOf("di","du","wo")}
                    Button({s.test(name,eligible.shuffled().sortedByDescending { s.missed(it.id) }.take(10).map {s.data.quiz(it,i)})},
                        enabled=eligible.isNotEmpty() && (i!=2 || s.voice.isEmpty())) {Text(name)}
                }
            }
            if(kana && s.voice.isNotEmpty()) Detail(s.voice)
            if(kana && mode==1) Detail("Pour distinguer les signes, di et du représentent ぢ et づ, généralement prononcés ji et zu.")
            if(pool.isEmpty()) Detail("Aucune fiche pour ce filtre.")
        }
        if(kana) items(pool.chunked(5)) { row->
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                row.forEach { c-> Surface(onClick={s.go("card:"+c.id)},modifier=Modifier.weight(1f),shape=RoundedCornerShape(14.dp),
                    color=MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.padding(vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                        Text(c.jp,fontSize=if(c.jp.length==1)26.sp else 18.sp)
                        Text(c.fr+(if(s.missed(c.id)) " !" else if(s.mastered(c)) " ✓" else ""),fontSize=12.sp,color=MaterialTheme.colorScheme.primary)
                    }
                } }
                repeat(5-row.size){Spacer(Modifier.weight(1f))}
            }
        } else items(pool,key={it.id}) { c->Link(c.jp+(if(s.mastered(c)) " ✓" else ""),c.sound+" · "+c.fr){s.go("card:"+c.id)} }
    }
}

@Composable private fun CardView(s:Study,id:String) {
    val c=s.data.byId[id]?:return
    Sheet {
        Panel {
            Detail(c.group+" · Semaine "+c.week)
            Text(c.jp,fontSize=40.sp,lineHeight=48.sp)
            if(!c.kana) Text(c.sound,fontSize=20.sp)
            Title(c.fr)
            Sound(s,c.speech)
            Pin(s,c)
            c.jp.filter {it.toString() in s.curves}.toSet().forEach { ch->
                OutlinedButton({s.go("draw:$ch")}) {Glyph("pen");Text("  Tracer $ch")}
            }
        }
        if(c.group=="Kanji") {
            Title("Exemples")
            s.data.words.values.filter { c.jp in it.jp }.take(6).forEach { word->
                Link(word.jp,word.sound+" · "+word.fr) {s.go("card:"+word.id)}
            }
        }
    }
}
@Composable fun Pin(s:Study,c:Entry) {
    val added=c.id in s.pins || c.id in s.states
    Button({s.pin(c)},enabled=!added) { Text(if(added)"Dans les révisions" else "Ajouter aux révisions") }
}
