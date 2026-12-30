package app.formkit.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CountdownTest {
    @Test
    fun `starts at the original, only falls, and ends exactly on the finished size`() {
        val steps = (0..20).map { countdown(3_400_000, 20_480, it / 20f) }
        assertEquals(3_400_000, steps.first())
        assertEquals(20_480, steps.last())
        assertTrue(steps.zipWithNext().all { (a, b) -> b <= a })
    }
}
