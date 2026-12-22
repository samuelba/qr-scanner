package dev.samuelba.apps.feature.history

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.samuelba.apps.core.designsystem.component.ContentBadge
import dev.samuelba.apps.core.designsystem.component.EmptyState
import dev.samuelba.apps.core.designsystem.component.AppHeader
import dev.samuelba.apps.core.designsystem.component.headline
import dev.samuelba.apps.core.designsystem.component.kind
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeSource
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

@Composable
internal fun HistoryEntry(
    onOpen: (rawValue: String, format: CodeFormat, historyId: Long) -> Unit,
    onScan: () -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val deletedMessage = stringResource(R.string.history_deleted)
    val undoLabel = stringResource(R.string.history_undo)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                HistoryEffect.ItemDeleted -> {
                    val result = snackbar.showSnackbar(deletedMessage, undoLabel, duration = SnackbarDuration.Short)
                    if (result == SnackbarResult.ActionPerformed) viewModel.onEvent(HistoryEvent.UndoDelete)
                }
            }
        }
    }

    HistoryScreen(
        state = state,
        snackbar = snackbar,
        onEvent = viewModel::onEvent,
        onOpen = { onOpen(it.record.rawValue, it.record.format, it.record.id) },
        onScan = onScan,
    )
}

@Composable
internal fun HistoryScreen(
    state: HistoryUiState,
    snackbar: SnackbarHostState,
    onEvent: (HistoryEvent) -> Unit,
    onOpen: (HistoryItem) -> Unit,
    onScan: () -> Unit,
) {
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val groups = remember(state.items) { group(state.items) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                AppHeader(
                    title = stringResource(R.string.history_title),
                    subtitle = pluralCount(state.totalCount),
                    actions = {
                        if (state.totalCount > 0) {
                            IconButton(onClick = { confirmClear = true }) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = stringResource(R.string.history_clear))
                            }
                        }
                    },
                )
                if (state.totalCount > 0) {
                    SearchField(state.query) { onEvent(HistoryEvent.QueryChanged(it)) }
                    FilterRow(state.filter) { onEvent(HistoryEvent.FilterSelected(it)) }
                }
            }

            when {
                state.isLoading -> Unit
                state.totalCount == 0 -> EmptyState(
                    icon = Icons.Rounded.History,
                    title = stringResource(R.string.history_empty_title),
                    message = stringResource(R.string.history_empty_body),
                    modifier = Modifier.weight(1f).widthIn(max = 420.dp),
                    action = {
                        Button(onClick = onScan, shape = MaterialTheme.shapes.medium) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
                            Text(stringResource(R.string.history_scan_now), modifier = Modifier.padding(start = 8.dp))
                        }
                    },
                )
                state.items.isEmpty() -> EmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = stringResource(R.string.history_no_match_title),
                    message = stringResource(R.string.history_no_match_body),
                    modifier = Modifier.weight(1f).widthIn(max = 420.dp),
                )
                else -> LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    groups.forEach { (bucket, items) ->
                        item(key = "header-$bucket") {
                            Text(
                                text = stringResource(bucket.label).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp),
                            )
                        }
                        items(items, key = { it.record.id }) { item ->
                            HistoryRow(
                                item = item,
                                bucket = bucket,
                                onClick = { onOpen(item) },
                                onFavorite = { onEvent(HistoryEvent.FavoriteToggled(item)) },
                                onDelete = { onEvent(HistoryEvent.DeleteRequested(item)) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.history_clear_title)) },
            text = { Text(stringResource(R.string.history_clear_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onEvent(HistoryEvent.ClearAll)
                }) { Text(stringResource(R.string.history_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.history_cancel)) }
            },
        )
    }
}

@Composable
private fun pluralCount(count: Int): String =
    if (count == 0) stringResource(R.string.history_subtitle_empty) else pluralStringResource(R.plurals.history_subtitle, count, count)

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    TextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text(stringResource(R.string.history_search)) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Rounded.Clear, contentDescription = stringResource(R.string.history_clear_search))
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun FilterRow(selected: HistoryFilter, onSelect: (HistoryFilter) -> Unit) {
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HistoryFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(stringResource(filter.label)) },
                leadingIcon = if (filter == HistoryFilter.FAVORITES) {
                    { Icon(Icons.Rounded.Star, contentDescription = null) }
                } else {
                    null
                },
                shape = CircleShape,
            )
        }
    }
}

@Composable
private fun HistoryRow(
    item: HistoryItem,
    bucket: DayBucket,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dismissState = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) onDelete()
    }
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        modifier = modifier.clip(MaterialTheme.shapes.large),
        backgroundContent = {
            val progress by animateFloatAsState(if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) 1f else 0.4f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.history_delete),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.alpha(progress),
                )
            }
        },
    ) {
        Surface(
            onClick = onClick,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ContentBadge(kind = item.content.kind)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.content.headline.ifBlank { item.record.rawValue },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOf(
                            stringResource(item.content.kind.label),
                            item.record.format.displayName,
                            stringResource(if (item.record.source == CodeSource.SCANNED) R.string.history_scanned else R.string.history_created),
                            timeLabel(item.record.createdAtMillis, bucket),
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onFavorite) {
                    Icon(
                        if (item.record.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = stringResource(R.string.history_favorite),
                        tint = if (item.record.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}

internal enum class DayBucket(val label: Int) {
    TODAY(R.string.history_today),
    YESTERDAY(R.string.history_yesterday),
    EARLIER(R.string.history_earlier),
}

private fun group(items: List<HistoryItem>): List<Pair<DayBucket, List<HistoryItem>>> {
    val today = LocalDate.now()
    return items
        .groupBy { item ->
            val date = Instant.ofEpochMilli(item.record.createdAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()
            when (date) {
                today -> DayBucket.TODAY
                today.minusDays(1) -> DayBucket.YESTERDAY
                else -> DayBucket.EARLIER
            }
        }
        .toList()
        .sortedBy { it.first.ordinal }
}

private fun timeLabel(millis: Long, bucket: DayBucket): String = when (bucket) {
    DayBucket.EARLIER -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))
    else -> DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(millis))
}

private val HistoryFilter.label: Int
    get() = when (this) {
        HistoryFilter.ALL -> R.string.history_filter_all
        HistoryFilter.SCANNED -> R.string.history_filter_scanned
        HistoryFilter.CREATED -> R.string.history_filter_created
        HistoryFilter.FAVORITES -> R.string.history_filter_favorites
    }
