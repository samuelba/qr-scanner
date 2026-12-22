package dev.samuelba.apps.feature.create

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.samuelba.apps.core.domain.usecase.QrDraft
import dev.samuelba.apps.core.model.WifiSecurity

@Composable
internal fun QrForm(draft: QrDraft, onChange: (QrDraft) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (draft) {
            is QrDraft.Text -> AppField(
                value = draft.text,
                onValueChange = { onChange(draft.copy(text = it)) },
                label = stringResource(R.string.create_field_text),
                placeholder = stringResource(R.string.create_field_text_placeholder),
                singleLine = false,
                minLines = 3,
                capitalization = KeyboardCapitalization.Sentences,
            )
            is QrDraft.Link -> AppField(
                value = draft.url,
                onValueChange = { onChange(draft.copy(url = it)) },
                label = stringResource(R.string.create_field_url),
                placeholder = "example.com",
                keyboardType = KeyboardType.Uri,
            )
            is QrDraft.Wifi -> WifiForm(draft, onChange)
            is QrDraft.Email -> {
                AppField(
                    value = draft.address,
                    onValueChange = { onChange(draft.copy(address = it)) },
                    label = stringResource(R.string.create_field_email),
                    keyboardType = KeyboardType.Email,
                )
                AppField(
                    value = draft.subject,
                    onValueChange = { onChange(draft.copy(subject = it)) },
                    label = stringResource(R.string.create_field_subject),
                    capitalization = KeyboardCapitalization.Sentences,
                )
                AppField(
                    value = draft.body,
                    onValueChange = { onChange(draft.copy(body = it)) },
                    label = stringResource(R.string.create_field_message),
                    singleLine = false,
                    minLines = 3,
                    capitalization = KeyboardCapitalization.Sentences,
                )
            }
            is QrDraft.Phone -> AppField(
                value = draft.number,
                onValueChange = { onChange(draft.copy(number = it)) },
                label = stringResource(R.string.create_field_phone),
                keyboardType = KeyboardType.Phone,
            )
            is QrDraft.Sms -> {
                AppField(
                    value = draft.number,
                    onValueChange = { onChange(draft.copy(number = it)) },
                    label = stringResource(R.string.create_field_phone),
                    keyboardType = KeyboardType.Phone,
                )
                AppField(
                    value = draft.message,
                    onValueChange = { onChange(draft.copy(message = it)) },
                    label = stringResource(R.string.create_field_message),
                    singleLine = false,
                    minLines = 3,
                    capitalization = KeyboardCapitalization.Sentences,
                )
            }
            is QrDraft.Contact -> {
                AppField(
                    value = draft.name,
                    onValueChange = { onChange(draft.copy(name = it)) },
                    label = stringResource(R.string.create_field_name),
                    capitalization = KeyboardCapitalization.Words,
                )
                AppField(
                    value = draft.phone,
                    onValueChange = { onChange(draft.copy(phone = it)) },
                    label = stringResource(R.string.create_field_phone),
                    keyboardType = KeyboardType.Phone,
                )
                AppField(
                    value = draft.email,
                    onValueChange = { onChange(draft.copy(email = it)) },
                    label = stringResource(R.string.create_field_email),
                    keyboardType = KeyboardType.Email,
                )
                AppField(
                    value = draft.organization,
                    onValueChange = { onChange(draft.copy(organization = it)) },
                    label = stringResource(R.string.create_field_organization),
                    capitalization = KeyboardCapitalization.Words,
                )
                AppField(
                    value = draft.url,
                    onValueChange = { onChange(draft.copy(url = it)) },
                    label = stringResource(R.string.create_field_url),
                    keyboardType = KeyboardType.Uri,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WifiForm(draft: QrDraft.Wifi, onChange: (QrDraft) -> Unit) {
    var showPassword by rememberSaveable { mutableStateOf(false) }
    AppField(
        value = draft.ssid,
        onValueChange = { onChange(draft.copy(ssid = it)) },
        label = stringResource(R.string.create_field_network),
    )
    val securities = listOf(
        WifiSecurity.WPA to stringResource(R.string.create_wifi_wpa),
        WifiSecurity.WEP to stringResource(R.string.create_wifi_wep),
        WifiSecurity.NONE to stringResource(R.string.create_wifi_open),
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        securities.forEachIndexed { index, (security, label) ->
            SegmentedButton(
                selected = draft.security == security,
                onClick = { onChange(draft.copy(security = security)) },
                shape = SegmentedButtonDefaults.itemShape(index, securities.size),
            ) { Text(label) }
        }
    }
    if (draft.security != WifiSecurity.NONE) {
        AppField(
            value = draft.password,
            onValueChange = { onChange(draft.copy(password = it)) },
            label = stringResource(R.string.create_field_password),
            keyboardType = KeyboardType.Password,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailing = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = stringResource(R.string.create_toggle_password),
                    )
                }
            },
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.create_wifi_hidden),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = draft.hidden, onCheckedChange = { onChange(draft.copy(hidden = it)) })
    }
}

@Composable
internal fun AppField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = supportingText?.let { { Text(it) } },
        isError = isError,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = if (singleLine) 1 else 8,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            capitalization = capitalization,
            imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
        ),
        visualTransformation = visualTransformation,
        trailingIcon = trailing,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    )
}
