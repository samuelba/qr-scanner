package dev.samuelba.apps.feature.create

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.samuelba.apps.core.designsystem.component.AppHeader
import dev.samuelba.apps.core.designsystem.component.CodeImage
import dev.samuelba.apps.core.designsystem.component.PrimaryActionButton
import dev.samuelba.apps.core.designsystem.component.SecondaryActionButton
import dev.samuelba.apps.core.designsystem.component.SectionLabel
import dev.samuelba.apps.core.designsystem.component.rememberGalleryAccess
import dev.samuelba.apps.core.designsystem.component.shareImage
import dev.samuelba.apps.core.domain.usecase.InputError
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.ModuleShape
import kotlinx.coroutines.launch

@Composable
internal fun CreateEntry(viewModel: CreateViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val savedMessage = stringResource(R.string.create_saved)
    val failedMessage = stringResource(R.string.create_export_failed)
    val deniedMessage = stringResource(R.string.create_storage_denied)
    val shareTitle = stringResource(R.string.create_share_title)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                CreateEffect.Saved -> snackbar.showSnackbar(savedMessage)
                is CreateEffect.Share -> context.shareImage(effect.uri, shareTitle)
                CreateEffect.ExportFailed -> snackbar.showSnackbar(failedMessage)
            }
        }
    }
    val save = rememberGalleryAccess(
        onReady = { viewModel.onEvent(CreateEvent.SaveClicked) },
        onDenied = { scope.launch { snackbar.showSnackbar(deniedMessage) } },
    )

    CreateScreen(state = state, snackbar = snackbar, onEvent = viewModel::onEvent, onSave = save)
}

@Composable
internal fun CreateScreen(
    state: CreateUiState,
    snackbar: SnackbarHostState,
    onEvent: (CreateEvent) -> Unit,
    onSave: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                AppHeader(
                    title = stringResource(R.string.create_title),
                    subtitle = stringResource(R.string.create_subtitle),
                )
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    ModeSwitch(state.mode) { onEvent(CreateEvent.ModeSelected(it)) }
                    if (state.mode == CreateMode.QR) {
                        QrTypeChips(state.qrType) { onEvent(CreateEvent.QrTypeSelected(it)) }
                        QrForm(draft = state.draft, onChange = { onEvent(CreateEvent.DraftChanged(it)) })
                    } else {
                        BarcodeFormatChips(state.barcodeFormat) { onEvent(CreateEvent.BarcodeFormatSelected(it)) }
                        BarcodeField(state, onEvent)
                    }
                    PreviewCard(state)
                    StyleSection(state, onEvent)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PrimaryActionButton(
                            text = stringResource(R.string.create_save),
                            icon = Icons.Rounded.Download,
                            onClick = onSave,
                            enabled = state.preview != null,
                            loading = state.busy == ExportAction.SAVE,
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryActionButton(
                            text = stringResource(R.string.create_share),
                            icon = Icons.Rounded.Share,
                            onClick = { onEvent(CreateEvent.ShareClicked) },
                            enabled = state.preview != null,
                            loading = state.busy == ExportAction.SHARE,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeSwitch(mode: CreateMode, onSelect: (CreateMode) -> Unit) {
    val modes = listOf(
        Triple(CreateMode.QR, stringResource(R.string.create_mode_qr), Icons.Rounded.QrCode2),
        Triple(CreateMode.BARCODE, stringResource(R.string.create_mode_barcode), Icons.Rounded.ViewWeek),
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        modes.forEachIndexed { index, (value, label, icon) ->
            SegmentedButton(
                selected = mode == value,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                icon = { SegmentedButtonDefaults.Icon(active = mode == value) { Icon(icon, null, Modifier.size(18.dp)) } },
            ) { Text(label) }
        }
    }
}

@Composable
private fun QrTypeChips(selected: QrType, onSelect: (QrType) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QrType.entries.forEach { type ->
            FilterChip(
                selected = type == selected,
                onClick = { onSelect(type) },
                label = { Text(stringResource(type.label)) },
                leadingIcon = { Icon(type.icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                shape = CircleShape,
            )
        }
    }
}

@Composable
private fun BarcodeFormatChips(selected: CodeFormat, onSelect: (CodeFormat) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CodeFormat.barcodeFormats.forEach { format ->
            FilterChip(
                selected = format == selected,
                onClick = { onSelect(format) },
                label = { Text(format.displayName) },
                shape = CircleShape,
            )
        }
    }
}

@Composable
private fun BarcodeField(state: CreateUiState, onEvent: (CreateEvent) -> Unit) {
    val error = state.inputError
    AppField(
        value = state.barcodeValue,
        onValueChange = { onEvent(CreateEvent.BarcodeValueChanged(it)) },
        label = stringResource(R.string.create_field_barcode, state.barcodeFormat.displayName),
        keyboardType = if (state.barcodeFormat.isNumeric) KeyboardType.Number else KeyboardType.Text,
        isError = error != null || state.generationFailed,
        supportingText = when {
            error != null -> error.message()
            state.generationFailed -> stringResource(R.string.create_error_failed)
            else -> stringResource(state.barcodeFormat.help)
        },
        singleLine = !state.barcodeFormat.isTwoDimensional,
        minLines = if (state.barcodeFormat.isTwoDimensional) 2 else 1,
    )
}

@Composable
private fun PreviewCard(state: CreateUiState) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier.padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = state.preview,
                contentKey = { it != null },
                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.92f)) togetherWith fadeOut() },
                label = "code-preview",
            ) { preview ->
                if (preview != null) {
                    CodeImage(
                        matrix = preview.matrix,
                        format = preview.format,
                        style = state.style,
                        caption = preview.payload.takeUnless { preview.format.isTwoDimensional },
                        modifier = Modifier
                            .widthIn(max = if (preview.format.isTwoDimensional) 280.dp else 360.dp)
                            .fillMaxWidth()
                            .shadow(18.dp, RoundedCornerShape(24.dp), clip = false),
                    )
                } else {
                    PreviewPlaceholder(state)
                }
            }
        }
    }
}

@Composable
private fun PreviewPlaceholder(state: CreateUiState) {
    val error = state.inputError
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (state.mode == CreateMode.QR) Icons.Rounded.QrCode2 else Icons.Rounded.ViewWeek,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.size(88.dp),
        )
        Text(
            text = when {
                error != null && state.mode == CreateMode.QR -> error.message()
                state.generationFailed -> stringResource(R.string.create_error_failed)
                else -> stringResource(R.string.create_preview_empty)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (error != null || state.generationFailed) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StyleSection(state: CreateUiState, onEvent: (CreateEvent) -> Unit) {
    Column {
        SectionLabel(stringResource(R.string.create_style))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ColorPreset.entries.forEach { preset ->
                ColorSwatch(
                    color = Color(preset.darkArgb),
                    name = stringResource(preset.label),
                    selected = preset == state.color,
                    onClick = { onEvent(CreateEvent.ColorSelected(preset)) },
                )
            }
        }
        if (state.mode == CreateMode.QR) {
            Spacer(Modifier.height(16.dp))
            val shapes = listOf(
                ModuleShape.SQUARE to stringResource(R.string.create_shape_square),
                ModuleShape.ROUNDED to stringResource(R.string.create_shape_dots),
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                shapes.forEachIndexed { index, (shape, label) ->
                    SegmentedButton(
                        selected = state.moduleShape == shape,
                        onClick = { onEvent(CreateEvent.ShapeSelected(shape)) },
                        shape = SegmentedButtonDefaults.itemShape(index, shapes.size),
                    ) { Text(label) }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(color: Color, name: String, selected: Boolean, onClick: () -> Unit) {
    val ring = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .border(if (selected) 3.dp else 0.dp, if (selected) ring else Color.Transparent, CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .padding(6.dp)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

private val ColorPreset.label: Int
    get() = when (this) {
        ColorPreset.INK -> R.string.create_color_ink
        ColorPreset.VIOLET -> R.string.create_color_violet
        ColorPreset.OCEAN -> R.string.create_color_ocean
        ColorPreset.FOREST -> R.string.create_color_forest
        ColorPreset.BERRY -> R.string.create_color_berry
        ColorPreset.SUNSET -> R.string.create_color_sunset
    }

@Composable
private fun InputError.message(): String = stringResource(
    when (this) {
        InputError.EMPTY -> R.string.create_preview_empty
        InputError.TOO_LONG -> R.string.create_error_too_long
        InputError.DIGITS_ONLY -> R.string.create_error_digits
        InputError.WRONG_LENGTH -> R.string.create_error_length
        InputError.BAD_CHECK_DIGIT -> R.string.create_error_check_digit
        InputError.BAD_START_DIGIT -> R.string.create_error_start_digit
        InputError.UNSUPPORTED_CHARACTERS -> R.string.create_error_characters
    },
)

private val QrType.label: Int
    get() = when (this) {
        QrType.TEXT -> R.string.create_type_text
        QrType.LINK -> R.string.create_type_link
        QrType.WIFI -> R.string.create_type_wifi
        QrType.EMAIL -> R.string.create_type_email
        QrType.PHONE -> R.string.create_type_phone
        QrType.SMS -> R.string.create_type_sms
        QrType.CONTACT -> R.string.create_type_contact
    }

private val QrType.icon: ImageVector
    get() = when (this) {
        QrType.TEXT -> Icons.AutoMirrored.Rounded.Notes
        QrType.LINK -> Icons.Rounded.Link
        QrType.WIFI -> Icons.Rounded.Wifi
        QrType.EMAIL -> Icons.Rounded.Mail
        QrType.PHONE -> Icons.Rounded.Call
        QrType.SMS -> Icons.AutoMirrored.Rounded.Message
        QrType.CONTACT -> Icons.Rounded.Person
    }

private val CodeFormat.isNumeric: Boolean
    get() = isProductCode || this == CodeFormat.ITF

private val CodeFormat.help: Int
    get() = when (this) {
        CodeFormat.EAN_13 -> R.string.create_help_ean13
        CodeFormat.EAN_8 -> R.string.create_help_ean8
        CodeFormat.UPC_A -> R.string.create_help_upca
        CodeFormat.UPC_E -> R.string.create_help_upce
        CodeFormat.ITF -> R.string.create_help_itf
        CodeFormat.CODABAR -> R.string.create_help_codabar
        CodeFormat.CODE_128, CodeFormat.CODE_39, CodeFormat.CODE_93 -> R.string.create_help_text
        else -> R.string.create_help_any
    }
