package fr.lunora

import kotlin.math.*
import java.time.LocalDate

data class Entry(val group:String,val jp:String,val sound:String,val fr:String,val week:Int) {
    val id get()="$group:$jp"
    val kana get()=group=="Hiragana" || group=="Katakana"
    val speech get()=sound.substringBefore('/')
}

data class Memory(val stability:Double,val difficulty:Double,val last:Long,val due:Long,val seen:Int,val grade:Int)

// FSRS-6, default weights. No random interval jitter, one minute on Again.
object Fsrs {
    private const val decay=-.1542
    private val factor=.9.pow(1/decay)-1
    private fun initial(g:Int)=6.4133-exp(.8334*(g-1))+1
    fun schedule(m:Memory?,g:Int,now:Long,retention:Int):Memory {
        require(g in 1..4 && retention in 70..97)
        var s=listOf(.212,1.2931,2.3065,8.2956)[g-1]
        var d=initial(g)
        if(m!=null) {
            val a=m.stability
            val b=m.difficulty
            val days=(now-m.last).coerceAtLeast(0)/86400000
            val r=(1+factor*days/a).pow(decay)
            d=.001*initial(4)+.999*(b-3.0194*(g-3)*(10-b)/9)
            s=when {
                days==0L -> a*(exp(.5425*(g-3+.0912))*a.pow(-.0658)).coerceAtLeast(if(g==1) 0.0 else 1.0)
                g==1 -> min(a/exp(.5425*.0912),1.4835*b.pow(-.0614)*((a+1).pow(.2629)-1)*exp((1-r)*1.6483))
                else -> a*(1+exp(1.8722)*(11-b)*a.pow(-.1666)*(exp((1-r)*.796)-1)*
                    when(g) {2->.6014;4->1.8729;else->1.0})
            }
        }
        s=s.coerceIn(.001,36500.0)
        val interval=(s/factor*((retention/100.0).pow(1/decay)-1)).roundToLong().coerceIn(1,36500)
        return Memory(s,d.coerceIn(1.0,10.0),now,now+if(g==1) 60000L else interval*86400000,(m?.seen?:0)+1,g)
    }
}

data class Question(val id:String,val prompt:String,val answer:String,val choices:List<String>,val hint:String,
                    val audio:String="",val order:Boolean=false)

class Catalog(read:(String)->List<String>) {
    val weeks=read("weeks")
    val texts=read("reading").map { it.split('|') }
    val grammar=read("grammar").map { it.split('|') }
    val base=read("cards").map {
        val c=it.split('\t')
        Entry(c[0],c[1],c[2],c[3],c[4].toInt())
    }
    val phrases=texts.map { t ->
        val tokens=t[2].split(' ')
        Entry("Phrase",tokens.joinToString(""){it.substringAfter(':')},tokens.joinToString(""){it.substringBefore(':')},t[3],t[0].toInt())
    }
    val rules=grammar.map { Entry("Grammaire",it[2],it[3].replace(" ",""),it[3]+" · "+it.last(),it[0].toInt()) }
    val all=base+phrases+rules
    val byId=all.associateBy { it.id }
    val words=base.filter { it.group=="Mot" }.associateBy { it.jp }
    fun grammarQuiz(i:Int):Question {
        val q=grammar[i]
        val order=q[4]=="*"
        val options=if(order) q[3].split(" ") else q.subList(3,7)
        return Question(rules[i].id,q[2],q[3],options.shuffled(),q.last(),order=order)
    }
    fun quiz(c:Entry,mode:Int=0):Question {
        if(c.group=="Grammaire") return grammarQuiz(rules.indexOf(c))
        val reverse=mode!=0
        val answer=if(reverse)c.jp else c.fr
        val pool=base.filter { it.group==c.group && it.fr!=c.fr && it.sound!=c.sound &&
            (mode!=2 || it.fr !in listOf("di","du","wo","ji","zu","o","e","he","wa","ha")) }
        val choices=(pool.shuffled().map {if(reverse) it.jp else it.fr}.distinct().take(3)+answer).shuffled()
        return Question(c.id,when(mode){2->"Quel caractère entends-tu ?";1->c.fr;else->c.jp},answer,
            choices,"${c.jp}  ·  ${if(c.kana) c.fr else c.sound+" · "+c.fr}",if(mode==2)c.speech else "")
    }
}

fun weekNumber(start:Long,today:LocalDate)=((today.toEpochDay()-start)/7+1).coerceIn(1,26).toInt()
fun queue(cards:List<Entry>,states:Map<String,Memory>,pinned:Set<String>,week:Int,now:Long,
          newLeft:Int,reviewLeft:Int):List<Entry> {
    val due=cards.filter { (states[it.id]?.due?:Long.MAX_VALUE)<=now }.sortedBy { states.getValue(it.id).due }
    val fresh=cards.filter { it.id !in states && (it.id in pinned || (it.week<=week && it.group in listOf("Mot","Kanji"))) }
        .sortedWith(compareBy<Entry> { it.id !in pinned }.thenBy { it.week }.thenBy { it.group!="Kanji" })
    return due.take(reviewLeft.coerceAtLeast(0))+fresh.take(newLeft.coerceAtLeast(0))
}
