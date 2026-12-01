package com.agarthavision.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordStrengthTest {

    private fun level(new: String, current: String = "") = passwordStrength(new, current).level

    @Test
    fun `an empty password has no strength and no met tips`() {
        val strength = passwordStrength("", "old")

        assertEquals(PasswordStrengthLevel.NONE, strength.level)
        assertEquals(0, strength.level.segments)
        assertFalse(strength.hasMinLength)
        assertFalse(strength.hasLettersAndDigits)
        assertFalse(strength.differsFromCurrent)
    }

    @Test
    fun `levels climb with length, mix and extras`() {
        assertEquals(PasswordStrengthLevel.WEAK, level("abc"))
        assertEquals(PasswordStrengthLevel.FAIR, level("abcdefgh"))
        assertEquals(PasswordStrengthLevel.GOOD, level("abcdefg1"))
        assertEquals(PasswordStrengthLevel.STRONG, level("abcdefgh1234"))
        assertEquals(PasswordStrengthLevel.STRONG, level("abcdefg1!"))
    }

    @Test
    fun `a password equal to the current one does not differ`() {
        assertFalse(passwordStrength("abcdefg1", "abcdefg1").differsFromCurrent)
        assertTrue(passwordStrength("abcdefg1", "abcdefg2").differsFromCurrent)
    }
}
