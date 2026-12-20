package fr.lunora

import java.io.File
import java.time.LocalDate
import org.junit.Test
import org.junit.Assert.*

class LearningTest {
    private val catalog=Catalog {File("src/main/assets/$it.tsv").readLines()}
    private val day=86400000L
    @Test fun calendarBoundaries() {
        val today=LocalDate.of(2028,2,29)
        for(i in 0..220) assertEquals((1+i/7).coerceAtMost(26),weekNumber(today.toEpochDay(),today.plusDays(i.toLong())))
        assertEquals(26,catalog.weeks.size)
        assertEquals((1..26).toList(),catalog.texts.map {it[0].toInt()})
    }
    @Test fun cardsAndStrokes() {
        assertEquals(catalog.all.size,catalog.byId.size)
        assertEquals(506,catalog.words.size)
        val paths=File("src/main/assets/strokes.tsv").readLines().associate { it.substringBefore('\t') to it.split('\t').drop(1) }
        assertEquals(256,paths.size)
        for(c in catalog.base) {
            assertTrue(c.week in 1..26)
            assertTrue(c.fr.isNotBlank())
            if(c.group=="Kanji") assertTrue(catalog.words.keys.any { c.jp in it })
            if(c.group!="Mot" && c.jp.length==1) {
                val strokes=paths.getValue(c.jp)
                assertTrue(strokes.isNotEmpty() && strokes.all {it.startsWith("M")})
            }
        }
        for(k in listOf("Hiragana","Katakana")) assertEquals(104,catalog.base.count {it.group==k})
    }
    @Test fun quizzes() {
        for(c in catalog.base) for(i in 0..1) {
            val q=catalog.quiz(c,i)
            assertEquals(4,q.choices.distinct().size)
            assertEquals(1,q.choices.count { it==q.answer })
        }
        for(t in catalog.texts) assertTrue(t[4] in catalog.words)
        assertEquals((5..26).toSet(),catalog.grammar.map {it.first().toInt()}.toSet())
        for(i in catalog.grammar.indices) {
            val q=catalog.grammarQuiz(i)
            if(q.order) assertEquals(q.answer.split(' ').sorted(),q.choices.sorted())
            else assertEquals(1,q.choices.count {it==q.answer})
        }
    }
    @Test fun fsrsReference() {
        // py-fsrs 6.3.4, no fuzz or learning steps. Again uses a local 1-minute step.
        val expected=listOf(2.3065,10.964332335820698,72.70885751885321,3.3684176692135432,3.3684176692135432)
        var m:Memory?=null
        listOf(0 to 3,2 to 3,12 to 4,40 to 1,40 to 2).forEachIndexed { i,(n,g)->
            val result=Fsrs.schedule(m,g,n*day,90)
            assertEquals(expected[i],result.stability,.000001)
            assertEquals(listOf(2*day,11*day,73*day,60000L,3*day)[i],result.due-result.last)
            m=result
        }
        assertEquals(8.01160550311,m!!.difficulty,.00001)
    }
    @Test fun retentionAndRating() {
        assertTrue(Fsrs.schedule(null,4,0,95).due < Fsrs.schedule(null,4,0,80).due)
        for(g in 1..4) {
            var m=Fsrs.schedule(null,g,0,90)
            repeat(100) {
                m=Fsrs.schedule(m,g,m.due,90)
                assertTrue(m.stability.isFinite() && m.due>m.last && m.difficulty in 1.0..10.0)
            }
        }
    }
    @Test fun dueAndPinned() {
        val word=catalog.words.getValue("私")
        val kana=catalog.base.last()
        val map=mapOf(word.id to Fsrs.schedule(null,1,0,90))
        val now=queue(catalog.all,map,setOf(kana.id),1,60000,7,5)
        assertEquals(8,now.size)
        assertEquals(word,now.first())
        assertEquals(kana,now[1])
        assertTrue(queue(catalog.all,map,emptySet(),1,59999,0,80).isEmpty())
        assertTrue(queue(catalog.all,map,emptySet(),1,60000,0,0).isEmpty())
    }
}
