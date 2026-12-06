// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserMessagesTest {
    @Test
    fun networkFailuresReadAsNetworkFailures() {
        assertEquals(
            "No connection. Check the network and try again.",
            friendlyFailure("java.net.UnknownHostException: Unable to resolve host"),
        )
        assertEquals(
            "No connection. Check the network and try again.",
            friendlyFailure("timeout"),
        )
    }

    @Test
    fun siteChecksAndChangedLoginsGetTheirOwnCopy() {
        assertTrue(friendlyFailure("Just a moment... challenge-platform").contains("checking the browser"))
        assertTrue(friendlyFailure("403 invalid_boot_token").contains("changed its login"))
        assertTrue(friendlyFailure("HTTP 503").contains("having trouble"))
    }

    @Test
    fun providerCascadeCollapsesToAPlainSentence() {
        val raw = "All installed providers failed — " + "AniGato: blocked · ".repeat(12)
        assertEquals(
            "None of the sources have this episode. Try again in a moment.",
            friendlyFailure(raw),
        )
    }

    @Test
    fun unknownMessagesAreShortenedNotDropped() {
        val message = "x".repeat(500)
        assertEquals(160, friendlyFailure(message).length)
    }

    @Test
    fun accountFailuresKeepServerTextButHideTransportErrors() {
        assertEquals("Wrong password", userFailure(IllegalStateException("Wrong password"), "Sign-in failed"))
        assertEquals("Sign-in failed", userFailure(IllegalStateException(""), "Sign-in failed"))
        assertEquals(
            "No connection. Check the network and try again.",
            userFailure(java.net.UnknownHostException("Unable to resolve host \"api.example\""), "Sign-in failed"),
        )
        assertEquals(
            "No connection. Check the network and try again.",
            userFailure(RuntimeException("wrapped", java.net.SocketTimeoutException("timeout")), "Sign-in failed"),
        )
    }
}
