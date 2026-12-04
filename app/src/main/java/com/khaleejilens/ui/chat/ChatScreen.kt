package com.khaleejilens.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.StopCircle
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khaleejilens.R
import com.khaleejilens.data.provider.ProviderKind
import com.khaleejilens.ui.components.ReadableWidth
import com.khaleejilens.ui.theme.LensTheme

@Composable
fun ChatScreen(vm: ChatViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    ChatScreen(
        state = state,
        onInput = vm::onInputChanged,
        onSend = { vm.send() },
        onSuggestion = vm::suggest,
        onClear = vm::clear,
        onDismissError = vm::dismissError,
        onPickProvider = vm::chooseProvider,
        onRetry = vm::retry,
        onStop = vm::stop,
    )
}

@Composable
fun ChatScreen(
    state: ChatUiState,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onSuggestion: (String) -> Unit,
    onClear: () -> Unit,
    onDismissError: () -> Unit,
    onPickProvider: (ProviderKind) -> Unit = {},
    onRetry: () -> Unit = {},
    onStop: () -> Unit = {},
) {
    val palette = LensTheme.palette
    val listState = rememberLazyListState()

    LaunchedEffect(state.lines.size) {
        if (state.lines.isNotEmpty()) runCatching { listState.animateScrollToItem(state.lines.lastIndex) }
    }

    Box(Modifier.fillMaxSize().background(palette.background), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = ReadableWidth)
                .wrapContentWidth(Alignment.CenterHorizontally)
                .imePadding()
                .navigationBarsPadding(),
        ) {
            ChatHeader(
                provider = state.settings.provider,
                model = state.settings.model,
                saved = state.settings.savedProviders,
                canClear = state.lines.isNotEmpty(),
                onClear = onClear,
                onPickProvider = onPickProvider,
            )

            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (state.lines.isEmpty()) {
                    EmptyChat(onSuggestion = onSuggestion)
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
                                line.fromUser -> UserBubble(line.text)
                                line.pending -> ThinkingBubble()
                                else -> AssistantBubble(line.text)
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
                onInput = onInput,
                onSend = onSend,
                onStop = onStop,
            )
        }
    }
}

@Composable
private fun ChatHeader(
    provider: ProviderKind,
    model: String,
    saved: Set<ProviderKind>,
    canClear: Boolean,
    onClear: () -> Unit,
    onPickProvider: (ProviderKind) -> Unit,
) {
    val palette = LensTheme.palette
    var menu by remember { mutableStateOf(false) }
    val switchable = saved.any { it != provider }
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.chat_title), style = MaterialTheme.typography.headlineSmall, color = palette.text)
            Text(
                stringResource(R.string.chat_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
            )
        }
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
                        if (model.isBlank()) provider.shortName else "${provider.shortName} · $model",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 168.dp),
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
        if (canClear) {
            IconButton(onClick = onClear) {
                Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.chat_clear), tint = palette.textMuted)
            }
        }
    }
}

@Composable
private fun EmptyChat(onSuggestion: (String) -> Unit) {
    val palette = LensTheme.palette
    val compact = LocalConfiguration.current.screenHeightDp < 640
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        if (!compact) {
            Icon(Icons.Rounded.SmartToy, null, tint = palette.accent, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(10.dp))
        }
        Text(stringResource(R.string.chat_empty_title), style = MaterialTheme.typography.titleLarge, color = palette.text)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.chat_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textMuted,
        )
        Spacer(Modifier.height(14.dp))
        listOf(R.string.chat_q1, R.string.chat_q2, R.string.chat_q3, R.string.chat_q4).forEach { id ->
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
private fun UserBubble(text: String) {
    val palette = LensTheme.palette
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            color = palette.accent,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp),
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.onAccent,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun AssistantBubble(text: String) {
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
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    val palette = LensTheme.palette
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
                    Text(stringResource(R.string.chat_placeholder), style = MaterialTheme.typography.bodyMedium)
                },
                shape = RoundedCornerShape(20.dp),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (input.isNotBlank() && !sending) onSend() }),
            )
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

