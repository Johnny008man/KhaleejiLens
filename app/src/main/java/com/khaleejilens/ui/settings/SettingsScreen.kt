package com.khaleejilens.ui.settings

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khaleejilens.BuildConfig
import com.khaleejilens.R
import com.khaleejilens.data.glossary.Glossary
import com.khaleejilens.data.provider.ModelCatalogParser
import com.khaleejilens.data.provider.ProviderAccess
import com.khaleejilens.data.provider.ProviderKind
import com.khaleejilens.data.settings.ScreenScope
import com.khaleejilens.data.settings.ThemeMode
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.Domain
import com.khaleejilens.domain.model.Gender
import com.khaleejilens.domain.model.Register
import com.khaleejilens.ui.components.Chip
import com.khaleejilens.ui.components.DialectSelector
import com.khaleejilens.ui.components.HairlineDivider
import com.khaleejilens.ui.components.LensCard
import com.khaleejilens.ui.components.ReadableWidth
import com.khaleejilens.ui.components.SectionLabel
import com.khaleejilens.ui.components.pressable
import com.khaleejilens.ui.theme.LensTheme
import com.khaleejilens.util.Permissions

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val palette = LensTheme.palette
    val context = LocalContext.current

    var overlayGranted by remember { mutableStateOf(Permissions.canDrawOverlays(context)) }
    var accessibilityGranted by remember { mutableStateOf(Permissions.accessibilityEnabled(context)) }
    var notificationsGranted by remember { mutableStateOf(Permissions.notificationsEnabled(context)) }
    val screenRunning by com.khaleejilens.overlay.ScreenCaptureService.running.collectAsStateWithLifecycle()
    var tick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, tick) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayGranted = Permissions.canDrawOverlays(context)
                accessibilityGranted = Permissions.accessibilityEnabled(context)
                notificationsGranted = Permissions.notificationsEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = modifier.fillMaxSize().background(palette.background)
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = ReadableWidth),
        contentPadding = PaddingValues(bottom = 120.dp),
    ) {
        item {
            Column(
                Modifier
                    .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Text("Settings", style = MaterialTheme.typography.displayMedium, color = palette.text)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Bring your own model. Keys are encrypted with the Android Keystore and only ever sent to the provider you choose.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                )
            }
        }

        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                SectionLabel("Translation engine")
                LensCard {
                    ProviderKind.entries.forEachIndexed { index, kind ->
                        ProviderRow(
                            kind = kind,
                            selected = ui.settings.provider == kind,
                            inVault = kind in ui.settings.savedProviders,
                            onClick = { viewModel.selectProvider(kind) },
                        )
                        if (index != ProviderKind.entries.lastIndex) HairlineDivider()
                    }
                }
                Spacer(Modifier.height(12.dp))

                LensCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Key, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "API key for ${ui.settings.provider.label}",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.text,
                        )
                        Spacer(Modifier.weight(1f))
                        if (ui.settings.hasKey) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = palette.success, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("stored", style = MaterialTheme.typography.labelSmall, color = palette.success)
                            }
                        }
                    }
                    if (ui.settings.savedProviders.size > 1) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${ui.settings.savedProviders.size} companies are saved in the vault. " +
                                "Switch any time — each keeps its own key, model and endpoint.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = ui.keyDraft,
                        onValueChange = viewModel::onKeyDraft,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                if (ui.settings.hasKey) "•••••••• saved — paste a new key to replace" else ui.settings.provider.keyHint,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        singleLine = true,
                        visualTransformation = if (ui.showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        trailingIcon = {
                            IconButton(onClick = viewModel::toggleShowKey) {
                                Icon(
                                    if (ui.showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    "Toggle key visibility",
                                    tint = palette.textMuted,
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        textStyle = MaterialTheme.typography.bodyMedium,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.border,
                            focusedContainerColor = palette.surfaceAlt,
                            unfocusedContainerColor = palette.surfaceAlt,
                        ),
                    )
                    Row(
                        Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = viewModel::saveKey,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                        ) { Text("Save key", style = MaterialTheme.typography.labelLarge) }
                        if (ui.settings.hasKey) {
                            TextButton(onClick = viewModel::clearKey) {
                                Text("Forget key", color = palette.danger, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    ui.keyStatus?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    }
                }

                Spacer(Modifier.height(12.dp))
                LensCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Model",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.text,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = ui.modelDraft,
                        onValueChange = viewModel::onModelDraft,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text(ui.settings.provider.defaultModel, style = MaterialTheme.typography.bodySmall) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.bodyMedium,
                        trailingIcon = {
                            TextButton(onClick = viewModel::saveModel) { Text("Set", color = palette.accent) }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.border,
                            focusedContainerColor = palette.surfaceAlt,
                            unfocusedContainerColor = palette.surfaceAlt,
                        ),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (ui.loadingModels) "Loading models…" else "Models for this key",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = viewModel::loadModels, enabled = !ui.loadingModels) {
                            Text("Refresh", color = palette.accent)
                        }
                    }
                    val offered = ui.models.ifEmpty {
                        ModelCatalogParser.curated(ui.settings.provider).entries
                    }
                    val searchable = offered.size > 8
                    var modelQuery by rememberSaveable(ui.settings.provider) { mutableStateOf("") }
                    val shown = if (searchable) filterModelEntries(offered, modelQuery) else offered
                    ui.keySummary?.let { summary ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ui.canSpend == false) palette.warning else palette.textMuted,
                        )
                    }
                    if (searchable) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = modelQuery,
                            onValueChange = { modelQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = {
                                Text(
                                    "Search ${offered.size} models — e.g. claude, flash, gpt",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted,
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                if (modelQuery.isNotEmpty()) {
                                    IconButton(onClick = { modelQuery = "" }) {
                                        Icon(Icons.Rounded.Close, "Clear search", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            textStyle = MaterialTheme.typography.bodyMedium,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.border,
                                focusedContainerColor = palette.surfaceAlt,
                                unfocusedContainerColor = palette.surfaceAlt,
                            ),
                        )
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(shown, key = { it.id }) { entry ->
                            val id = entry.id
                            val active = id == ui.settings.model
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .pressable { viewModel.setModelNow(id) }
                                    .padding(horizontal = 8.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    id,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (active) palette.accent else palette.text,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (active) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.Rounded.Check, null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    if (offered.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        val trimmed = modelQuery.trim()
                        Text(
                            when {
                                !searchable -> if (offered.size == 1) "1 model" else "${offered.size} models — scroll the list to see them all"
                                trimmed.isEmpty() -> "${offered.size} models — type above to filter, or scroll"
                                shown.isEmpty() -> "No model matches “$trimmed”"
                                else -> "${shown.size} of ${offered.size} models match “$trimmed”"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                        )
                    }
                    if (ui.settings.provider != ProviderKind.ANTHROPIC) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            when (ui.settings.provider) {
                                ProviderKind.GEMINI -> "API base URL (optional)"
                                ProviderKind.AZURE, ProviderKind.CUSTOM -> "Your endpoint (required, OpenAI-compatible)"
                                else -> "Endpoint base URL"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.text,
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = ui.baseUrlDraft,
                            onValueChange = viewModel::onBaseUrlDraft,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text(ui.settings.provider.defaultBaseUrl, style = MaterialTheme.typography.bodySmall) },
                            shape = RoundedCornerShape(12.dp),
                            textStyle = MaterialTheme.typography.bodyMedium,
                            trailingIcon = {
                                TextButton(onClick = viewModel::saveBaseUrl) { Text("Set", color = palette.accent) }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.border,
                                focusedContainerColor = palette.surfaceAlt,
                                unfocusedContainerColor = palette.surfaceAlt,
                            ),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = viewModel::testConnection,
                        enabled = ui.test !is ConnectionTest.Running,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.surfaceAlt,
                            contentColor = palette.text,
                        ),
                    ) {
                        when (val test = ui.test) {
                            ConnectionTest.Running -> {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.accent)
                                Spacer(Modifier.width(8.dp))
                                Text("Testing…", style = MaterialTheme.typography.labelLarge)
                            }
                            is ConnectionTest.Ok -> {
                                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(16.dp), tint = palette.success)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Connected in ${test.latencyMs} ms — ${test.model}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.success,
                                )
                            }
                            is ConnectionTest.Failed -> {
                                Icon(Icons.Rounded.Info, null, Modifier.size(16.dp), tint = palette.danger)
                                Spacer(Modifier.width(8.dp))
                                Text(test.message, style = MaterialTheme.typography.labelSmall, color = palette.danger)
                            }
                            ConnectionTest.Idle -> Text("Test connection", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))

                SectionLabel("Defaults for new translations")
                LensCard {
                    DialectSelector(selected = ui.settings.targetDialect, onSelected = viewModel::setTarget)
                    Spacer(Modifier.height(14.dp))
                    Text("Speaker", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Gender.entries.forEach {
                            Chip(
                                if (it == Gender.MASCULINE) "He" else "She",
                                ui.settings.gender == it,
                                { viewModel.setGender(it) },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Register", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Register.entries.forEach {
                            Chip(it.label, ui.settings.register == it, { viewModel.setRegister(it) })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Domain", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Domain.entries.forEach {
                            Chip(it.label, ui.settings.domain == it, { viewModel.setDomain(it) })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SwitchRow(
                        title = "Show harakat",
                        subtitle = "Add full diacritics to every answer as a second view.",
                        checked = ui.settings.includeHarakat,
                        onChecked = viewModel::setHarakat,
                    )
                    HairlineDivider()
                    SwitchRow(
                        title = "Read translations aloud",
                        subtitle = "Uses the device Arabic text-to-speech voice.",
                        checked = ui.settings.speakOnTranslate,
                        onChecked = viewModel::setSpeakOnTranslate,
                    )
                    HairlineDivider()
                    SwitchRow(
                        title = "Copy result to clipboard",
                        subtitle = "Handy when you translate to paste into another app.",
                        checked = ui.settings.autoCopy,
                        onChecked = viewModel::setAutoCopy,
                    )
                }
                Spacer(Modifier.height(22.dp))

                SectionLabel("On-screen lens")
                LensCard {
                    SwitchRow(
                        title = "Floating bubble",
                        subtitle = "A draggable lens over any app. Requires the overlay permission.",
                        checked = ui.settings.bubbleEnabled,
                        onChecked = { enabled ->
                            viewModel.setBubble(enabled)
                            if (enabled && Permissions.canDrawOverlays(context)) {
                                com.khaleejilens.overlay.OverlayService.start(context)
                            } else if (!enabled) {
                                com.khaleejilens.overlay.OverlayService.stop(context)
                            }
                        },
                    )
                    if (ui.settings.bubbleEnabled) {
                        HairlineDivider()
                        DangerActionRow(
                            icon = Icons.Rounded.VisibilityOff,
                            title = stringResource(R.string.settings_turn_off_bubble),
                            subtitle = stringResource(R.string.settings_turn_off_bubble_note),
                            actionLabel = "Turn off",
                            onAction = {
                                viewModel.setBubble(false)
                                com.khaleejilens.overlay.OverlayService.turnOff(context)
                            },
                        )
                    }
                    HairlineDivider()
                    SwitchRow(
                        title = "Magic Dot",
                        subtitle = "Appears beside a text field you focus, so you can translate before sending. Requires the accessibility service.",
                        checked = ui.settings.magicDotEnabled,
                        onChecked = { viewModel.setMagicDot(it) },
                    )
                    HairlineDivider()
                    SwitchRow(
                        title = "Auto re-translate",
                        subtitle = "In Auto mode, re-reads the screen only when the text actually changes.",
                        checked = ui.settings.autoTranslate,
                        onChecked = viewModel::setAutoTranslate,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Default capture scope", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScreenScope.entries.forEach {
                            Chip(it.label, ui.settings.screenScope == it, { viewModel.setScope(it) })
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Overlay text size · ${ui.settings.overlayTextSize} sp",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted,
                    )
                    Slider(
                        value = ui.settings.overlayTextSize.toFloat(),
                        onValueChange = { viewModel.setTextSize(it.toInt()) },
                        valueRange = 10f..22f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.surfaceHigh,
                        ),
                    )
                    Text(
                        "Card opacity · ${(ui.settings.overlayOpacity * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted,
                    )
                    Slider(
                        value = ui.settings.overlayOpacity,
                        onValueChange = viewModel::setOpacity,
                        valueRange = 0.55f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.surfaceHigh,
                        ),
                    )
                }
                Spacer(Modifier.height(22.dp))

                SectionLabel(stringResource(R.string.settings_transcript_title))
                LensCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Subtitles, null, tint = palette.accentDeep, modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            stringResource(R.string.settings_transcript_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    if (overlayGranted) {
                        Button(
                            onClick = {
                                viewModel.setBubble(true)
                                com.khaleejilens.overlay.OverlayService.start(context, transcript = true)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_transcript_start), style = MaterialTheme.typography.titleSmall)
                        }
                    } else {
                        Text(
                            stringResource(R.string.settings_transcript_permission),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.warning,
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))

                SectionLabel("Permissions")
                LensCard {
                    PermissionRow(
                        icon = Icons.Rounded.Layers,
                        title = "Display over other apps",
                        subtitle = "Needed for the bubble, cards and screen overlay.",
                        granted = overlayGranted,
                        actionLabel = "Grant",
                        onAction = { context.startActivity(Permissions.overlayIntent(context)) },
                    )
                    HairlineDivider()
                    PermissionRow(
                        icon = Icons.Rounded.Accessibility,
                        title = "Accessibility service",
                        subtitle = "Reads the text field you focus so the Magic Dot can translate your message.",
                        granted = accessibilityGranted,
                        actionLabel = "Open",
                        onAction = { Permissions.openAccessibilitySettings(context) },
                    )
                    HairlineDivider()
                    PermissionRow(
                        icon = Icons.Rounded.ScreenShare,
                        title = "Screen capture session",
                        subtitle = if (screenRunning) "Active for this session. Android asks again after a reboot." else "Grant when you first use screen translate.",
                        granted = screenRunning,
                        actionLabel = "Start",
                        onAction = {
                            context.startActivity(
                                Intent(context, com.khaleejilens.MainActivity::class.java)
                                    .putExtra(com.khaleejilens.MainActivity.EXTRA_CAPTURE_REQUEST, true)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                            )
                        },
                    )
                    HairlineDivider()
                    PermissionRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Notifications",
                        subtitle = "Keeps the overlay service alive with a quiet ongoing notice.",
                        granted = notificationsGranted,
                        actionLabel = "Open",
                        onAction = { Permissions.openAppSettings(context) },
                    )
                }
                Spacer(Modifier.height(22.dp))

                SectionLabel("Appearance")
                LensCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach {
                            Chip(it.label, ui.settings.themeMode == it, { viewModel.setTheme(it) })
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))

                SectionLabel("Data on this device")
                LensCard {
                    DataRow("Glossary entries", Glossary.size.toString())
                    HairlineDivider()
                    DataRow("Saved corrections", ui.correctionCount.toString())
                    HairlineDivider()
                    DataRow("Translations stored", ui.historyCount.toString())
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButtonSmall("Clear history", viewModel::clearHistory, palette.danger)
                        OutlinedButtonSmall("Clear corrections", viewModel::resetCorrections, palette.danger)
                    }
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = viewModel::wipeKeys, contentPadding = PaddingValues(0.dp)) {
                        Text("Remove all API keys", style = MaterialTheme.typography.labelMedium, color = palette.danger)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, null, tint = palette.textMuted, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "KhaleejiLens has no server. Screen captures are processed on this device and discarded.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    "KhaleejiLens ${BuildConfig.VERSION_NAME} · dialects: ${Dialect.arabicTargets.size} · glossary: ${Glossary.size} entries",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
        }
    }

    ui.message?.let { message ->
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = palette.surfaceHigh,
            contentColor = palette.text,
            shadowElevation = 8.dp,
        ) {
            Row(
                modifier = Modifier.heightIn(min = 52.dp).padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    message,
                    modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.text,
                    maxLines = 5,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                TextButton(onClick = viewModel::dismissMessage) {
                    Text("OK", color = palette.accent)
                }
            }
        }
    }
    }
}

@Composable
private fun ProviderRow(kind: ProviderKind, selected: Boolean, inVault: Boolean, onClick: () -> Unit) {
    val palette = LensTheme.palette
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pressable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(18.dp)
                .clip(CircleShape)
                .border(1.5.dp, if (selected) palette.accent else palette.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(palette.accent))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    kind.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                ProviderBadge(kind.access)
            }
            Text(
                when {
                    inVault -> "key in vault · e.g. " + if (kind.requiresBaseUrl) "your endpoint" else kind.sampleTitle
                    kind.requiresBaseUrl -> "needs your endpoint"
                    else -> "e.g. " + kind.sampleTitle
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (inVault) palette.success else palette.textMuted,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
        when {
            selected -> Icon(Icons.Rounded.Bolt, null, tint = palette.accent, modifier = Modifier.size(16.dp))
            inVault -> Icon(Icons.Rounded.CheckCircle, null, tint = palette.success, modifier = Modifier.size(16.dp))
        }
    }
}

/** "Free" / "Free tier" / "Paid" pill beside a company, so cost is visible before adding a key. */
@Composable
private fun ProviderBadge(access: ProviderAccess) {
    val palette = LensTheme.palette
    val tint = when (access) {
        ProviderAccess.FREE, ProviderAccess.FREE_TIER -> palette.success
        ProviderAccess.PAID -> palette.textMuted
        ProviderAccess.LOCAL -> palette.accent
        ProviderAccess.BYO -> palette.warning
    }
    Text(
        access.label,
        style = MaterialTheme.typography.labelSmall,
        color = tint,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
) {
    val palette = LensTheme.palette
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.text)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textMuted,
                uncheckedTrackColor = palette.surfaceHigh,
            ),
        )
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val palette = LensTheme.palette
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background((if (granted) palette.accentSoft else palette.warning.copy(alpha = 0.12f))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (granted) palette.accentDeep else palette.warning, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.text)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        }
        if (granted) {
            Icon(Icons.Rounded.CheckCircle, "Granted", tint = palette.success, modifier = Modifier.size(20.dp))
        } else {
            TextButton(onClick = onAction) { Text(actionLabel, color = palette.accent) }
        }
    }
}

@Composable
private fun DangerActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val palette = LensTheme.palette
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(palette.danger.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = palette.danger, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.text)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        }
        TextButton(onClick = onAction) { Text(actionLabel, color = palette.danger) }
    }
}

@Composable
private fun DataRow(label: String, value: String) {
    val palette = LensTheme.palette
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
        Text(value, style = MaterialTheme.typography.titleSmall, color = palette.text)
    }
}

@Composable
private fun OutlinedButtonSmall(label: String, onClick: () -> Unit, tint: androidx.compose.ui.graphics.Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, tint.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .pressable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}
