package fr.lunora
import org.junit.Test
import org.junit.Assert.*

class SessionTest {
    @Test fun dayIsolation() {
        for(i in 0..3) {
            val a=Task("2026-12-21",i)
            assertEquals(a,Task.parse(a.route))
            assertNotEquals(a.key,a.copy(day="2026-12-22").key)
        }
        assertNull(Task.parse("review"))
        assertNull(Task.parse("daily:bad:1"))
    }
    @Test fun nextAudio() {
        val sound=listOf(Zone(emptyList(),listOf("01-01")))
        val pages=listOf(emptyList(),sound,emptyList(),sound,emptyList())
        assertEquals(1,audioPage(pages,0))
        assertEquals(1,audioPage(pages,1))
        assertEquals(3,audioPage(pages,2))
        assertEquals(1,audioPage(pages,4))
        assertNull(audioPage(listOf(emptyList()),0))
    }
}
