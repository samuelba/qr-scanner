package dev.samuelba.apps.feature.result

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.samuelba.apps.core.designsystem.component.ActionTile
import dev.samuelba.apps.core.designsystem.component.CodeImage
import dev.samuelba.apps.core.designsystem.component.ContentBadge
import dev.samuelba.apps.core.designsystem.component.AppCard
import dev.samuelba.apps.core.designsystem.component.PrimaryActionButton
import dev.samuelba.apps.core.designsystem.component.SecondaryActionButton
import dev.samuelba.apps.core.designsystem.component.SectionLabel
import dev.samuelba.apps.core.designsystem.component.copyToClipboard
import dev.samuelba.apps.core.designsystem.component.headline
import dev.samuelba.apps.core.designsystem.component.kind
import dev.samuelba.apps.core.designsystem.component.rememberGalleryAccess
import dev.samuelba.apps.core.designsystem.component.shareImage
import dev.samuelba.apps.core.designsystem.component.shareText
import dev.samuelba.apps.core.model.CodeContent
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeSource
import dev.samuelba.apps.core.model.CodeStyle
import dev.samuelba.apps.core.model.WifiSecurity
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
internal fun ResultEntry(onBack: () -> Unit, viewModel: ResultViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val savedMessage = stringResource(R.string.result_picture_saved)
    val failedMessage = stringResource(R.string.result_picture_failed)
    val deniedMessage = stringResource(R.string.result_storage_denied)
    val shareTitle = stringResource(R.string.result_share_title)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ResultEffect.PictureSaved -> snackbar.showSnackbar(savedMessage)
                is ResultEffect.SharePicture -> context.shareImage(effect.uri, shareTitle)
                ResultEffect.PictureFailed -> snackbar.showSnackbar(failedMessage)
                ResultEffect.Deleted -> onBack()
            }
        }
    }
    val savePicture = rememberGalleryAccess(
        onReady = { viewModel.onEvent(ResultEvent.SavePicture) },
        onDenied = { scope.launch { snackbar.showSnackbar(deniedMessage) } },
    )

    ResultScreen(
        state = state,
        snackbar = snackbar,
        onBack = onBack,
        onEvent = viewModel::onEvent,
        onSavePicture = savePicture,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ResultScreen(
    state: ResultUiState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onEvent: (ResultEvent) -> Unit,
    onSavePicture: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val copiedMessage = stringResource(R.string.result_copied)
    val noAppMessage = stringResource(R.string.result_no_app)
    val shareTitle = stringResource(R.string.result_share_title)
    val wifiMessages = mapOf(
        WifiJoinOutcome.SAVED to stringResource(R.string.result_wifi_saved),
        WifiJoinOutcome.ALREADY_SAVED to stringResource(R.string.result_wifi_already_saved),
        WifiJoinOutcome.PASSWORD_COPIED to stringResource(R.string.result_wifi_password_copied),
        WifiJoinOutcome.NO_APP to noAppMessage,
    )
    val joinWifi = rememberWifiJoiner(state.content as? CodeContent.Wifi) { outcome ->
        wifiMessages[outcome]?.let { scope.launch { snackbar.showSnackbar(it) } }
    }
    val kind = state.content.kind

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(kind.label)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.result_back))
                    }
                },
                actions = {
                    if (state.historyId != null) {
                        IconButton(onClick = { onEvent(ResultEvent.FavoriteToggled) }) {
                            Icon(
                                if (state.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = stringResource(R.string.result_favorite),
                                tint = if (state.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.result_delete))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                HeroCard(state)

                val tiles = state.actions.map { action ->
                    Tile(action.icon, stringResource(action.label), kind.accent) {
                        when {
                            action == QuickAction.CONNECT_WIFI -> joinWifi()
                            !context.perform(action, state.content, state.rawValue) ->
                                scope.launch { snackbar.showSnackbar(noAppMessage) }
                            action == QuickAction.COPY_PASSWORD -> scope.launch { snackbar.showSnackbar(copiedMessage) }
                        }
                    }
                } + listOf(
                    Tile(Icons.Rounded.ContentCopy, stringResource(R.string.result_action_copy), MaterialTheme.colorScheme.primary) {
                        context.copyToClipboard(state.rawValue, sensitive = state.content is CodeContent.Wifi)
                        scope.launch { snackbar.showSnackbar(copiedMessage) }
                    },
                    Tile(Icons.Rounded.IosShare, stringResource(R.string.result_action_share_text), MaterialTheme.colorScheme.primary) {
                        context.shareText(state.rawValue, shareTitle)
                    },
                )
                TileGrid(tiles)

                DetailsCard(state.content, state.rawValue)

                state.picture?.let { picture ->
                    Column {
                        SectionLabel(stringResource(R.string.result_picture))
                        AppCard {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                CodeImage(
                                    matrix = picture.matrix,
                                    format = picture.format,
                                    style = CodeStyle(),
                                    caption = state.rawValue.takeUnless { picture.format.isTwoDimensional },
                                    modifier = Modifier
                                        .widthIn(max = if (picture.format.isTwoDimensional) 240.dp else 340.dp)
                                        .fillMaxWidth(),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    PrimaryActionButton(
                                        text = stringResource(R.string.result_save_picture),
                                        icon = Icons.Rounded.Download,
                                        onClick = onSavePicture,
                                        loading = state.busy == PictureAction.SAVE,
                                        modifier = Modifier.weight(1f),
                                    )
                                    SecondaryActionButton(
                                        text = stringResource(R.string.result_share_picture),
                                        icon = Icons.Rounded.Share,
                                        onClick = { onEvent(ResultEvent.SharePicture) },
                                        loading = state.busy == PictureAction.SHARE,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.result_delete_title)) },
            text = { Text(stringResource(R.string.result_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onEvent(ResultEvent.DeleteClicked)
                }) { Text(stringResource(R.string.result_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.result_cancel)) }
            },
        )
    }
}

@Composable
private fun HeroCard(state: ResultUiState) {
    val kind = state.content.kind
    AppCard(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
            ContentBadge(kind = kind, size = 56.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = listOfNotNull(
                        state.format.displayName.takeIf { state.format != CodeFormat.UNKNOWN },
                        state.source?.let { stringResource(if (it == CodeSource.SCANNED) R.string.result_scanned else R.string.result_created) },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelLarge,
                    color = kind.accent,
                )
                SelectionContainer {
                    Text(
                        text = state.content.headline.ifBlank { state.rawValue },
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 4,
                    )
                }
                state.createdAtMillis?.let {
                    Text(
                        text = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private data class Tile(
    val icon: ImageVector,
    val label: String,
    val accent: Color,
    val onClick: () -> Unit,
)

@Composable
private fun TileGrid(tiles: List<Tile>) {
    val columns = tiles.size.coerceIn(1, 4)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(columns).forEach { row ->
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { tile ->
                    ActionTile(
                        icon = tile.icon,
                        label = tile.label,
                        onClick = tile.onClick,
                        accent = tile.accent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DetailsCard(content: CodeContent, rawValue: String) {
    val rows = detailRows(content)
    Column {
        SectionLabel(stringResource(R.string.result_details))
        AppCard(modifier = Modifier.fillMaxWidth()) {
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (rows.isEmpty()) {
                        Text(rawValue, style = MaterialTheme.typography.bodyLarge)
                    } else {
                        rows.forEachIndexed { index, (label, value) ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Column {
                                Text(
                                    stringResource(label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(value, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun detailRows(content: CodeContent): List<Pair<Int, String>> = when (content) {
    is CodeContent.Text -> emptyList()
    is CodeContent.Url -> listOf(R.string.result_field_link to content.url)
    is CodeContent.Wifi -> listOf(
        R.string.result_field_network to content.ssid,
        R.string.result_field_password to content.password,
        R.string.result_field_security to when (content.security) {
            WifiSecurity.WPA -> "WPA/WPA2"
            WifiSecurity.WPA3 -> "WPA3"
            WifiSecurity.WEP -> "WEP"
            WifiSecurity.NONE -> stringResource(R.string.result_wifi_open)
        },
    )
    is CodeContent.Email -> listOf(
        R.string.result_field_to to content.address,
        R.string.result_field_subject to content.subject,
        R.string.result_field_message to content.body,
    )
    is CodeContent.Phone -> listOf(R.string.result_field_phone to content.number)
    is CodeContent.Sms -> listOf(
        R.string.result_field_phone to content.number,
        R.string.result_field_message to content.message,
    )
    is CodeContent.Geo -> listOf(
        R.string.result_field_coordinates to "${content.latitude}, ${content.longitude}",
        R.string.result_field_place to content.query,
    )
    is CodeContent.Contact -> listOf(
        R.string.result_field_name to content.name,
        R.string.result_field_company to content.organization,
        R.string.result_field_phone to content.phones.joinToString("\n"),
        R.string.result_field_email to content.emails.joinToString("\n"),
        R.string.result_field_address to content.address,
        R.string.result_field_link to content.url,
    )
    is CodeContent.Event -> listOf(
        R.string.result_field_title to content.summary,
        R.string.result_field_starts to content.start,
        R.string.result_field_ends to content.end,
        R.string.result_field_where to content.location,
        R.string.result_field_notes to content.description,
    )
    is CodeContent.Product -> listOf(R.string.result_field_code to content.code)
}.filter { it.second.isNotBlank() }
