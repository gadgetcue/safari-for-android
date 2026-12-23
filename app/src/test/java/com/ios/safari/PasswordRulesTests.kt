package com.ios.safari

import com.ios.safari.data.PasswordRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordRulesTests {
    @Test
    fun savingTwiceForOneUserUpdatesIt() {
        val once = PasswordRules.save(emptyList(), "www.example.com", "a", "one")
        val twice = PasswordRules.save(once, "example.com", "a", "two")
        assertEquals(1, twice.size)
        assertEquals("two", twice[0].password)
    }

    @Test
    fun otherSitesAreNeverOffered() {
        val all = PasswordRules.save(emptyList(), "example.com", "a", "one")
        assertTrue(PasswordRules.forHost(all, "login.example.com").isEmpty())
        assertTrue(PasswordRules.forHost(all, "example.com.evil.net").isEmpty())
        assertEquals(1, PasswordRules.forHost(all, "www.example.com").size)
    }

    @Test
    fun strongPasswordsAreThreeGroupsOfSix() {
        val made = PasswordRules.strongPassword()
        assertEquals(20, made.length)
        assertEquals(3, made.split('-').size)
        assertTrue(made.any { it.isDigit() } && made.any { it.isUpperCase() })
    }
}
