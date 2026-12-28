package com.elt7.pingestavel.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostValidatorTest {

    @Test
    fun acceptsPresetIpv4Addresses() {
        assertTrue(HostValidator.isValid("1.1.1.1"))
        assertTrue(HostValidator.isValid("8.8.8.8"))
        assertTrue(HostValidator.isValid("9.9.9.9"))
        assertTrue(HostValidator.isValid(" 1.1.1.1 "))
    }

    @Test
    fun acceptsIpv6AndBracketedIpv6() {
        assertTrue(HostValidator.isValid("2001:4860:4860::8888"))
        assertTrue(HostValidator.isValid("::1"))
        assertTrue(HostValidator.isValid("[2001:4860:4860::8888]"))
    }

    @Test
    fun acceptsDnsHostnames() {
        assertTrue(HostValidator.isValid("dns.google"))
        assertTrue(HostValidator.isValid("one.one.one.one"))
        assertTrue(HostValidator.isValid("cloudflare-dns.com"))
    }

    @Test
    fun rejectsWhitespaceAndShellMetacharacters() {
        assertFalse(HostValidator.isValid("1.1.1.1; rm -rf /"))
        assertFalse(HostValidator.isValid("8.8.8.8 && id"))
        assertFalse(HostValidator.isValid("host with spaces"))
        assertFalse(HostValidator.isValid("$(whoami)"))
        assertFalse(HostValidator.isValid("`id`"))
        assertFalse(HostValidator.isValid("1.1.1.1|cat"))
        assertFalse(HostValidator.isValid("evil.com/path"))
        assertFalse(HostValidator.isValid("http://1.1.1.1"))
    }

    @Test
    fun rejectsEmptyAndMalformedHosts() {
        assertFalse(HostValidator.isValid(null))
        assertFalse(HostValidator.isValid(""))
        assertFalse(HostValidator.isValid("   "))
        assertFalse(HostValidator.isValid("-bad.com"))
        assertFalse(HostValidator.isValid("bad-.com"))
        assertFalse(HostValidator.isValid("999.1.1.1"))
        assertFalse(HostValidator.isValid("1.1.1"))
        assertFalse(HostValidator.isValid("..example.com"))
    }
}
