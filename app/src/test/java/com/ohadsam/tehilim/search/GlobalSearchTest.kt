package com.ohadsam.tehilim.search

import com.ohadsam.tehilim.bookmarks.Bookmark
import com.ohadsam.tehilim.domain.PsalmRef
import com.ohadsam.tehilim.favorites.Favorite
import com.ohadsam.tehilim.favorites.Person
import com.ohadsam.tehilim.favorites.PersonKind
import com.ohadsam.tehilim.share.SharePackage
import com.ohadsam.tehilim.share.SharePart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalSearchTest {
    private val index = GlobalIndex(
        screens = listOf(
            ScreenEntry("הגדרות", "גודל גופן מצב כהה ערכת נושא גיבוי", "settings"),
            ScreenEntry("תזכורות", "התראות שעון", "reminders"),
        ),
        favorites = listOf(
            Favorite(id = 1, name = "בטחון ורגיעה", chapters = listOf(PsalmRef(23), PsalmRef(91))),
            Favorite(id = 2, name = "פלוני", chapters = listOf(PsalmRef(20)), personIds = listOf(7)),
        ),
        persons = listOf(Person(id = 7, name = "משה", motherName = "שרה", kind = PersonKind.REFUAH)),
        bookmarks = listOf(Bookmark(id = 3, chapter = 23, verse = 4, label = "גיא צלמות", snippet = "גם כי אלך בגיא", note = "לחיזוק")),
        reminders = listOf(ReminderEntry(5, "תהילים בבוקר", "כל יום 07:00")),
        shares = listOf(SharePackage(id = "ab", title = "חלוקה לרפואת משה", parts = listOf(SharePart("חלק 1 מתוך 2", "1-10"), SharePart("חלק 2 מתוך 2", "11-20")))),
    )

    private fun titles(q: String) = GlobalSearch.search(q, index).map { it.title }

    @Test
    fun parsesChapterQueries() {
        assertEquals(ChapterQuery(23, 0, true), GlobalSearch.parseChapter("23"))
        assertEquals(ChapterQuery(23, 0, false), GlobalSearch.parseChapter("כג"))
        assertEquals(ChapterQuery(119, 0, true), GlobalSearch.parseChapter("פרק קי״ט"))
        assertEquals(ChapterQuery(23, 4, true), GlobalSearch.parseChapter("תהילים כג:ד"))
        assertNull(GlobalSearch.parseChapter("151"))
        assertNull(GlobalSearch.parseChapter("23:9")) // chapter 23 has 6 verses
        assertNull(GlobalSearch.parseChapter("שלום"))
        assertNull(GlobalSearch.parseChapter(""))
    }

    @Test
    fun explicitChapterQueryLeadsButABareWordGoesLast() {
        val hits = GlobalSearch.search("פרק כג", index)
        assertEquals(HitKind.CHAPTER, hits.first().kind)
        assertEquals(HitTarget.Chapter(23, 0), hits.first().target)
        val bare = GlobalSearch.search("כג", index)
        assertEquals(HitKind.CHAPTER, bare.last().kind)
    }

    @Test
    fun findsScreensByTheirAliases() {
        assertEquals(listOf("הגדרות"), titles("מצב כהה"))
        assertEquals(listOf("הגדרות"), titles("גיבוי"))
        assertEquals(HitTarget.Route("settings"), GlobalSearch.search("גופן", index).single().target)
    }

    @Test
    fun findsFavoritesPeopleBookmarksRemindersAndShares() {
        val hits = GlobalSearch.search("משה", index)
        assertEquals(setOf(HitKind.FAVORITE, HitKind.PERSON, HitKind.SHARE), hits.map { it.kind }.toSet()) // favorite "פלוני" via its person
        assertTrue(GlobalSearch.search("צלמות", index).single().target == HitTarget.Chapter(23, 4))
        assertEquals("תהילים בבוקר", GlobalSearch.search("בבוקר", index).single().title)
        assertEquals(HitKind.SHARE, GlobalSearch.search("חלק 2", index).single().kind)
        assertEquals(HitTarget.Favorite(1), GlobalSearch.search("בטחון", index).single().target)
    }

    @Test
    fun ignoresNikudAndFinalLettersAndNeedsEveryWord() {
        assertEquals(listOf("בטחון ורגיעה"), titles("בִּטָּחוֹן"))
        assertTrue(titles("בטחון זמן").isEmpty())
        assertTrue(GlobalSearch.search("  ", index).isEmpty())
    }

    @Test
    fun titleMatchesComeBeforeLooseOnes() {
        val screens = GlobalIndex(
            screens = listOf(ScreenEntry("עוד", "תזכורות", "more"), ScreenEntry("תזכורות", "", "reminders")),
        )
        assertEquals(listOf("reminders", "more"), GlobalSearch.search("תזכורות", screens).map { (it.target as HitTarget.Route).route })
    }
}
