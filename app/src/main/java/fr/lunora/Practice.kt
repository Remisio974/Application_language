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

class Round(val title:String,val questions:List<Question>) {
    var position by mutableIntStateOf(0)
    var score by mutableIntStateOf(0)
    var choice by mutableStateOf("")
    var ordered by mutableStateOf(listOf<Int>())
    var finished by mutableStateOf(false)
    val errors=mutableListOf<Question>()
}

fun Study.exam():List<Question> {
    val items=listOf("Hiragana","Katakana","Mot","Kanji").flatMap { group->
        data.base.filter {it.group==group}.shuffled().take(5).map {data.quiz(it)}
    }
    val reading=data.phrases.shuffled().take(4).map { c->
        Question(c.id,c.jp,c.fr,(data.phrases.filterNot {it==c}.shuffled().take(3).map {it.fr}+c.fr).shuffled(),c.sound)
    }
    return (items+reading+data.grammar.indices.shuffled().take(8).map {data.grammarQuiz(it)}).shuffled()
}

@Composable fun Quiz(s:Study,r:Round) {
    if(r.questions.isEmpty()) { Sheet {Title("Aucune question disponible");Detail("Essaie un autre groupe de fiches.")};return }
    if(r.finished) {
        Sheet {
            Title(r.title)
            Panel {
                Text("${r.score} / ${r.questions.size}",fontSize=34.sp)
                Detail(if(r.errors.isEmpty()) "Bravo, toutes les réponses sont correctes !" else "${r.errors.size} réponses à retravailler.")
                if(r.errors.isNotEmpty()) Button({s.round=Round(r.title,r.errors.shuffled())}) {Text("Revoir les erreurs")}
                OutlinedButton({s.back()}) {Text("Terminer")}
            }
            r.errors.forEach { q->Panel {Text(q.prompt);Title(q.answer);Detail(q.hint)} }
        }
        return
    }
    val q=r.questions[r.position]
    val answered=r.choice.isNotEmpty()
    fun submit(value:String) {
        if(r.choice.isNotEmpty()) return
        r.choice=value
        val ok=value==q.answer
        if(ok) r.score++ else r.errors.add(q)
        s.answer(q.id,ok)
    }
    LaunchedEffect(r,r.position) { if(q.audio.isNotEmpty()) s.speak(q.audio) }
    key(r,r.position) {
        Sheet {
            Detail("${r.title} · ${r.position+1} / ${r.questions.size}")
            LinearProgressIndicator(progress={(r.position+1f)/r.questions.size},modifier=Modifier.fillMaxWidth())
            Panel {
                Title(q.prompt)
                if(q.audio.isNotEmpty()) Sound(s,q.audio)
                if(q.order) {
                    val phrase=r.ordered.joinToString(" ") {q.choices[it]}
                    Text(phrase.ifBlank {"Touche les segments dans l’ordre."})
                    if(!answered) {
                        q.choices.forEachIndexed { i,t-> OutlinedButton({r.ordered=r.ordered+i},enabled=i !in r.ordered) {Text(t)} }
                        TextButton({r.ordered=emptyList()}) { Text("Effacer") }
                        Button({submit(phrase)},enabled=r.ordered.size==q.choices.size){Text("Valider")}
                    }
                } else if(!answered) {
                    q.choices.forEach { option->OutlinedButton({submit(option)},Modifier.fillMaxWidth()){Text(option,fontSize=18.sp)} }
                }
            }
            if(answered) Panel {
                Title(if(q.answer==r.choice)"✓ Bien joué !" else "À revoir")
                if(q.answer!=r.choice) Detail("Ta réponse · "+r.choice)
                Text(q.answer,fontWeight=FontWeight.Bold)
                Detail(q.hint)
                s.data.byId[q.id]?.let {Pin(s,it)}
                Button({
                    if(r.position==r.questions.lastIndex) {
                        r.finished=true
                        s.save("lastTest",s.today.toString()+" · "+r.title+" · "+r.score+"/"+r.questions.size)
                        val testNo=s.number("tests")+1
                        s.save("test:$testNo",s.text("lastTest"))
                        s.save("tests",testNo.toString())
                    } else {r.position++;r.choice="";r.ordered=emptyList()}
                }) {Text(if(r.position==r.questions.lastIndex)"Voir le résultat" else "Suivant")}
            }
        }
    }
}

@Composable fun Grammar(s:Study) {
    val topics=s.data.grammar.groupBy {it[1]}
    LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item {
            Title("Grammaire et conjugaison")
            Detail("Choisis un thème ou mélange les notions déjà abordées.")
            val unlocked=s.data.grammar.indices.filter {s.data.grammar[it][0].toInt()<=s.week}
            if(unlocked.isNotEmpty()) Button({s.test("Révision de grammaire",unlocked.shuffled().take(10).map {s.data.grammarQuiz(it)})}) {Text("Réviser jusqu’à la semaine ${s.week}")}
        }
        items(topics.keys.toList()) { topic->
            val indexes=s.data.grammar.indices.filter {s.data.grammar[it][1]==topic}
            Link(topic,"Dès la semaine "+s.data.grammar[indexes.first()][0]+" · "+indexes.size+" exercice(s)") {
                s.test(topic,indexes.shuffled().map {s.data.grammarQuiz(it)})
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun Reading(s:Study,n:Int,task:Task?=null) {
    val t=s.data.texts[n-1]
    val phrase=s.data.phrases[n-1]
    var ruby by rememberSaveable { mutableStateOf(s.number("ruby",1)==1) }
    var reveal by rememberSaveable {mutableStateOf(false)}
    var token by rememberSaveable {mutableStateOf(t[4])}
    val date=task?.day?:s.today.toString()
    var note by rememberSaveable(date) {mutableStateOf(s.text("journal$date"))}
    val forms=mapOf("来ました" to "来る","起きます" to "起きる","食べます" to "食べる","行きます" to "行く",
        "読みます" to "読む","飲みません" to "飲む","飲みます" to "飲む","見ました" to "見る","楽しかった" to "楽しい",
        "休みます" to "休む","食べたい" to "食べる","食べて" to "食べる","行きません" to "行く","乗ります" to "乗る",
        "働かない" to "働く","出ません" to "出る","撮ります" to "撮る","聞いて" to "聞く","買います" to "買う",
        "行きました" to "行く","書きました" to "書く","会いましょう" to "会う","行きたい" to "行く","見たい" to "見る","飲みたい" to "飲む")
    Sheet {
        Title(t[1])
        Panel {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Furigana",Modifier.weight(1f))
                Switch(ruby,{ruby=it;s.save("ruby",if(it)"1" else "0")})
            }
            FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                t[2].split(" ").forEach { w->
                    val jp=w.substringAfter(':')
                    val form=forms[jp]?:jp
                    val known=form in s.data.words
                    Column(Modifier.clickable(enabled=known){token=form}.padding(vertical=4.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                        if(ruby) Text(if(':' in w) w.substringBefore(':') else " ",fontSize=11.sp,lineHeight=14.sp)
                        Text(jp,fontSize=22.sp,lineHeight=30.sp,color=if(known)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            Detail("Touche un mot en couleur pour voir sa fiche.")
            Sound(s,phrase.sound)
            TextButton({reveal=!reveal}) { Text(if(reveal)"Masquer le français" else "Traduire") }
            if(reveal) Text(t[3])
            Pin(s,phrase)
        }
        s.data.words[token]?.let { c->
            Panel {
                Text(c.jp+" · "+c.sound+" · "+c.fr)
                Pin(s,c)
                TextButton({s.go("card:"+c.id)}) {Text("Fiche et tracé")}
            }
        }
        Panel {
            Title("Mon carnet")
            if(remember(task,s.revision){task!=null && s.done(task)}) Detail("Activité terminée · Enregistré")
            Detail("Recopie une phrase ou écris quelques lignes en japonais. Une page par jour, enregistrée sur ce téléphone.")
            OutlinedTextField(note,{note=it;s.journalEdit(date,it,task)},Modifier.fillMaxWidth(),minLines=3,label={Text(date)})
            var history by remember {mutableStateOf(false)}
            TextButton({history=!history}) {Text("Pages précédentes")}
            if(history) {
                val past=s.journal().filter { it.first!=date }
                if(past.isEmpty()) Detail("Pas encore d’autre page.")
                past.forEach { (day,body)->Detail(day);Text(body) }
            }
        }
        if(n<26) Link("Texte suivant",s.data.texts[n][1]) {s.go("read:"+(n+1))}
    }
}

@Composable fun Progress(s:Study,now:LocalDateTime,start:(String,List<Question>)->Unit) {
    val rev=s.revision
    val day=now.toLocalDate()
    val total=s.number("total")
    val recent=remember(rev,day) {s.entries.filter {s.number("worked:"+it.id).toLong() in day.toEpochDay()-6..day.toEpochDay()}}
    val missed=s.data.all.filter {s.missed(it.id)}
    fun questions(list:List<Entry>)=list.shuffled().take(20).map { c->
        if(c.group=="Phrase" || c.group=="Perso") {
            val others=s.entries.filter { (it.group==c.group || c.group=="Perso" && it.group=="Mot") && it.fr!=c.fr}.shuffled().take(3).map {it.fr}
            Question(c.id,c.jp,c.fr,(others+c.fr).distinct().shuffled(),c.sound)
        } else s.data.quiz(c)
    }
    Sheet {
        Title("Mes progrès")
        Panel {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("Semaine ${s.week} sur 26",fontWeight=FontWeight.Bold)
                    LinearProgressIndicator(progress={s.week/26f},modifier=Modifier.fillMaxWidth())
                    Detail(s.goal(s.week))
                }
                Nolu(Modifier.width(88.dp))
            }
            for(g in listOf("Hiragana","Katakana","Kanji","Mot","Grammaire","Phrase")) {
                val group=s.data.all.filter {it.group==g}
                val count=group.count(s::mastered)
                Text((when(g){"Mot"->"Vocabulaire";"Phrase"->"Lecture";else->g})+" · $count / ${group.size}")
                LinearProgressIndicator(progress={count.toFloat()/group.size},modifier=Modifier.fillMaxWidth())
            }
            Detail("Maîtrise estimée après 3 réponses justes de suite ou au moins 2 notes de révision avec stabilité de 7 jours et dernière note Bien ou Facile.")
        }
        Panel {
            Title("Quiz et révisions")
            Text(if(total>0)"${s.number("correct")*100/total} % de réussite · $total réponses" else "Aucun quiz terminé")
            Detail("${missed.size} erreurs à revoir · ${s.states.size} cartes étudiées")
            val reviewed=(0L..29L).sumOf {s.number("due"+day.minusDays(it))}
            val correct=(0L..29L).sumOf {s.number("recall"+day.minusDays(it))}
            if(reviewed>0) Text("Rappel sur 30 jours · ${correct*100/reviewed} % ($reviewed révisions)")
            val time=System.currentTimeMillis()
            Text("Échéances · ${s.states.values.count {it.due<=time}} maintenant")
            for((a,b) in listOf(0 to 1,1 to 7,7 to 30)) {
                val count=s.states.values.count {it.due>time+a*86400000L && it.due<=time+b*86400000L}
                Detail("Jours ${a+1} à $b · $count cartes")
            }
            if(missed.isNotEmpty()) Button({start("Mes erreurs",questions(missed))}) {Text("Revoir mes erreurs")}
        }
        Panel {
            Title("Activité de la semaine")
            val dates=(6L downTo 0L).map { day.minusDays(it) }
            val counts=dates.map { s.number("total$it")+s.number("new$it")+s.number("due$it") }
            val maxCount=counts.maxOrNull()?.coerceAtLeast(1) ?: 1
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                dates.forEachIndexed { index,date ->
                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally,
                        verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(counts[index].toString(),style=MaterialTheme.typography.labelSmall)
                        Box(Modifier.fillMaxWidth().height(80.dp),contentAlignment=Alignment.BottomCenter) {
                            Box(Modifier.fillMaxWidth(.65f).height((80f*counts[index]/maxCount).dp)
                                .background(MaterialTheme.colorScheme.primary,shape=RoundedCornerShape(6.dp)))
                        }
                        Text(date.format(java.time.format.DateTimeFormatter.ofPattern("EEE",java.util.Locale.FRENCH)),
                            style=MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Detail("Réponses aux quiz et passages en révision")
            for(i in 6L downTo 0L) {
                val date=day.minusDays(i)
                val label=date.format(java.time.format.DateTimeFormatter.ofPattern("EEE d",java.util.Locale.FRENCH))
                val attempts=s.number("total$date")
                val reviews=s.number("new$date")+s.number("due$date")
                Detail("$label · ${s.number("correct$date")}/$attempts en quiz · $reviews cartes")
            }
            Detail("${s.writtenCount()} signes tracés · ${s.journal().size} pages de carnet")
        }
        Title("Évaluations")
        Detail(s.text("lastTest","Aucun résultat pour le moment"))
        val tests=s.number("tests")
        if(tests>1) {
            var history by remember {mutableStateOf(false)}
            TextButton({history=!history}) { Text("Résultats précédents") }
            if(history) for(i in tests-1 downTo maxOf(1,tests-10)) Detail(s.text("test:$i"))
        }
        if(recent.isEmpty()) Detail("Réponds à un quiz ou note une carte pour préparer ton premier test hebdomadaire.")
        else Link("Test du samedi","${recent.size} fiches travaillées sur 7 jours · 20 questions maximum") {
            start("Test hebdomadaire",questions(recent))
        }
        Link("Test des deux alphabets","20 questions · Bilan du mois 1") {
            start("Test kana",listOf("Hiragana","Katakana").flatMap {g->s.data.base.filter {it.group==g}.shuffled().take(10).map {s.data.quiz(it)}})
        }
        Link("Bilan de semaine 26","32 questions de niveau débutant · entraînement non officiel") {start("Bilan général",s.exam())}
    }
}
