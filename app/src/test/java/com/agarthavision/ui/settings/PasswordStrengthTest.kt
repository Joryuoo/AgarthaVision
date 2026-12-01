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
        assertFalse(strength.hasLowerAndUpper)
        assertFalse(strength.hasNumber)
        assertFalse(strength.hasSymbol)
        assertFalse(strength.differsFromCurrent)
    }

    @Test
    fun `levels climb with each kind of character and need the minimum length`() {
        assertEquals(PasswordStrengthLevel.WEAK, level("abc"))
        assertEquals(PasswordStrengthLevel.WEAK, level("Ab1!"))
        assertEquals(PasswordStrengthLevel.WEAK, level("abcdefgh"))
        assertEquals(PasswordStrengthLevel.FAIR, level("abcdefg1"))
        assertEquals(PasswordStrengthLevel.GOOD, level("Abcdefg1"))
        assertEquals(PasswordStrengthLevel.STRONG, level("Abcdef1!"))
    }

    @Test
    fun `each requirement is reported on its own`() {
        val strength = passwordStrength("Abcdefg1!", "")

        assertTrue(strength.hasMinLength)
        assertTrue(strength.hasLowerAndUpper)
        assertTrue(strength.hasNumber)
        assertTrue(strength.hasSymbol)
        assertFalse(passwordStrength("abcdefg1!", "").hasLowerAndUpper)
        assertFalse(passwordStrength("Abcdefgh1", "").hasSymbol)
    }

    @Test
    fun `a password equal to the current one does not differ`() {
        assertFalse(passwordStrength("abcdefg1", "abcdefg1").differsFromCurrent)
        assertTrue(passwordStrength("abcdefg1", "abcdefg2").differsFromCurrent)
    }
}
