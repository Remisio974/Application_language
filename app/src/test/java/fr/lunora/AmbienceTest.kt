package fr.lunora
import org.junit.Assert.assertEquals
import org.junit.Test

class AmbienceTest {
    @Test fun followsLocalTime() {
        val expected = List(6){Ambience.NIGHT}+List(5){Ambience.DAWN}+List(7){Ambience.DAY}+List(6){Ambience.NIGHT}
        assertEquals(expected,(0..23).map { Ambience.at(it,true) })
    }
    @Test fun fixedModeIsDarkAllDay() {
        for(hour in 0..23) assertEquals(Ambience.NIGHT,Ambience.at(hour,false))
    }
}
