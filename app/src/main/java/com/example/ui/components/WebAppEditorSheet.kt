package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UrlValidator
import com.example.data.model.WebAppProfile
import com.example.ui.theme.LocalStatusPalette
import com.example.ui.theme.MonoTextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebAppEditorSheet(
    existingApp: WebAppProfile?,
    defaultTimeoutMs: Int,
    onSave: (WebAppProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val statusPalette = LocalStatusPalette.current

    var name by remember(existingApp) { mutableStateOf(existingApp?.name.orEmpty()) }
    var url by remember(existingApp) { mutableStateOf(existingApp?.url.orEmpty()) }
    var probeUrl by remember(existingApp) { mutableStateOf(existingApp?.probeUrl.orEmpty()) }
    var probeTimeoutMs by remember(existingApp) {
        mutableIntStateOf(existingApp?.probeTimeoutMs ?: defaultTimeoutMs)
    }
    var autoConnectVpn by remember(existingApp) {
        mutableStateOf(existingApp?.autoConnectVpn ?: true)
    }
    var allowSelfSignedTls by remember(existingApp) {
        mutableStateOf(existingApp?.allowSelfSignedTls ?: false)
    }
    var isDefault by remember(existingApp) { mutableStateOf(existingApp?.isDefault ?: false) }
    var showAdvanced by remember(existingApp) {
        mutableStateOf(existingApp?.probeUrl?.isNotBlank() == true || existingApp?.allowSelfSignedTls == true)
    }

    var nameError by remember { mutableStateOf<String?>(null) }
    var urlError by remember { mutableStateOf<String?>(null) }
    var probeUrlError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existingApp == null) "Add Web App" else "Edit Web App",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = null
                },
                label = { Text("Display name") },
                placeholder = { Text("Home Assistant, NAS, Router…") },
                singleLine = true,
                isError = nameError != null,
                supportingText = nameError?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_name_input")
            )

            OutlinedTextField(
                value = url,
                onValueChange = {
                    url = it
                    urlError = null
                },
                label = { Text("Web app URL") },
                placeholder = { Text("http://192.168.1.50:8123") },
                singleLine = true,
                textStyle = MonoTextStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                isError = urlError != null,
                supportingText = {
                    Text(urlError ?: "Supports http:// and https:// addresses")
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_url_input")
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    SettingSwitchRow(
                        title = "Auto-connect WireGuard",
                        subtitle = "Start built-in tunnel if this app is unreachable",
                        checked = autoConnectVpn,
                        onCheckedChange = { autoConnectVpn = it }
                    )
                    SettingSwitchRow(
                        title = "Pin as default app",
                        subtitle = "Highlight at the top of your Apps list",
                        checked = isDefault,
                        onCheckedChange = { isDefault = it }
                    )
                }
            }

            TextButton(
                onClick = { showAdvanced = !showAdvanced },
                modifier = Modifier.testTag("toggle_advanced_button")
            ) {
                Icon(
                    imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.height(0.dp))
                Text(if (showAdvanced) "Hide advanced options" else "Advanced probe & TLS options")
            }

            AnimatedVisibility(visible = showAdvanced) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = probeUrl,
                        onValueChange = {
                            probeUrl = it
                            probeUrlError = null
                        },
                        label = { Text("Custom probe URL (optional)") },
                        placeholder = { Text("Defaults to web app URL") },
                        singleLine = true,
                        textStyle = MonoTextStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                        isError = probeUrlError != null,
                        supportingText = probeUrlError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Probe timeout", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = String.format(java.util.Locale.US, "%.1fs", probeTimeoutMs / 1000f),
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = probeTimeoutMs.toFloat(),
                            onValueChange = { probeTimeoutMs = (it / 500f).toInt() * 500 },
                            valueRange = 1000f..6000f,
                            steps = 9
                        )
                    }

                    Surface(
                        color = if (allowSelfSignedTls) statusPalette.connectingBg
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SettingSwitchRow(
                                title = "Allow self-signed HTTPS",
                                subtitle = "Only enable for trusted local servers",
                                checked = allowSelfSignedTls,
                                onCheckedChange = { allowSelfSignedTls = it }
                            )
                            if (allowSelfSignedTls) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = statusPalette.connectingFg
                                    )
                                    Text(
                                        text = "Certificate warnings are bypassed only for this app's host.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = statusPalette.connectingFg
                                    )
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Security,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Standard TLS verification is active.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        var hasError = false
                        val trimmedName = name.trim()
                        if (trimmedName.isEmpty()) {
                            nameError = "Enter a name for this web app."
                            hasError = true
                        }
                        val validatedUrl = UrlValidator.normalizeAndValidate(url)
                        if (validatedUrl.isFailure) {
                            urlError = validatedUrl.exceptionOrNull()?.message
                            hasError = true
                        }
                        val validatedProbe = if (probeUrl.isNotBlank()) {
                            val res = UrlValidator.normalizeAndValidate(probeUrl)
                            if (res.isFailure) {
                                probeUrlError = res.exceptionOrNull()?.message
                                hasError = true
                                null
                            } else res.getOrNull()
                        } else null

                        if (!hasError) {
                            onSave(
                                (existingApp ?: WebAppProfile(name = trimmedName, url = validatedUrl.getOrThrow()))
                                    .copy(
                                        name = trimmedName,
                                        url = validatedUrl.getOrThrow(),
                                        probeUrl = validatedProbe,
                                        probeTimeoutMs = probeTimeoutMs,
                                        autoConnectVpn = autoConnectVpn,
                                        allowSelfSignedTls = allowSelfSignedTls,
                                        isDefault = isDefault
                                    )
                            )
                        }
                    },
                    modifier = Modifier.testTag("save_app_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
