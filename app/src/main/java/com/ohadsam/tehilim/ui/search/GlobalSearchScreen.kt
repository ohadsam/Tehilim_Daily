package com.ohadsam.tehilim.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.ohadsam.tehilim.AppContainer
import com.ohadsam.tehilim.R
import com.ohadsam.tehilim.domain.PSALMS_COUNT
import com.ohadsam.tehilim.domain.PsalmChapter
import com.ohadsam.tehilim.favorites.FavoritesState
import com.ohadsam.tehilim.search.GlobalHit
import com.ohadsam.tehilim.search.GlobalIndex
import com.ohadsam.tehilim.search.GlobalSearch
import com.ohadsam.tehilim.search.HitKind
import com.ohadsam.tehilim.search.HitTarget
import com.ohadsam.tehilim.search.PsalmSearch
import com.ohadsam.tehilim.search.ReminderEntry
import com.ohadsam.tehilim.search.ScreenEntry
import com.ohadsam.tehilim.search.SearchHit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter

private const val VERSE_PREVIEW = 4

/** One search box for the whole app: chapters, verses, favorites, people, bookmarks, reminders, share lists, screens and settings. */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun GlobalSearchScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpen: (HitTarget) -> Unit,
    onOpenVerseSearch: (query: String) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var debounced by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<HitKind?>(null) }
    var library by remember { mutableStateOf<List<PsalmChapter>>(emptyList()) }
    var verseHits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    val focus = remember { FocusRequester() }

    val favState by container.favorites.state.collectAsState(initial = FavoritesState(emptyList(), emptyList()))
    val bookmarks by container.bookmarks.bookmarks.collectAsState(initial = emptyList())
    val reminders by container.reminders.reminders.collectAsState(initial = emptyList())
    val shares by container.sharedLists.items.collectAsState()
    val recent by container.searchHistory.recent.collectAsState()

    val fallbackReminder = stringResource(R.string.gs_reminder_default)
    val screens = screenEntries(context)
    val index = remember(favState, bookmarks, reminders, shares, screens, fallbackReminder) {
        GlobalIndex(
            screens = screens,
            favorites = favState.favorites,
            persons = favState.persons,
            bookmarks = bookmarks,
            reminders = reminders.map { r ->
                ReminderEntry(r.id, r.name ?: fallbackReminder, r.times.joinToString(" · ") { it.format(DateTimeFormatter.ofPattern("HH:mm")) })
            },
            shares = shares,
        )
    }

    LaunchedEffect(Unit) {
        focus.requestFocus()
        library = container.psalms.allCached()
    }
    LaunchedEffect(query) {
        delay(200) // debounce typing
        debounced = query
    }
    LaunchedEffect(debounced, library) {
        verseHits = withContext(Dispatchers.Default) { PsalmSearch.search(library, debounced, limit = 200) }
    }
    val hits = remember(debounced, index) { GlobalSearch.search(debounced, index) }

    fun open(target: HitTarget) {
        container.searchHistory.add(query)
        onOpen(target)
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.gs_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, stringResource(R.string.gs_clear)) }
                    }
                },
                shape = CircleShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { container.searchHistory.add(query) }),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }

        if (debounced.isBlank()) {
            Suggestions(recent, onPick = { query = it }, onClear = { container.searchHistory.clear() })
            return@Column
        }

        val kinds = HitKind.entries.filter { k -> hits.any { it.kind == k } }
        val showVerses = verseHits.isNotEmpty()
        if (kinds.size + (if (showVerses) 1 else 0) > 1) {
            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(filter == null, { filter = null }, { Text(stringResource(R.string.gs_all)) })
                kinds.forEach { k -> FilterChip(filter == k, { filter = if (filter == k) null else k }, { Text(stringResource(kindLabel(k))) }) }
            }
        }
        if (hits.isEmpty() && !showVerses) {
            Text(
                stringResource(R.string.gs_none),
                modifier = Modifier.padding(24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            kinds.filter { filter == null || filter == it }.forEach { kind ->
                item(key = "h-$kind") { SectionTitle(stringResource(kindLabel(kind))) }
                items(hits.filter { it.kind == kind }, key = { "$kind-${it.title}-${it.subtitle}-${it.target}" }) { hit ->
                    HitRow(hit) { open(hit.target) }
                }
            }
            if (showVerses && filter == null) {
                item(key = "h-verses") { SectionTitle(stringResource(R.string.gs_kind_verse)) }
                items(verseHits.take(VERSE_PREVIEW), key = { "v-${it.chapter}-${it.verse}" }) { h ->
                    VerseRow(h) { open(HitTarget.Chapter(h.chapter, h.verse)) }
                }
                item(key = "verses-all") {
                    TextButton(onClick = { onOpenVerseSearch(debounced) }) { Text(stringResource(R.string.gs_verse_all, verseHits.size)) }
                }
            }
            if (library.size < PSALMS_COUNT && filter == null) {
                item(key = "partial") {
                    Text(
                        stringResource(R.string.gs_verse_partial, library.size, PSALMS_COUNT),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Suggestions(recent: List<String>, onPick: (String) -> Unit, onClear: () -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.gs_tips), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (recent.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.gs_recent), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = onClear) { Text(stringResource(R.string.gs_clear_recent)) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                recent.forEach { q -> FilterChip(false, { onPick(q) }, { Text(q) }) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
}

@Composable
private fun HitRow(hit: GlobalHit, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KindBadge(hit.kind)
            Column(Modifier.weight(1f)) {
                Text(hit.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                if (hit.subtitle.isNotBlank()) {
                    Text(hit.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
            }
        }
    }
}

@Composable
private fun VerseRow(h: SearchHit, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                "${com.ohadsam.tehilim.domain.HebrewNumerals.toHebrew(h.chapter)} : ${com.ohadsam.tehilim.domain.HebrewNumerals.toHebrew(h.verse)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(highlight(h, MaterialTheme.colorScheme.secondary), style = MaterialTheme.typography.bodyLarge, maxLines = 3)
        }
    }
}

@Composable
private fun KindBadge(kind: HitKind) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(40.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(kindIcon(kind), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
        }
    }
}

private fun kindIcon(kind: HitKind): ImageVector = when (kind) {
    HitKind.CHAPTER -> Icons.AutoMirrored.Filled.MenuBook
    HitKind.SCREEN -> Icons.Filled.Settings
    HitKind.FAVORITE -> Icons.Filled.Favorite
    HitKind.PERSON -> Icons.Filled.Person
    HitKind.BOOKMARK -> Icons.Filled.Bookmark
    HitKind.REMINDER -> Icons.Filled.Notifications
    HitKind.SHARE -> Icons.Filled.Share
}

private fun kindLabel(kind: HitKind): Int = when (kind) {
    HitKind.CHAPTER -> R.string.gs_kind_chapter
    HitKind.SCREEN -> R.string.gs_kind_screen
    HitKind.FAVORITE -> R.string.gs_kind_favorite
    HitKind.PERSON -> R.string.gs_kind_person
    HitKind.BOOKMARK -> R.string.gs_kind_bookmark
    HitKind.REMINDER -> R.string.gs_kind_reminder
    HitKind.SHARE -> R.string.gs_kind_share
}

@Composable
private fun screenEntries(context: android.content.Context): List<ScreenEntry> = remember(context) {
    fun s(res: Int) = context.getString(res)
    val settings = s(R.string.set_title)
    listOf(
        ScreenEntry(s(R.string.tab_today), s(R.string.gs_alias_today), "today"),
        ScreenEntry(s(R.string.tab_browse), s(R.string.gs_alias_browse), "browse"),
        ScreenEntry(s(R.string.tab_favorites), s(R.string.gs_alias_favorites), "favorites"),
        ScreenEntry(s(R.string.tab_reminders), s(R.string.gs_alias_reminders), "reminders"),
        ScreenEntry(s(R.string.tab_more), s(R.string.gs_alias_more), "more"),
        ScreenEntry(settings, s(R.string.gs_alias_settings), "settings"),
        ScreenEntry(s(R.string.set_autoscroll), "", "settings", settings),
        ScreenEntry(s(R.string.set_commentary), "", "settings", settings),
        ScreenEntry(s(R.string.set_backup), "", "settings", settings),
        ScreenEntry(s(R.string.set_location), s(R.string.gs_alias_location), "location", settings),
        ScreenEntry(s(R.string.bm_title), "", "bookmarks"),
        ScreenEntry(s(R.string.more_history), s(R.string.gs_alias_history), "history"),
        ScreenEntry(s(R.string.search_title), s(R.string.gs_alias_verse), "search"),
        ScreenEntry(s(R.string.loc_title), s(R.string.gs_alias_location), "location"),
        ScreenEntry(s(R.string.perm_title), s(R.string.gs_alias_perm), "permissions"),
        ScreenEntry(s(R.string.aw_title), s(R.string.gs_alias_widget), "addwidget"),
        ScreenEntry(s(R.string.sh_title), s(R.string.gs_alias_share), "share"),
        ScreenEntry(s(R.string.up_title), s(R.string.gs_alias_update), "update"),
        ScreenEntry(s(R.string.more_logs), s(R.string.gs_alias_logs), "logs"),
    )
}
