package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.OledCard
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoMist
import com.example.ui.theme.IndigoPeriwinkle
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.OledBlack
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.StatusGood
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceOutline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenSleepDnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val whitelist by viewModel.whitelistedContacts.collectAsStateWithLifecycle()

    var revealKey by remember { mutableStateOf(false) }
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            containerColor = SurfaceElevated,
            title = { Text("Delete all sleep data?", color = TextPrimary) },
            text = {
                Text(
                    "This permanently removes all sleep sessions, stage breakdowns, recorded audio clips, dream journal notes, cached AI reports, and whitelisted contacts from this device. Your saved Gemini API key will remain intact unless you clear it separately.",
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAllDialog = false
                        viewModel.deleteAllData()
                    },
                    modifier = Modifier.testTag("confirm_delete_all_data_button"),
                ) {
                    Text("Delete All", color = StatusAlert)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text("Cancel", color = IndigoMist)
                }
            },
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionStates()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Gemini AI model configuration & Sleep DND whitelist",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        // Sleep DND & Whitelist navigation card
        item {
            OledCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_sleep_dnd_card")
                    .clickable(onClick = onOpenSleepDnd),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(IndigoContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoNotDisturbOn,
                            contentDescription = "Sleep DND",
                            tint = IndigoMist,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sleep DND & Whitelist",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = buildString {
                                append(if (settings.sleepDndEnabled) "Auto-on" else "Manual")
                                append(" · ${whitelist.size} priority contacts")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PermissionBadge(
                                label = "DND Policy",
                                granted = uiState.hasPolicyAccess,
                            )
                            PermissionBadge(
                                label = "Call Screening",
                                granted = uiState.hasCallScreeningRole,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Configure Sleep DND",
                        tint = TextSecondary,
                    )
                }
            }
        }

        // Bring-Your-Own Google Gemini API Integration & Model Fetcher
        item {
            OledCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = IndigoDeep.copy(alpha = 0.9f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = IndigoMist,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Google Gemini API",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                    }
                    Surface(
                        color = IndigoContainer,
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = StatusGood,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Keystore",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusGood,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Bring your own Gemini API key. It is encrypted with Android Keystore AES-256-GCM on this device and sent directly to Google's API.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                if (settings.hasApiKey) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = StatusGood,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Saved key: ${settings.maskedApiKeyHint}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                )
                            }
                            IconButton(
                                onClick = { viewModel.clearApiKey() },
                                modifier = Modifier.testTag("clear_api_key_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Clear API key",
                                    tint = StatusAlert,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = uiState.apiKeyDraft,
                    onValueChange = { viewModel.updateApiKeyDraft(it) },
                    label = {
                        Text(
                            if (settings.hasApiKey) "Replace Gemini API Key" else "Enter Gemini API Key",
                            color = TextSecondary,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = IndigoPeriwinkle,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { revealKey = !revealKey }) {
                            Icon(
                                imageVector = if (revealKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (revealKey) "Hide key" else "Show key",
                                tint = TextSecondary,
                            )
                        }
                    },
                    visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = IndigoPeriwinkle,
                        unfocusedBorderColor = SurfaceOutline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = IndigoPeriwinkle,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_api_key_input"),
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.saveApiKey() },
                        border = BorderStroke(1.dp, IndigoPeriwinkle),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_api_key_button"),
                    ) {
                        Text("Save Key", color = IndigoMist)
                    }
                    Button(
                        onClick = { viewModel.fetchAvailableModels() },
                        enabled = !uiState.isFetchingModels,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IndigoPrimary,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("fetch_models_button"),
                    ) {
                        if (uiState.isFetchingModels) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Fetching…")
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Fetch Available Models")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Selected Model (generateContent)",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))

                ExposedDropdownMenuBox(
                    expanded = modelDropdownExpanded,
                    onExpandedChange = {
                        if (uiState.availableModels.isNotEmpty()) {
                            modelDropdownExpanded = !modelDropdownExpanded
                        }
                    },
                ) {
                    val selectedDisplay = when {
                        settings.selectedModelDisplayName.isNotBlank() ->
                            "${settings.selectedModelDisplayName} (${settings.selectedModelId})"
                        uiState.availableModels.isEmpty() -> "Tap 'Fetch Available Models' above"
                        else -> "Choose a model"
                    }
                    OutlinedTextField(
                        value = selectedDisplay,
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelDropdownExpanded)
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = IndigoPeriwinkle,
                            unfocusedBorderColor = SurfaceOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = if (settings.selectedModelId.isNotBlank()) TextPrimary else TextTertiary,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("gemini_model_dropdown"),
                    )
                    ExposedDropdownMenu(
                        expanded = modelDropdownExpanded,
                        onDismissRequest = { modelDropdownExpanded = false },
                        containerColor = SurfaceElevated,
                    ) {
                        uiState.availableModels.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = option.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                        )
                                        Text(
                                            text = option.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = IndigoMist,
                                        )
                                    }
                                },
                                onClick = {
                                    viewModel.selectModel(option)
                                    modelDropdownExpanded = false
                                },
                            )
                        }
                    }
                }

                if (!uiState.statusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = uiState.statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusGood,
                    )
                }
                if (!uiState.errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusAlert,
                    )
                }
            }
        }

        // Data Management / Delete All Data
        item {
            OledCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = StatusAlert.copy(alpha = 0.45f),
            ) {
                Text(
                    text = "Data Management",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Permanently wipe all sleep sessions, stage breakdowns, audio event clips, dream notes, cached reports, and whitelisted contacts stored on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showDeleteAllDialog = true },
                    enabled = !uiState.isDeletingAllData,
                    border = BorderStroke(1.dp, StatusAlert.copy(alpha = 0.8f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("delete_all_data_button"),
                ) {
                    if (uiState.isDeletingAllData) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = StatusAlert,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Deleting…", color = StatusAlert)
                    } else {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = StatusAlert,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Delete All Data", color = StatusAlert)
                    }
                }
            }
        }

        // Privacy & Local Storage summary
        item {
            OledCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Privacy & Offline Storage",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "All sleep sessions, sound event logs, recorded clips, dream notes, and priority contacts stay strictly on your device inside a local Room database and private internal storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Sleep Monitor · v1.0",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
        }
    }
}

@Composable
private fun PermissionBadge(label: String, granted: Boolean) {
    Surface(
        color = if (granted) StatusGood.copy(alpha = 0.14f) else StatusWarn.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = if (granted) "✓ $label" else "• $label",
            style = MaterialTheme.typography.labelSmall,
            color = if (granted) StatusGood else StatusWarn,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
