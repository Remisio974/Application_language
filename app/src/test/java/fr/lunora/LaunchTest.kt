package fr.lunora
import org.junit.Test
import org.junit.Assert.*

class LaunchTest {
    @Test fun revealBeforeFade() {
        val reveal=(0..INTRO_MS).map { phase(it.toFloat(),0f,850f) }
        assertEquals(0f,reveal.first(),0f)
        assertEquals(.5f,reveal[425],.001f)
        assertTrue(reveal.zipWithNext().all { (a,b)->b>=a })
        assertTrue(reveal.drop(850).all { it==1f })
        assertEquals(0f,phase(1050f,1050f,INTRO_MS.toFloat()),0f)
        assertEquals(1f,phase(INTRO_MS.toFloat(),1050f,INTRO_MS.toFloat()),0f)
    }
}
