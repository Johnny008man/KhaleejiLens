@file:OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)

package com.khaleejilens.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khaleejilens.R
import com.khaleejilens.data.provider.ProviderKind
import com.khaleejilens.domain.engine.ChatMode
import com.khaleejilens.domain.engine.ChatPersona
import com.khaleejilens.domain.engine.ChatPersonas
import com.khaleejilens.domain.engine.DialectGuide
import com.khaleejilens.domain.engine.DialectGuides
import com.khaleejilens.domain.engine.GuidePhrase
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.ui.components.ReadableWidth
import com.khaleejilens.ui.theme.LensTheme
import com.khaleejilens.util.Speech

@Composable
fun ChatScreen(vm: ChatViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        vm.bindPlatform(
            speak = { request, onFinished -> Speech.speak(context, request.text, request.languageTag, onFinished) },
            stop = { Speech.stop() },
        )
    }
    ChatScreen(
        state = state,
        onInput = vm::onInputChanged,
        onSend = { vm.send() },
        onSuggestion = vm::suggest,
        onClear = vm::requestClear,
        onConfirmClear = vm::confirmClear,
        onDismissClear = vm::dismissClear,
        onDeleteLine = vm::deleteLine,
        onDismissError = vm::dismissError,
        onPickProvider = vm::chooseProvider,
        onRetry = vm::retry,
        onStop = vm::stop,
        onPickDialect = vm::chooseDialect,
        onSpeakGuide = vm::speakGuide,
        onSpeakLine = vm::speakLine,
        onStopSpeaking = vm::stopSpeaking,
        onAskAbout = vm::askAbout,
        onPickMode = vm::chooseMode,
        onPickPersona = vm::choosePersona,
        onHint = vm::askHint,
        onToggleVoice = vm::toggleVoice,
    )
}

@Composable
fun ChatScreen(
    state: ChatUiState,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onSuggestion: (String) -> Unit,
    onClear: () -> Unit,
    onConfirmClear: () -> Unit = {},
    onDismissClear: () -> Unit = {},
    onDeleteLine: (ChatLine) -> Unit = {},
    onDismissError: () -> Unit,
    onPickProvider: (ProviderKind) -> Unit = {},
    onRetry: () -> Unit = {},
    onStop: () -> Unit = {},
    onPickDialect: (Dialect) -> Unit = {},
    onSpeakGuide: () -> Unit = {},
    onSpeakLine: (ChatLine) -> Unit = {},
    onStopSpeaking: () -> Unit = {},
    onAskAbout: () -> Unit = {},
    onPickMode: (ChatMode) -> Unit = {},
    onPickPersona: (ChatPersona) -> Unit = {},
    onHint: () -> Unit = {},
    onToggleVoice: () -> Unit = {},
) {
    val palette = LensTheme.palette
    val listState = rememberLazyListState()
    val guide = DialectGuides.of(state.settings.targetDialect)
    var guideSignal by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.lines.size) {
        if (state.lines.isNotEmpty()) runCatching { listState.animateScrollToItem(state.lines.lastIndex) }
    }

    if (state.confirmingClear) {
        AlertDialog(
            onDismissRequest = onDismissClear,
            containerColor = palette.surface,
            titleContentColor = palette.text,
            textContentColor = palette.textMuted,
            title = { Text(stringResource(R.string.chat_clear_title)) },
            text = { Text(stringResource(R.string.chat_clear_body)) },
            confirmButton = {
                TextButton(onClick = onConfirmClear) {
                    Text(stringResource(R.string.chat_clear_confirm), color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissClear) {
                    Text(stringResource(R.string.chat_clear_keep), color = palette.textMuted)
                }
            },
        )
    }

    Box(Modifier.fillMaxSize().background(palette.background), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = ReadableWidth)
                .wrapContentWidth(Alignment.CenterHorizontally)
                .imePadding()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            ChatHeader(
                provider = state.settings.provider,
                saved = state.settings.savedProviders,
                dialect = state.settings.targetDialect,
                mode = state.mode,
                persona = state.persona,
                voice = state.settings.chatVoice,
                canClear = state.lines.isNotEmpty(),
                onClear = onClear,
                onPickProvider = onPickProvider,
                onPickMode = onPickMode,
                onPickPersona = onPickPersona,
                onToggleVoice = onToggleVoice,
                onPickDialect = {
                    onPickDialect(it)
                    guideSignal++
                },
            )

            if (state.mode == ChatMode.ASSISTANT) {
                GuideBar(
                    guide = guide,
                    openSignal = guideSignal,
                    speaking = state.speaking == GUIDE_TOKEN,
                    onSpeak = { if (state.speaking == GUIDE_TOKEN) onStopSpeaking() else onSpeakGuide() },
                    onAsk = onAskAbout,
                )
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (state.lines.isEmpty()) {
                    EmptyChat(mode = state.mode, persona = state.persona, onSuggestion = onSuggestion)
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 12.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.lines, key = { it.id }) { line ->
                            when {
                                line.fromUser -> UserBubble(line.text, onDelete = { onDeleteLine(line) })
                                line.pending -> ThinkingBubble()
                                else -> AssistantBubble(
                                    text = line.text,
                                    speaking = state.speaking == "line:${line.id}",
                                    onSpeak = { onSpeakLine(line) },
                                    onDelete = { onDeleteLine(line) },
                                )
                            }
                        }
                    }
                }
            }

            state.error?.let { message ->
                Surface(
                    color = palette.surfaceAlt,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 2.dp)) {
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.danger,
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = onRetry) { Text(stringResource(R.string.chat_retry)) }
                            TextButton(onClick = onDismissError) { Text(stringResource(R.string.chat_dismiss)) }
                        }
                    }
                }
            }

            if (state.needsKey) {
                Surface(
                    color = palette.accentSoft,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Text(
                        stringResource(R.string.chat_need_key),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.accentDeep,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            InputBar(
                input = state.input,
                sending = state.sending,
                mode = state.mode,
                canHint = state.lines.isNotEmpty() && !state.lines.last().fromUser && !state.sending,
                hinting = state.hinting,
                onInput = onInput,
                onSend = onSend,
                onStop = onStop,
                onHint = onHint,
            )
        }
    }
}

@Composable
private fun ChatHeader(
    provider: ProviderKind,
    saved: Set<ProviderKind>,
    dialect: Dialect,
    mode: ChatMode,
    persona: ChatPersona,
    voice: Boolean,
    canClear: Boolean,
    onClear: () -> Unit,
    onPickProvider: (ProviderKind) -> Unit,
    onPickMode: (ChatMode) -> Unit,
    onPickPersona: (ChatPersona) -> Unit,
    onToggleVoice: () -> Unit,
    onPickDialect: (Dialect) -> Unit,
) {
    val palette = LensTheme.palette
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 2.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.chat_title), style = MaterialTheme.typography.headlineSmall, color = palette.text)
                Text(
                    stringResource(
                        when (mode) {
                            ChatMode.ASSISTANT -> R.string.chat_subtitle
                            ChatMode.CHAT -> R.string.chat_subtitle_chat
                            ChatMode.ROLEPLAY -> R.string.chat_subtitle_roleplay
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (canClear) {
                Surface(
                    color = palette.surfaceAlt,
                    shape = RoundedCornerShape(50),
                    onClick = onClear,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Row(
                        Modifier.padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.chat_clear),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DialectChip(dialect, onPickDialect)
            ProviderChip(provider, saved, onPickProvider)
            ModeChip(mode, onPickMode)
            if (mode == ChatMode.ROLEPLAY) PersonaChip(persona, onPickPersona)
            if (mode != ChatMode.ASSISTANT) VoiceChip(voice, onToggleVoice)
        }
    }
}

/** Assistant, free chat or roleplay; switching starts a clean conversation. */
@Composable
private fun ModeChip(mode: ChatMode, onPick: (ChatMode) -> Unit) {
    val palette = LensTheme.palette
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(color = palette.surfaceAlt, shape = RoundedCornerShape(50), onClick = { open = true }) {
            Row(
                Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(modeLabel(mode)),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                )
                Icon(
                    Icons.Rounded.ExpandMore,
                    stringResource(R.string.chat_mode),
                    tint = palette.textMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ChatMode.entries.forEach { entry ->
                DropdownMenuItem(
                    text = { Text(stringResource(modeLabel(entry))) },
                    onClick = {
                        open = false
                        onPick(entry)
                    },
                    trailingIcon = if (entry == mode) {
                        { Icon(Icons.Rounded.Check, null, tint = palette.accent) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

private fun modeLabel(mode: ChatMode): Int = when (mode) {
    ChatMode.ASSISTANT -> R.string.chat_mode_assistant
    ChatMode.CHAT -> R.string.chat_mode_chat
    ChatMode.ROLEPLAY -> R.string.chat_mode_roleplay
}

/** Reads answers aloud while talking; off makes chat silent. */
@Composable
private fun VoiceChip(voice: Boolean, onToggle: () -> Unit) {
    val palette = LensTheme.palette
    Surface(
        color = if (voice) palette.accentSoft else palette.surfaceAlt,
        shape = RoundedCornerShape(50),
        onClick = onToggle,
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (voice) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                stringResource(R.string.chat_voice),
                tint = if (voice) palette.accentDeep else palette.textMuted,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                stringResource(R.string.chat_voice),
                style = MaterialTheme.typography.labelSmall,
                color = if (voice) palette.accentDeep else palette.textMuted,
                maxLines = 1,
            )
        }
    }
}

/** The character you are talking to in roleplay mode. */
@Composable
private fun PersonaChip(persona: ChatPersona, onPick: (ChatPersona) -> Unit) {
    val palette = LensTheme.palette
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(color = palette.accentSoft, shape = RoundedCornerShape(50), onClick = { open = true }) {
            Row(
                Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    persona.labelEn,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accentDeep,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 116.dp),
                )
                Icon(
                    Icons.Rounded.ExpandMore,
                    stringResource(R.string.chat_persona),
                    tint = palette.accentDeep,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ChatPersonas.all.forEach { entry ->
                DropdownMenuItem(
                    text = { Text("${entry.labelEn}  ·  ${entry.labelAr}") },
                    onClick = {
                        open = false
                        onPick(entry)
                    },
                    trailingIcon = if (entry.id == persona.id) {
                        { Icon(Icons.Rounded.Check, null, tint = palette.accent) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

/** The dialect the assistant answers in; tapping lists every dialect the app ships. */
@Composable
private fun DialectChip(dialect: Dialect, onPick: (Dialect) -> Unit) {
    val palette = LensTheme.palette
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(color = palette.accentSoft, shape = RoundedCornerShape(50), onClick = { open = true }) {
            Row(
                Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(dialect.flag, style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.width(5.dp))
                Text(
                    dialect.labelEn,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accentDeep,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 104.dp),
                )
                Icon(
                    Icons.Rounded.ExpandMore,
                    stringResource(R.string.chat_dialect),
                    tint = palette.accentDeep,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Dialect.entries.forEach { entry ->
                DropdownMenuItem(
                    text = { Text("${entry.flag}  ${entry.labelEn}") },
                    onClick = {
                        open = false
                        onPick(entry)
                    },
                    trailingIcon = if (entry == dialect) {
                        { Icon(Icons.Rounded.Check, null, tint = palette.accent) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun ProviderChip(
    provider: ProviderKind,
    saved: Set<ProviderKind>,
    onPickProvider: (ProviderKind) -> Unit,
) {
    val palette = LensTheme.palette
    var menu by remember { mutableStateOf(false) }
    val switchable = saved.any { it != provider }
    Box {
        Surface(
            color = palette.surfaceAlt,
            shape = RoundedCornerShape(50),
            onClick = { if (switchable) menu = true },
        ) {
            Row(
                Modifier.padding(start = 10.dp, end = if (switchable) 6.dp else 10.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(palette.success))
                Spacer(Modifier.width(6.dp))
                Text(
                    provider.shortName,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                )
                if (switchable) {
                    Icon(
                        Icons.Rounded.ExpandMore,
                        stringResource(R.string.chat_switch_ai),
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            saved.sortedBy { it.shortName }.forEach { kind ->
                DropdownMenuItem(
                    text = { Text(kind.shortName) },
                    onClick = {
                        menu = false
                        onPickProvider(kind)
                    },
                    trailingIcon = if (kind == provider) {
                        { Icon(Icons.Rounded.Check, null, tint = palette.accent) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun EmptyChat(mode: ChatMode, persona: ChatPersona, onSuggestion: (String) -> Unit) {
    val palette = LensTheme.palette
    val compact = LocalConfiguration.current.screenHeightDp < 640
    val title = when (mode) {
        ChatMode.ASSISTANT -> R.string.chat_empty_title
        ChatMode.CHAT -> R.string.chat_empty_title_chat
        ChatMode.ROLEPLAY -> R.string.chat_empty_title_roleplay
    }
    val body = when (mode) {
        ChatMode.ASSISTANT -> R.string.chat_empty_body
        ChatMode.CHAT -> R.string.chat_empty_body_chat
        ChatMode.ROLEPLAY -> R.string.chat_empty_body_roleplay
    }
    val suggestions = if (mode == ChatMode.ASSISTANT) {
        listOf(R.string.chat_q1, R.string.chat_q2, R.string.chat_q3, R.string.chat_q4)
    } else {
        listOf(R.string.chat_q5, R.string.chat_q6, R.string.chat_q7, R.string.chat_q8)
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        if (!compact) {
            Icon(Icons.Rounded.SmartToy, null, tint = palette.accent, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(10.dp))
        }
        Text(stringResource(title), style = MaterialTheme.typography.titleLarge, color = palette.text)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(body, persona.labelEn),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textMuted,
        )
        Spacer(Modifier.height(14.dp))
        suggestions.forEach { id ->
            val text = stringResource(id)
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .border(1.dp, palette.border, RoundedCornerShape(12.dp)),
                onClick = { onSuggestion(text) },
            ) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.text,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun UserBubble(text: String, onDelete: () -> Unit) {
    val palette = LensTheme.palette
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Box {
            Surface(
                color = palette.accent,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp),
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .combinedClickable(onClick = {}, onLongClick = { menu = true }),
            ) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.onAccent,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.chat_delete_message)) },
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = palette.textMuted) },
                    onClick = {
                        menu = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun AssistantBubble(text: String, speaking: Boolean, onSpeak: () -> Unit, onDelete: () -> Unit) {
    val palette = LensTheme.palette
    val clipboard = LocalClipboardManager.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp),
            modifier = Modifier.widthIn(max = 340.dp).border(1.dp, palette.border, RoundedCornerShape(16.dp)),
        ) {
            Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 4.dp)) {
                Text(text, style = MaterialTheme.typography.bodyLarge, color = palette.text)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    IconButton(onClick = onSpeak, modifier = Modifier.size(32.dp)) {
                        Icon(
                            if (speaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                            stringResource(if (speaking) R.string.chat_guide_stop_speaking else R.string.chat_speak_reply),
                            tint = if (speaking) palette.accent else palette.textMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(text)) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            stringResource(R.string.chat_copy),
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            stringResource(R.string.chat_delete_message),
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinkingBubble() {
    val palette = LensTheme.palette
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(color = palette.surface, shape = RoundedCornerShape(16.dp)) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = palette.accent,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.chat_thinking),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                )
            }
        }
    }
}

@Composable
private fun InputBar(
    input: String,
    sending: Boolean,
    mode: ChatMode,
    canHint: Boolean,
    hinting: Boolean,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onHint: () -> Unit,
) {
    val palette = LensTheme.palette
    val placeholder = when (mode) {
        ChatMode.ASSISTANT -> R.string.chat_placeholder
        ChatMode.CHAT -> R.string.chat_placeholder_chat
        ChatMode.ROLEPLAY -> R.string.chat_placeholder_roleplay
    }
    Surface(color = palette.surface, tonalElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = onInput,
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(stringResource(placeholder), style = MaterialTheme.typography.bodyMedium)
                },
                shape = RoundedCornerShape(20.dp),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (input.isNotBlank() && !sending) onSend() }),
            )
            if (mode != ChatMode.ASSISTANT) {
                if (hinting) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(horizontal = 12.dp).size(20.dp),
                        strokeWidth = 2.dp,
                        color = palette.accent,
                    )
                } else {
                    IconButton(onClick = onHint, enabled = canHint) {
                        Icon(
                            Icons.Rounded.Lightbulb,
                            stringResource(R.string.chat_hint),
                            tint = if (canHint) palette.accentDeep else palette.textMuted,
                        )
                    }
                }
            }
            if (sending) {
                IconButton(onClick = onStop) {
                    Icon(Icons.Rounded.StopCircle, stringResource(R.string.chat_stop), tint = palette.accent)
                }
            } else {
                IconButton(
                    onClick = onSend,
                    enabled = input.isNotBlank(),
                ) {
                    Icon(
                        Icons.Rounded.Send,
                        stringResource(R.string.chat_send),
                        tint = if (input.isNotBlank()) palette.accent else palette.textMuted,
                    )
                }
            }
        }
    }
}


private const val GUIDE_TOKEN = "guide"

/**
 * The dialect strip under the header: one line, always visible, so choosing a dialect leaves proof
 * on the screen. Tapping it opens the greeting, the reply to give, phrases and the country tips.
 */
@Composable
private fun GuideBar(
    guide: DialectGuide,
    openSignal: Int,
    speaking: Boolean,
    onSpeak: () -> Unit,
    onAsk: () -> Unit,
) {
    val palette = LensTheme.palette
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(openSignal) {
        if (openSignal > 0) open = true
    }
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp)),
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(guide.dialect.flag, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.chat_guide),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.text,
                    )
                    Text(
                        guide.country,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onSpeak, modifier = Modifier.size(34.dp)) {
                    Icon(
                        if (speaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                        stringResource(if (speaking) R.string.chat_guide_stop_speaking else R.string.chat_guide_hear),
                        tint = if (speaking) palette.accent else palette.textMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = { open = !open }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        stringResource(R.string.chat_guide),
                        tint = palette.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (open) {
                Column(
                    Modifier
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 6.dp),
                ) {
                    GuideLine(stringResource(R.string.chat_guide_greeting), guide.greeting)
                    Spacer(Modifier.height(6.dp))
                    GuideLine(stringResource(R.string.chat_guide_reply), guide.reply)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.chat_guide_phrases),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accentDeep,
                    )
                    guide.phrases.forEach { phrase ->
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(phrase.arabic, style = MaterialTheme.typography.bodyLarge, color = palette.text)
                                Text(
                                    "${phrase.arabizi} · ${phrase.english}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.chat_guide_tips),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accentDeep,
                    )
                    guide.tips.forEach { tip ->
                        Text(
                            "• $tip",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onAsk, modifier = Modifier.padding(0.dp)) {
                        Text(stringResource(R.string.chat_guide_ask), color = palette.accentDeep)
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideLine(label: String, phrase: GuidePhrase) {
    val palette = LensTheme.palette
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
        Text(phrase.arabic, style = MaterialTheme.typography.titleMedium, color = palette.text)
        Text(
            "${phrase.arabizi} · ${phrase.english}",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
        )
    }
}
