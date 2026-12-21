package fr.lunora
import org.junit.Test
import org.junit.Assert.*

class LaunchTest {
    @Test fun revealBeforeFade() {
        val reveal=(0..INTRO_MS).map { moonOpacity(it.toFloat()) }
        assertEquals(0f,reveal.first(),0f)
        assertEquals(.5f,reveal[REVEAL_END_MS/2],.001f)
        assertTrue(reveal.zipWithNext().all { (a,b)->b>=a })
        assertTrue(reveal.drop(REVEAL_END_MS).all { it==1f })
        assertEquals(1f,introOpacity(FADE_START_MS.toFloat()),0f)
        assertEquals(0f,introOpacity(INTRO_MS.toFloat()),0f)
    }

    @Test fun smoothHoldAndExit() {
        assertTrue(INTRO_MS>=2800)
        assertTrue(FADE_START_MS-REVEAL_END_MS>=800)
        val frames=(0..INTRO_MS).map { it.toFloat() }
        val opacity=frames.map(::introOpacity)
        val scale=frames.map(::moonScale)
        assertTrue(opacity.zipWithNext().all { (a,b)->b<=a && a-b<.003f })
        assertTrue(scale.zipWithNext().all { (a,b)->b>=a && b-a<.001f })
        assertTrue(scale.drop(REVEAL_END_MS).all { it==1f })
        assertEquals(.5f,introOpacity((FADE_START_MS+INTRO_MS)/2f),.001f)
    }
}
