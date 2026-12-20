package fr.lunora
import org.junit.Assert.*
import org.junit.Test

class AppearanceTest {
    @Test fun autoSwitchesAtSixAndEighteen() {
        assertEquals((6..17).toList(),(0..23).filterNot { Appearance.AUTO.isDark(it) })
    }
    @Test fun fixedOverridesClock() {
        for(hour in 0..23) {
            assertTrue(Appearance.DARK.isDark(hour))
            assertFalse(Appearance.LIGHT.isDark(hour))
        }
    }
}
