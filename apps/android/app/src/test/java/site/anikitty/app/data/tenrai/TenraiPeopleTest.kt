// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.tenrai

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TenraiPeopleTest {
    private val personJson = JSONObject(
        """
        {"mal_id":42,"url":"https://myanimelist.net/people/42/Minase_Haruto",
         "website_url":"http://www.example-agency.jp/minase",
         "images":{"jpg":{"image_url":"https://cdn.myanimelist.net/images/voiceactors/1/42.jpg"}},
         "name":"Minase, Haruto","given_name":"春人","family_name":"水瀬",
         "alternate_names":["Haru","Haru","null"],
         "birthday":"1986-04-12T00:00:00+00:00","favorites":61234,
         "about":"Hometown: Sendai, Miyagi\nBlood type: A\nProfile: Lantern Voice Office\nX: @minase_haru\nInstagram: minase.h\n\nHe debuted on stage in 2005 and moved to voice work.\nHe also sings.\n\n(Source: Example)",
         "anime":[{"position":"Theme Song Performance (OP)","anime":{"mal_id":7,"title":"Seven"}},
                  {"position":"theme song performance (ED)","anime":{"mal_id":7,"title":"Seven"}},
                  {"position":"Director","anime":{"mal_id":8,"title":"Eight"}}],
         "voices":[{"role":"Main","anime":{"mal_id":7,"title":"Seven","images":{"jpg":{"large_image_url":"https://cdn.myanimelist.net/a/7l.jpg"}}},
                    "character":{"mal_id":700,"name":"Kiri, Sora","images":{"jpg":{"image_url":"https://cdn.myanimelist.net/c/700.jpg"}}}},
                   {"role":"Supporting","anime":{"mal_id":9,"title":"Nine"},"character":{"mal_id":900,"name":"Ren"}},
                   {"role":"Main","anime":{"mal_id":0,"title":"Bad"},"character":{"mal_id":1,"name":"X"}}]}
        """.trimIndent(),
    )

    @Test
    fun parsesPersonWithNativeNameSiteAndCharacterIds() {
        val p = parseTenraiPerson(personJson)
        assertEquals(42, p.malId)
        assertEquals("水瀬春人", p.nativeName)
        assertEquals(listOf("Haru"), p.alternateNames)
        assertEquals("http://www.example-agency.jp/minase", p.websiteUrl)
        assertEquals("https://myanimelist.net/people/42/Minase_Haruto", p.profileUrl)
        assertEquals(2, p.roles.size)
        assertEquals(700, p.roles[0].characterMalId)
        assertEquals("https://cdn.myanimelist.net/a/7l.jpg", p.roles[0].animeImageUrl)
        assertEquals(3, p.staffRoles.size)
    }

    @Test
    fun nativeNameOnlyForNonLatinScripts() {
        assertNull(personNativeName("Smith", "John"))
        assertNull(personNativeName(null, ""))
        assertEquals("関智一", personNativeName("関", "智一"))
    }

    @Test
    fun aboutSplitsFactsProseAndDropsSource() {
        val about = parsePersonAbout(parseTenraiPerson(personJson).about)
        assertEquals(listOf("Hometown", "Blood type", "Profile", "X", "Instagram"), about.facts.map { it.label })
        assertEquals(1, about.prose.size)
        assertTrue(about.prose[0].startsWith("He debuted"))
        assertTrue(about.prose[0].endsWith("He also sings."))
        assertFalse(about.prose.any { it.contains("Source") })
        val details = personDetailFacts(about.facts)
        assertEquals(listOf("Hometown", "Blood type", "Agency"), details.map { it.label })
    }

    @Test
    fun longColonLinesStayProse() {
        val about = parsePersonAbout("Note: " + "x".repeat(120) + "\nShort: yes")
        assertEquals(listOf("Short"), about.facts.map { it.label })
        assertEquals(1, about.prose.size)
        assertTrue(parsePersonAbout(null).facts.isEmpty())
    }

    @Test
    fun linksAreSocialAndAgencyOnlyAndHttps() {
        val p = parseTenraiPerson(personJson)
        val links = personLinks(parsePersonAbout(p.about).facts, p.websiteUrl, p.profileUrl)
        assertEquals(listOf("Agency", "X", "Instagram", "MyAnimeList"), links.map { it.label })
        assertEquals("https://www.example-agency.jp/minase", links[0].url)
        assertEquals("Lantern Voice Office", links[0].detail)
        assertEquals("https://x.com/minase_haru", links[1].url)
        assertEquals("https://www.instagram.com/minase.h", links[2].url)
        assertTrue(links.all { it.url.startsWith("https://") })
        val junk = personLinks(listOf(PersonFact("X", "not a handle!"), PersonFact("YouTube", "https://www.youtube.com/@ok")), null, null)
        assertEquals(listOf("https://www.youtube.com/@ok"), junk.map { it.url })
    }

    @Test
    fun ageFromIsoBirthday() {
        val today = LocalDate.of(2026, 12, 5)
        assertEquals(40, personAge("1986-04-12T00:00:00+00:00", today))
        assertEquals(39, personAge("1986-12-06", today))
        assertEquals(50, personAge("1940-01-01", today, deathday = "1990-06-01"))
        assertNull(personAge(null, today))
        assertNull(personAge("garbage", today))
    }

    @Test
    fun nameKeysIgnoreOrderAccentsAndLongVowels() {
        assertEquals("Haruto Minase", personDisplayName("Minase, Haruto"))
        assertEquals(personNameKey("Seki, Tomokazu"), personNameKey("Tomokazu Seki"))
        assertEquals(personNameKey("Seki Tomokazu"), personNameKey("Tomokazu Seki"))
        assertEquals(personNameKey("Ōno, Kōichi"), personNameKey("Kouichi Oono"))
        assertFalse(personNameKey("Seki, Tomokazu") == personNameKey("Seki, Tomoko"))
        assertEquals("", personNameKey(null))
    }

    @Test
    fun samePersonNeedsNameAndBirthdayOrNative() {
        // Name + birthday.
        assertTrue(samePerson("Minase, Haruto", "1986-04-12T00:00:00+00:00", null, emptyList(), "Haruto Minase", "1986-04-12", emptyList()))
        // Name + native alias.
        assertTrue(samePerson("Minase, Haruto", null, "水瀬春人", emptyList(), "Haruto Minase", null, listOf("水瀬 春人")))
        // Native + birthday, romanized differently.
        assertTrue(samePerson("Minase, Haruto", "1986-04-12", "水瀬春人", emptyList(), "Minaze Harto", "1986-04-12", listOf("水瀬春人")))
        // Name only never merges.
        assertFalse(samePerson("Minase, Haruto", null, null, emptyList(), "Haruto Minase", null, emptyList()))
        // Name + different birthday.
        assertFalse(samePerson("Minase, Haruto", "1986-04-12", null, emptyList(), "Haruto Minase", "1990-01-01", emptyList()))
        // Birthday only.
        assertFalse(samePerson("Minase, Haruto", "1986-04-12", null, emptyList(), "Someone Else", "1986-04-12", emptyList()))
        // Alternate name on the MAL side matches.
        assertTrue(samePerson("Minase, Haruto", "1986-04-12", null, listOf("Haru Minase"), "Haru Minase", "1986-04-12", emptyList()))
    }

    @Test
    fun staffPositionsGroupByDistinctTitle() {
        val p = parseTenraiPerson(personJson)
        assertEquals("Theme Song Performance", normalizeStaffPosition("theme song performance (ED)"))
        assertEquals("Director of Photography".let { normalizeStaffPosition(it) }, "Director Of Photography")
        assertEquals("ADR Director", normalizeStaffPosition("ADR Director"))
        val groups = groupStaffPositions(p.staffRoles)
        assertEquals(StaffPositionCount("Theme Song Performance", 1), groups[0])
        assertEquals(StaffPositionCount("Director", 1), groups[1])
        val works = mergeStaffWorks(p.staffRoles)
        assertEquals(2, works.size)
        assertEquals(listOf("Theme Song Performance"), works[0].positions)
    }

    @Test
    fun yearsAndStudios() {
        val years = mapOf(1 to 2001, 2 to 2003, 3 to 2003, 4 to null)
        assertEquals(listOf(2001 to 1, 2002 to 0, 2003 to 2), countByYear(listOf(1, 2, 3, 4)) { years[it] })
        assertTrue(countByYear(listOf(1)) { years[it] }.isEmpty())
        val studios = mapOf(1 to listOf("A", "B"), 2 to listOf("A"), 3 to emptyList())
        assertEquals(listOf("A" to 2, "B" to 1), notableStudios(listOf(1, 2, 3, 3), { studios[it].orEmpty() }))
    }

    @Test
    fun roleFiltersKeepUnknownsUnlessFiltered() {
        val roles = parseTenraiPerson(personJson).roles
        val facts = mapOf(7 to RoleTitleFacts(year = 2020, format = "TV", popularity = 50, inLibrary = true, finished = true))
        val of = { id: Int -> facts[id] ?: RoleTitleFacts() }
        assertEquals(2, filterVoiceRoles(roles, RoleFilter(), of).size)
        assertEquals(listOf(7), filterVoiceRoles(roles, RoleFilter(role = "Main"), of).map { it.animeMalId })
        assertEquals(listOf(9), filterVoiceRoles(roles, RoleFilter(role = "supporting"), of).map { it.animeMalId })
        assertEquals(listOf(7), filterVoiceRoles(roles, RoleFilter(fromYear = 2019), of).map { it.animeMalId })
        assertEquals(listOf(7), filterVoiceRoles(roles, RoleFilter(libraryOnly = true), of).map { it.animeMalId })
        assertEquals(listOf(9), filterVoiceRoles(roles, RoleFilter(hideFinished = true), of).map { it.animeMalId })
        assertEquals(listOf(7), filterVoiceRoles(roles, RoleFilter(formats = setOf("TV")), of).map { it.animeMalId })
        assertEquals(listOf(7, 9), filterVoiceRoles(roles, RoleFilter(sort = RoleSort.Oldest), of).map { it.animeMalId })
        assertEquals(listOf(7, 9), filterVoiceRoles(roles, RoleFilter(sort = RoleSort.Newest), of).map { it.animeMalId })
        assertEquals(2, RoleFilter(role = "Main", libraryOnly = true).active)
    }

    @Test
    fun notableRolesPreferMainThenPopular() {
        val roles = listOf(
            TenraiVoiceRole(1, "A", null, "a", null, "Supporting"),
            TenraiVoiceRole(2, "B", null, "b", null, "Main"),
            TenraiVoiceRole(3, "C", null, "c", null, "Main"),
            TenraiVoiceRole(3, "C", null, "c2", null, "Main"),
        )
        val pop = mapOf(1 to 999, 2 to 10, 3 to 20)
        assertEquals(listOf(3, 2, 1), notableRoles(roles, { pop[it] }).map { it.animeMalId })
        assertEquals(listOf(3, 2), collaboratorScanTitles(roles, { pop[it] }, cap = 2))
    }

    private fun ch(vararg dubs: Pair<String, Int>) = TenraiCharacter(
        name = "c",
        role = "Main",
        japaneseVoiceActor = null,
        voices = dubs.map { (lang, id) -> TenraiDub(lang, TenraiVoiceActor(id, "VA$id", null)) },
    )

    @Test
    fun collaboratorsCountSharedTitlesOncePerTitle() {
        val casts = listOf(
            listOf(ch("Japanese" to 42, "English" to 5), ch("Japanese" to 2), ch("Japanese" to 2)),
            listOf(ch("Japanese" to 42), ch("Japanese" to 2), ch("Japanese" to 3)),
            listOf(ch("Japanese" to 3, "English" to 5), ch("Japanese" to 2)),
            listOf(ch("English" to 5)),
        )
        val all = topCollaborators(42, casts, language = "Japanese")
        assertEquals(listOf(2 to 3, 3 to 2), all.map { it.malId to it.sharedTitles })
        assertTrue(topCollaborators(42, casts).any { it.malId == 5 })
        assertEquals("Japanese", personDubLanguage(42, casts))
        assertNull(personDubLanguage(99, casts))
    }

    @Test
    fun historySummaryOnlyCountsOverlap() {
        val rows = listOf(
            PersonHistoryRow(7, 12, 24 * 60_000L, "COMPLETED"),
            PersonHistoryRow(9, 0, 0, "PLANNING"),
            PersonHistoryRow(100, 5, 1000, "CURRENT"),
        )
        val s = summarizePersonHistory(setOf(7, 9), rows)!!
        assertEquals(2, s.titlesInLibrary)
        assertEquals(1, s.titlesWatched)
        assertEquals(12, s.episodes)
        assertEquals(12 * 24 * 60_000L, s.watchMs)
        assertEquals(1, s.completed)
        assertNull(summarizePersonHistory(setOf(1), rows))
        assertEquals("Completed", libraryStatusLabel("COMPLETED"))
        assertEquals("Watched", libraryStatusLabel(null, 3))
        assertNull(libraryStatusLabel(null))
    }

    @Test
    fun picturesAndCharacterFullParse() {
        val pics = parseTenraiPictures("""{"data":[{"jpg":{"image_url":"https://cdn.myanimelist.net/p/1.jpg"}},{"jpg":{"image_url":"https://cdn.myanimelist.net/p/1.jpg"}},{"jpg":{}}]}""")
        assertEquals(listOf("https://cdn.myanimelist.net/p/1.jpg"), pics)
        assertTrue(parseTenraiPictures(null).isEmpty())
        val c = parseTenraiCharacterFull(
            JSONObject(
                """{"mal_id":700,"name":"Sora Kiri","name_kanji":"霧 空","nicknames":["Sky"],"about":"Age: 17\nHeight: 170 cm\n\nStory text.",
                "anime":[{"role":"Main","anime":{"mal_id":7,"title":"Seven"}}],
                "voices":[{"language":"Japanese","person":{"mal_id":42,"name":"Minase, Haruto","images":{"jpg":{"image_url":"https://cdn.myanimelist.net/v/42.jpg"}}}},
                          {"language":"English","person":{"mal_id":43,"name":"Doe, Jan","images":{"jpg":{"image_url":"https://cdn.myanimelist.net/images/questionmark_23.gif"}}}}]}""",
            ),
            700,
        )
        assertEquals("https://cdn.myanimelist.net/v/42.jpg", c.voices[0].personImageUrl)
        assertNull(c.voices[1].personImageUrl)
        assertEquals(listOf("Age", "Height"), parsePersonAbout(c.about).facts.map { it.label })
    }

    @Test
    fun peopleFullPagesCacheForAWeek() {
        assertEquals(7 * 24 * 3600L, tenraiTtlSeconds("/v1/people/42/full", null))
        assertEquals(7 * 24 * 3600L, tenraiTtlSeconds("/v1/characters/7/full", null))
        assertEquals(7 * 24 * 3600L, tenraiTtlSeconds("/v1/people/42/pictures", null))
        assertEquals(10 * 60L, tenraiTtlSeconds("/v1/people", "q=seki"))
    }
}
