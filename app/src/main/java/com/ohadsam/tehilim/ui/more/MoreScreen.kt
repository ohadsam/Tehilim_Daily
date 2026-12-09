package com.ohadsam.tehilim.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ohadsam.tehilim.AppContainer
import com.ohadsam.tehilim.BuildConfig
import com.ohadsam.tehilim.R
import com.ohadsam.tehilim.ui.common.GroupCard
import com.ohadsam.tehilim.ui.common.GroupTitle
import com.ohadsam.tehilim.ui.common.IconRow
import com.ohadsam.tehilim.ui.common.RowDivider
import com.ohadsam.tehilim.update.UpdateState

@Composable
fun MoreScreen(
    container: AppContainer,
    onOpenHistory: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenLogs: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onAddWidget: () -> Unit = {},
    onOpenShare: () -> Unit = {},
    onOpenUpdate: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { WhatsNewStore(context) }
    var showWhatsNew by remember { mutableStateOf(store.shouldAutoShow(BuildConfig.VERSION_NAME)) }
    val update by container.updates.state.collectAsState()
    val newVersion = (update as? UpdateState.Available)?.info?.versionName

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Text(
            stringResource(R.string.tab_more),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
        )
        // One tap to the app-wide search; it looks like a field so it reads as "search" at a glance.
        Surface(
            onClick = onOpenSearch,
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.gs_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            }
        }

        // The update controls sit right here so nobody has to hunt for them: version, "check for updates", download, install.
        GroupTitle(stringResource(R.string.up_section))
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.up_installed, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), style = MaterialTheme.typography.bodyMedium)
            com.ohadsam.tehilim.ui.update.UpdateCard(container.updates, update)
        }

        GroupTitle(stringResource(R.string.more_group_my))
        GroupCard {
            IconRow(Icons.Filled.Bookmark, stringResource(R.string.bm_title), onOpenBookmarks)
            RowDivider()
            IconRow(Icons.Filled.History, stringResource(R.string.more_history), onOpenHistory, subtitle = stringResource(R.string.more_history_sub))
            RowDivider()
            IconRow(Icons.Filled.Settings, stringResource(R.string.set_title), onOpenSettings, subtitle = stringResource(R.string.more_settings_sub))
        }

        GroupTitle(stringResource(R.string.more_group_share))
        GroupCard {
            IconRow(Icons.Filled.Share, stringResource(R.string.sh_title), onOpenShare, subtitle = stringResource(R.string.sh_row_sub))
            RowDivider()
            IconRow(
                Icons.Filled.SystemUpdate, stringResource(R.string.up_title), onOpenUpdate,
                subtitle = stringResource(R.string.up_row_sub),
                badge = newVersion?.let { stringResource(R.string.more_update_badge) },
            )
            RowDivider()
            IconRow(Icons.Filled.Widgets, stringResource(R.string.aw_row), onAddWidget, subtitle = stringResource(R.string.aw_row_sub))
        }

        GroupTitle(stringResource(R.string.more_about))
        GroupCard {
            IconRow(
                Icons.Filled.Info, stringResource(R.string.more_whats_new), { showWhatsNew = true },
                subtitle = stringResource(R.string.more_version, BuildConfig.VERSION_NAME),
            )
            RowDivider()
            IconRow(
                Icons.Filled.BugReport, stringResource(R.string.more_logs), onOpenLogs,
                subtitle = stringResource(R.string.more_logs_count, container.logger.snapshot().size),
            )
        }
    }

    if (showWhatsNew) WhatsNewDialog(store) { showWhatsNew = false }
}
