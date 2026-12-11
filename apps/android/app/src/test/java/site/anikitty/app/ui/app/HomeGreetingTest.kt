package site.anikitty.app.ui.app

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeGreetingTest {
    @Test
    fun greetingFollowsHourAndHidesEmails() {
        assertEquals("Good morning, Lukas", homeGreeting(8, "Lukas"))
        assertEquals("Good evening, Lukas", homeGreeting(20, " Lukas "))
        assertEquals("Late night, Lukas", homeGreeting(2, "Lukas"))
        assertEquals("Welcome back", homeGreeting(20, null))
        assertEquals("Welcome back", homeGreeting(20, "someone@example.com"))
    }

    @Test
    fun lineSaysWhatIsWaiting() {
        assertEquals("2 in progress · 5 airing today", homeGreetingLine(2, 5))
        assertEquals("5 airing today", homeGreetingLine(0, 5))
        assertEquals("Pick something to watch", homeGreetingLine(0, 0))
    }
}
