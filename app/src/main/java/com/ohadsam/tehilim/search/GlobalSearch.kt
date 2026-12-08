package com.ohadsam.tehilim.search

import com.ohadsam.tehilim.bookmarks.Bookmark
import com.ohadsam.tehilim.domain.HebrewNumerals
import com.ohadsam.tehilim.domain.PSALMS_COUNT
import com.ohadsam.tehilim.domain.PsalmVerseCounts
import com.ohadsam.tehilim.favorites.Favorite
import com.ohadsam.tehilim.favorites.Person
import com.ohadsam.tehilim.favorites.PersonKind
import com.ohadsam.tehilim.favorites.summarizeChapters
import com.ohadsam.tehilim.share.SharePackage

/** Group of a result; the declaration order is the display order. */
enum class HitKind { CHAPTER, SCREEN, FAVORITE, PERSON, BOOKMARK, REMINDER, SHARE }

sealed interface HitTarget {
    data class Route(val route: String) : HitTarget

    data class Chapter(val chapter: Int, val verse: Int = 0) : HitTarget

    data class Favorite(val id: Long) : HitTarget

    data class Person(val id: Long) : HitTarget
}

data class GlobalHit(val kind: HitKind, val title: String, val subtitle: String, val target: HitTarget)

/** A screen or setting reachable from the app: [aliases] are extra words that should find it ("מצב כהה" → settings). */
class ScreenEntry(val title: String, val aliases: String, val route: String, val subtitle: String = "")

class ReminderEntry(val id: Long, val title: String, val subtitle: String)

class GlobalIndex(
    val screens: List<ScreenEntry> = emptyList(),
    val favorites: List<Favorite> = emptyList(),
    val persons: List<Person> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val reminders: List<ReminderEntry> = emptyList(),
    val shares: List<SharePackage> = emptyList(),
)

/** A query that names a chapter (and maybe a verse): "כג", "23", "פרק קי״ט", "תהילים כג:ד". [strong] = the query said so explicitly. */
data class ChapterQuery(val chapter: Int, val verse: Int, val strong: Boolean)

/**
 * Search over everything the user can reach in the app except verse text (that has its own, heavier [PsalmSearch]):
 * chapters by number / Hebrew letters, screens and settings, favorites, people, bookmarks, reminders and share lists.
 * Matching ignores nikud and final-letter forms and needs every word of the query to appear.
 */
object GlobalSearch {
    private val chapterWords = setOf("פרק", "תהילים", "תהלים", "מזמור", "psalm", "psalms", "chapter")

    fun parseChapter(query: String): ChapterQuery? {
        val parts = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        val strong = parts.first().lowercase() in chapterWords
        val rest = (if (strong) parts.drop(1) else parts).joinToString(" ")
        if (rest.isBlank()) return null
        val (chapterText, verseText) = rest.split(':', limit = 2).let { it[0] to it.getOrNull(1) }
        val chapter = number(chapterText)?.takeIf { it in 1..PSALMS_COUNT } ?: return null
        val verse = verseText?.let(::number)?.takeIf { it in 1..PsalmVerseCounts.of(chapter) } ?: 0
        if (verseText != null && verse == 0) return null
        return ChapterQuery(chapter, verse, strong || chapterText.all(Char::isDigit))
    }

    /** Digits, or Hebrew letters written the way numbers are ("כג", "ק״ל"): ordinary words such as "גיבוי" are not read as 31. */
    private fun number(s: String): Int? {
        val t = s.trim()
        t.toIntOrNull()?.let { return it }
        val clean = t.filterNot { it == '"' || it == '\'' || it == '״' || it == '׳' }
        val n = HebrewNumerals.fromHebrew(clean)?.takeIf { it in 1..999 } ?: return null
        return n.takeIf { HebrewNumerals.toHebrew(it, punctuation = false) == clean }
    }

    fun words(query: String): List<String> = PsalmSearch.normalize(query).text.split(' ').filter { it.isNotBlank() }

    fun matches(haystack: String, words: List<String>): Boolean {
        if (words.isEmpty()) return false
        val h = PsalmSearch.normalize(haystack).text
        return words.all { h.contains(it) }
    }

    /** 0 = the title starts with the first query word (best), 1 = elsewhere. */
    private fun rank(title: String, words: List<String>): Int = if (PsalmSearch.normalize(title).text.startsWith(words.first())) 0 else 1

    fun search(query: String, index: GlobalIndex, limitPerKind: Int = 8): List<GlobalHit> {
        val words = words(query)
        if (words.isEmpty()) return emptyList()
        val out = ArrayList<GlobalHit>()

        parseChapter(query)?.let { c ->
            val label = chapterTitle(c.chapter)
            out += GlobalHit(HitKind.CHAPTER, label, if (c.verse > 0) "פסוק ${HebrewNumerals.toHebrew(c.verse)}" else "", HitTarget.Chapter(c.chapter, c.verse))
        }
        fun <T> add(kind: HitKind, items: List<T>, text: (T) -> String, hit: (T) -> GlobalHit) {
            items.filter { matches(text(it), words) }
                .sortedBy { rank(text(it), words) }
                .take(limitPerKind)
                .mapTo(out) { hit(it) }
        }
        add(HitKind.SCREEN, index.screens, { "${it.title} ${it.aliases}" }) {
            GlobalHit(HitKind.SCREEN, it.title, it.subtitle, HitTarget.Route(it.route))
        }
        add(HitKind.FAVORITE, index.favorites, { f -> "${f.name} ${summarizeChapters(f.chapters)} ${personNames(f, index.persons)}" }) { f ->
            GlobalHit(HitKind.FAVORITE, f.name, summarizeChapters(f.chapters), HitTarget.Favorite(f.id))
        }
        add(HitKind.PERSON, index.persons, { "${it.name} ${it.motherName.orEmpty()} ${kindLabel(it.kind)}" }) {
            GlobalHit(HitKind.PERSON, it.displayName(), kindLabel(it.kind), HitTarget.Person(it.id))
        }
        add(HitKind.BOOKMARK, index.bookmarks, { "${it.label} ${it.snippet} ${it.note.orEmpty()}" }) {
            GlobalHit(HitKind.BOOKMARK, it.label, it.note?.takeIf(String::isNotBlank) ?: it.snippet, HitTarget.Chapter(it.chapter, it.verse))
        }
        add(HitKind.REMINDER, index.reminders, { "${it.title} ${it.subtitle}" }) {
            GlobalHit(HitKind.REMINDER, it.title, it.subtitle, HitTarget.Route("reminders"))
        }
        add(HitKind.SHARE, index.shares, { s -> "${s.title} ${s.parts.joinToString(" ") { it.label }} ${s.personName.orEmpty()}" }) {
            GlobalHit(HitKind.SHARE, it.title, if (it.isDivision) "חלוקה ל-${it.parts.size} חלקים" else "רשימה לשיתוף", HitTarget.Route("share"))
        }
        // An explicit chapter query ("פרק כג") leads; a bare Hebrew word that merely parses as a numeral ("אל") goes last.
        val chapterHit = out.firstOrNull { it.kind == HitKind.CHAPTER }
        val strong = parseChapter(query)?.strong == true
        return if (chapterHit != null && !strong) out.filterNot { it === chapterHit } + chapterHit else out
    }

    fun chapterTitle(chapter: Int) = "תהילים ${HebrewNumerals.toHebrew(chapter)}"

    private fun kindLabel(kind: PersonKind) = if (kind == PersonKind.REFUAH) "לרפואה" else "לעילוי נשמת"

    private fun personNames(f: Favorite, persons: List<Person>) = persons.filter { it.id in f.personIds }.joinToString(" ") { it.name }
}
