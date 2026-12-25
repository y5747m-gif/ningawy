package com.faresblur.app

import com.faresblur.app.network.DomainMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainMatcherTest {

    private val matcher = DomainMatcher(
        listOf(
            "example.com",
            "*.wild.org",
            "www.leading.net",
            ".dotted.io",
            "xn--mgbh0fb.xn--kgbechtv",
            "notadomain",
        ),
    )

    @Test
    fun `matches exact host and subdomains`() {
        assertTrue(matcher.matches("example.com"))
        assertTrue(matcher.matches("media.example.com"))
        assertTrue(matcher.matches("a.b.c.example.com"))
        assertTrue(matcher.matches("EXAMPLE.COM"))
        assertTrue(matcher.matches("example.com."))
        assertTrue(matcher.matches("https://example.com/path?q=1"))
    }

    @Test
    fun `does not match lookalike hosts`() {
        assertFalse(matcher.matches("notexample.com"))
        assertFalse(matcher.matches("example.com.evil.net"))
        assertFalse(matcher.matches("example.co"))
    }

    @Test
    fun `normalises wildcard and leading dot rules`() {
        assertTrue(matcher.matches("wild.org"))
        assertTrue(matcher.matches("cdn.wild.org"))
        assertTrue(matcher.matches("dotted.io"))
        assertTrue(matcher.matches("sub.dotted.io"))
        assertTrue(matcher.matches("leading.net"))
        assertTrue(matcher.matches("x.leading.net"))
    }

    @Test
    fun `ignores invalid rules`() {
        assertEquals(5, matcher.size)
        assertFalse(matcher.matches("notadomain"))
        assertFalse(matcher.matches(""))
    }

    @Test
    fun `returns the winning rule`() {
        assertEquals("example.com", matcher.matchRule("img.example.com"))
    }

    @Test
    fun `converts idn hosts to punycode`() {
        assertEquals("xn--mgbh0fb.xn--kgbechtv", DomainMatcher.normalize("مثال.إختبار"))
    }

    @Test
    fun `empty matcher matches nothing`() {
        val empty = DomainMatcher()
        assertFalse(empty.matches("example.com"))
        assertEquals(0, empty.size)
    }
}
