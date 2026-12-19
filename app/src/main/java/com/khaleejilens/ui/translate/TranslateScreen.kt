@file:OptIn(ExperimentalLayoutApi::class)

package com.khaleejilens.ui.translate

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GTranslate
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khaleejilens.R
import com.khaleejilens.domain.engine.ScriptKind
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.Gender
import com.khaleejilens.domain.model.Register
import com.khaleejilens.domain.model.TranslationResult
import com.khaleejilens.domain.model.TranslationVariant
import com.khaleejilens.domain.model.WordBreakdown
import com.khaleejilens.ui.components.Chip
import com.khaleejilens.ui.components.DialectSelector
import com.khaleejilens.ui.components.SourcePickerSheet
import com.khaleejilens.ui.components.TargetPickerSheet
import com.khaleejilens.ui.components.TargetSelector
import com.khaleejilens.ui.components.HairlineDivider
import com.khaleejilens.ui.components.LensCard
import com.khaleejilens.ui.components.ReadableWidth
import com.khaleejilens.ui.components.SectionLabel
import com.khaleejilens.ui.components.SourceSelector
import com.khaleejilens.ui.components.pressable
import com.khaleejilens.ui.theme.LensTheme
import com.khaleejilens.ui.theme.arabicStyle
import kotlinx.coroutines.launch

@Composable
fun TranslateScreen(
    viewModel: TranslateViewModel,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = LensTheme.palette
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    var correctionNote by remember { mutableStateOf("") }
    var pickerOpen by remember { mutableStateOf(false) }
    var sourcePickerOpen by remember { mutableStateOf(false) }

    if (sourcePickerOpen) {
        SourcePickerSheet(
            settings = state.settings,
            onSource = {
                viewModel.setSource(it)
                sourcePickerOpen = false
            },
            onDismiss = { sourcePickerOpen = false },
        )
    }

    if (pickerOpen) {
        TargetPickerSheet(
            settings = state.settings,
            onLanguage = {
                viewModel.setTargetLanguage(it)
                pickerOpen = false
            },
            onDialect = {
                viewModel.setTarget(it)
                pickerOpen = false
            },
            onDismiss = { pickerOpen = false },
        )
    }

    LaunchedEffect(state.settings.speakOnTranslate) {
        // Platform bindings live in the Activity; this keeps the VM free of Context.
        viewModel.bindPlatform(
            speak = { text -> com.khaleejilens.util.Speech.speak(context, text) },
            copy = { text -> clipboard.setText(AnnotatedString(text)) },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .imePadding()
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = ReadableWidth),
        contentPadding = PaddingValues(bottom = 120.dp),
    ) {
        item {
            TranslateHeader(
                settings = state.settings,
                onOpenSettings = onOpenSettings,
            )
        }

        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val stacked = maxWidth < 420.dp
                    if (stacked) {
                        Column {
                            SourceSelector(
                                settings = state.settings,
                                onClick = { sourcePickerOpen = true },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            SwapDirectionButton(
                                vertical = true,
                                onClick = viewModel::swapDirection,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .padding(vertical = 6.dp),
                            )
                            TargetSelector(
                                settings = state.settings,
                                onClick = { pickerOpen = true },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            SourceSelector(
                                settings = state.settings,
                                onClick = { sourcePickerOpen = true },
                                modifier = Modifier.weight(0.38f),
                            )
                            SwapDirectionButton(
                                vertical = false,
                                onClick = viewModel::swapDirection,
                            )
                            TargetSelector(
                                settings = state.settings,
                                onClick = { pickerOpen = true },
                                modifier = Modifier.weight(0.62f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))

                InputCard(
                    state = state,
                    focusRequester = focusRequester,
                    onInput = viewModel::onInputChanged,
                    onClear = viewModel::clear,
                    onPaste = {
                        val clip = clipboard.getText()
                        if (clip != null) viewModel.onPaste(clip.text)
                    },
                    onGender = viewModel::setGender,
                    onRegister = viewModel::setRegister,
                )

                Spacer(Modifier.height(14.dp))
                TranslateButton(
                    label = "Translate to ${state.settings.targetLabel}",
                    loading = state.isLoading,
                    enabled = state.input.isNotBlank(),
                    onClick = {
                        keyboard?.hide()
                        viewModel.translate(manual = true)
                    },
                )
                Spacer(Modifier.height(18.dp))
            }
        }

        if (state.needsKey) {
            item {
                KeyMissingCard(
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
        }

        state.error?.let { message ->
            item {
                ErrorCard(
                    message = message,
                    onRetry = viewModel::retry,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
            }
        }

        item {
            Crossfade(targetState = state.isLoading && state.result == null, label = "result") { loading ->
                if (loading) {
                    ResultSkeleton(Modifier.padding(horizontal = 20.dp))
                }
            }
        }

        state.result?.let { result ->
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    if (state.isLoading) {
                        Column(Modifier.padding(bottom = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = palette.accent)
                                Spacer(Modifier.width(8.dp))
                                Text("Translating again…", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                            }
                            Text(
                                "Below is the previous answer until the new one lands.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                modifier = Modifier.padding(start = 22.dp, top = 2.dp),
                            )
                        }
                    }

                    if (state.correctionMode) {
                        CorrectionCard(
                            draft = state.correctionDraft,
                            note = correctionNote,
                            onDraft = viewModel::setCorrectionDraft,
                            onNote = { correctionNote = it },
                            onCancel = {
                                correctionNote = ""
                                viewModel.cancelCorrection()
                            },
                            onSave = {
                                viewModel.submitCorrection(correctionNote)
                                correctionNote = ""
                            },
                        )
                        Spacer(Modifier.height(12.dp))
                    } else {
                        ResultCard(
                            result = result,
                            showHarakat = state.settings.includeHarakat,
                            onCopy = {
                                clipboard.setText(AnnotatedString(result.primary))
                                viewModel.dismissToast()
                            },
                            onSpeak = { com.khaleejilens.util.Speech.speak(context, result.primary) },
                            onSave = viewModel::saveCurrentResult,
                            onCorrect = viewModel::startCorrection,
                        )
                        Spacer(Modifier.height(12.dp))
                    }

                    if (state.showWordBreakdown && result.words.isNotEmpty()) {
                        SectionLabel("Word by word", trailing = {
                            Text(
                                "${result.words.size} tokens",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                            )
                        })
                        WordLedger(
                            words = result.words,
                            savedWords = state.savedWords,
                            onSave = viewModel::saveWord,
                        )
                        Spacer(Modifier.height(16.dp))
                    }

                    if (result.alternatives.isNotEmpty() || result.regionalAlternatives.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.more_translations_title))
                        MoreTranslationsCard(result) { text -> clipboard.setText(AnnotatedString(text)) }
                        Spacer(Modifier.height(16.dp))
                    }

                    if (result.replies.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.reply_title))
                        ReplyCard(result) { text -> clipboard.setText(AnnotatedString(text)) }
                        Spacer(Modifier.height(16.dp))
                    }

                    if (result.falseFriends.isNotEmpty()) {
                        SectionLabel("False friends")
                        FalseFriendList(result)
                        Spacer(Modifier.height(16.dp))
                    }

                    if (result.grammarNotes.isNotEmpty()) {
                        SectionLabel("Why it works this way")
                        GrammarList(result)
                        Spacer(Modifier.height(16.dp))
                    }

                    if (result.warnings.isNotEmpty()) {
                        WarningBlock(result)
                        Spacer(Modifier.height(12.dp))
                    }

                    FooterMeta(result)
                    Spacer(Modifier.height(24.dp))
                }
            }
        }

        if (state.result == null && !state.isLoading && state.input.isBlank()) {
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Spacer(Modifier.height(8.dp))
                    StarterPrompts(
                        dialect = state.settings.targetDialect,
                        onPick = {
                            viewModel.onInputChanged(it)
                            scope.launch { focusRequester.requestFocus() }
                        },
                    )
                    Spacer(Modifier.height(18.dp))
                    GlossaryTeaser(dialect = state.settings.targetDialect)
                }
            }
        }
    }

    AnimatedVisibility(visible = state.toast != null) {
        state.toast?.let { toast ->
            LaunchedEffect(toast) {
                kotlinx.coroutines.delay(2200)
                viewModel.dismissToast()
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.accentDeep)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(toast, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun TranslateHeader(
    settings: com.khaleejilens.data.settings.AppSettings,
    onOpenSettings: () -> Unit,
) {
    val palette = LensTheme.palette
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
            .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(palette.accent),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("ع", color = palette.onAccent, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "KhaleejiLens",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text,
                )
                Text(
                    "Gulf Arabic, dialect-accurate",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = palette.textMuted)
            }
        }
        if (!settings.hasKey) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.warning.copy(alpha = 0.10f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = palette.warning, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "No API key yet — add one in Settings to translate.",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.warning,
                )
            }
        }
    }
}

@Composable
private fun SwapDirectionButton(
    vertical: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LensTheme.palette
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(palette.surfaceAlt)
            .border(1.dp, palette.border, CircleShape)
            .pressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (vertical) Icons.Rounded.SwapVert else Icons.Rounded.SwapHoriz,
            contentDescription = stringResource(R.string.swap_direction),
            tint = palette.accent,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun InputCard(
    state: TranslateUiState,
    focusRequester: FocusRequester,
    onInput: (String) -> Unit,
    onClear: () -> Unit,
    onPaste: () -> Unit,
    onGender: (Gender) -> Unit,
    onRegister: (Register) -> Unit,
) {
    val palette = LensTheme.palette
    LensCard(contentPadding = PaddingValues(0.dp), background = palette.surface) {
        OutlinedTextField(
            value = state.input,
            onValueChange = onInput,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 132.dp)
                .padding(4.dp)
                .focusRequester(focusRequester),
            placeholder = {
                Text(
                    "Paste a message, a caption, a game chat…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textMuted.copy(alpha = 0.8f),
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontSize = if (state.scriptKind == ScriptKind.ARABIC) 19.sp else 16.sp,
                lineHeight = if (state.scriptKind == ScriptKind.ARABIC) 32.sp else 24.sp,
            ),
            maxLines = 8,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                cursorColor = palette.accent,
            ),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScriptBadge(state.scriptKind)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onPaste) {
                Icon(Icons.Rounded.ContentPaste, null, Modifier.size(16.dp), tint = palette.textMuted)
                Spacer(Modifier.width(6.dp))
                Text("Paste", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
            }
            if (state.input.isNotBlank()) {
                TextButton(onClick = onClear) {
                    Text("Clear", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                }
            }
        }

        HairlineDivider()

        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Gender.entries.forEach { gender ->
                    Chip(
                        label = if (gender == Gender.MASCULINE) "Speaking as he" else "Speaking as she",
                        selected = state.settings.gender == gender,
                        onClick = { onGender(gender) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Register.entries.forEach { register ->
                    Chip(
                        label = register.label,
                        selected = state.settings.register == register,
                        onClick = { onRegister(register) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ScriptBadge(kind: ScriptKind) {
    val palette = LensTheme.palette
    val (label, tint) = when (kind) {
        ScriptKind.ARABIC -> "Arabic script" to palette.accentDeep
        ScriptKind.ARABIC_LATIN -> "Arabic + Latin" to palette.accentDeep
        ScriptKind.ARABIZI -> "Arabizi detected" to palette.warning
        ScriptKind.LATIN -> "Latin script" to palette.textMuted
        ScriptKind.EMPTY -> "Auto-detect" to palette.textMuted
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (kind == ScriptKind.EMPTY) Color.Transparent else tint.copy(alpha = 0.10f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (kind != ScriptKind.EMPTY) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(tint),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun TranslateButton(label: String, loading: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val palette = LensTheme.palette
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.accent,
            contentColor = palette.onAccent,
            disabledContainerColor = palette.surfaceHigh,
            disabledContentColor = palette.textMuted,
        ),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = palette.onAccent,
            )
            Spacer(Modifier.width(10.dp))
            Text("Working the dialect…", style = MaterialTheme.typography.labelLarge)
        } else {
            Icon(Icons.Rounded.Translate, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ResultCard(
    result: TranslationResult,
    showHarakat: Boolean,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onSave: () -> Unit,
    onCorrect: () -> Unit,
) {
    val palette = LensTheme.palette
    var mode by remember(result.primary) { mutableStateOf(ResultMode.PRIMARY) }
    val options = buildList {
        add(ResultMode.PRIMARY to "Dialect")
        if (showHarakat && result.harakat != null) add(ResultMode.HARAKAT to "Harakat")
        if (result.arabizi != null) add(ResultMode.ARABIZI to "Arabizi")
        if (result.msa != null) add(ResultMode.MSA to "MSA")
        if (result.literal != null) add(ResultMode.LITERAL to "Literal")
    }
    val visibleText = when (mode) {
        ResultMode.PRIMARY -> result.primary
        ResultMode.HARAKAT -> result.harakat ?: result.primary
        ResultMode.ARABIZI -> result.arabizi ?: result.primary
        ResultMode.MSA -> result.msa ?: result.primary
        ResultMode.LITERAL -> result.literal ?: result.primary
    }
    val dialect = Dialect.fromId(result.targetDialect)

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(20.dp)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(palette.accentSoft.copy(alpha = 0.55f))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(dialect.flag, fontSize = 14.sp, maxLines = 1)
            Text(
                "${dialect.labelEn} · ${dialect.region.labelEn}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.accentDeep,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            ConfidenceChip(result.confidence)
        }

        Text(
            text = visibleText,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            style = if (mode == ResultMode.LITERAL) {
                MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic, lineHeight = 26.sp)
            } else if (mode == ResultMode.ARABIZI) {
                MaterialTheme.typography.headlineSmall.copy(lineHeight = 34.sp)
            } else {
                arabicStyle(size = 26, weight = FontWeight.Medium)
            },
            color = palette.text,
        )

        if (options.size > 1) {
            FlowRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                options.forEach { (value, label) ->
                    Chip(label = label, selected = mode == value, onClick = { mode = value })
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HairlineDivider()
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCopy) {
                Icon(Icons.Rounded.ContentCopy, "Copy translation", tint = palette.textMuted, modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = onSpeak) {
                Icon(Icons.Rounded.VolumeUp, "Speak translation", tint = palette.textMuted, modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = onSave) {
                Icon(Icons.Rounded.BookmarkAdd, "Save to wordbook", tint = palette.textMuted, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onCorrect) {
                Icon(Icons.Rounded.EditNote, null, Modifier.size(16.dp), tint = palette.accentDeep)
                Spacer(Modifier.width(6.dp))
                Text("Not quite?", style = MaterialTheme.typography.labelMedium, color = palette.accentDeep)
            }
        }
    }
}

private enum class ResultMode { PRIMARY, HARAKAT, ARABIZI, MSA, LITERAL }

@Composable
private fun ConfidenceChip(confidence: String) {
    val palette = LensTheme.palette
    val (label, tint) = when (confidence) {
        "high" -> "High confidence" to palette.success
        "low" -> "Low confidence" to palette.danger
        else -> "Check with a local" to palette.warning
    }
    Row(
        Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.12f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(tint))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun CorrectionCard(
    draft: String,
    note: String,
    onDraft: (String) -> Unit,
    onNote: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val palette = LensTheme.palette
    LensCard(background = palette.accentSoft.copy(alpha = 0.6f)) {
        Text("Teach the lens", style = MaterialTheme.typography.titleMedium, color = palette.accentDeep)
        Spacer(Modifier.height(4.dp))
        Text(
            "Fix the wording the way you would actually say it. It is stored on this device and applied to this dialect next time.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = draft,
            onValueChange = onDraft,
            modifier = Modifier.fillMaxWidth(),
            textStyle = arabicStyle(size = 20),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.border,
                focusedContainerColor = palette.surface,
                unfocusedContainerColor = palette.surface,
            ),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = note,
            onValueChange = onNote,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Why? (optional)", style = MaterialTheme.typography.bodySmall) },
            textStyle = MaterialTheme.typography.bodyMedium,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.border,
                focusedContainerColor = palette.surface,
                unfocusedContainerColor = palette.surface,
            ),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onSave,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
            ) { Text("Save correction", style = MaterialTheme.typography.labelLarge) }
            TextButton(onClick = onCancel) { Text("Cancel", color = palette.textMuted) }
        }
    }
}

@Composable
private fun WordLedger(
    words: List<WordBreakdown>,
    savedWords: Set<String>,
    onSave: (word: String, meaning: String, arabizi: String, note: String) -> Unit,
) {
    val palette = LensTheme.palette
    LensCard(contentPadding = PaddingValues(0.dp)) {
        words.forEachIndexed { index, word ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .pressable {
                        onSave(word.word, word.meaning, word.arabizi, word.note.orEmpty())
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            word.word,
                            style = arabicStyle(size = 21, weight = FontWeight.SemiBold),
                            color = palette.text,
                        )
                        if (word.arabizi.isNotBlank()) {
                            Spacer(Modifier.width(10.dp))
                            Text(
                                word.arabizi,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent,
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        buildString {
                            append(word.meaning)
                            if (word.pos.isNotBlank()) append(" · ${word.pos}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                    )
                    word.preposition?.let {
                        Text(
                            "takes ${PrepositionMeanings.withMeaning(it)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.warning,
                        )
                    }
                    word.note?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            fontStyle = FontStyle.Italic,
                        )
                    }
                }
                if (savedWords.contains(word.word)) {
                    Text("saved", style = MaterialTheme.typography.labelSmall, color = palette.success)
                } else {
                    Icon(
                        Icons.Rounded.BookmarkAdd,
                        contentDescription = "Save ${word.word}",
                        tint = palette.border,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (index != words.lastIndex) HairlineDivider(Modifier.padding(start = 16.dp))
        }
    }
}

/**
 * The Google-Translate-style "More translations" block: every rewrite of the line, tagged with the
 * register it belongs to, plus the Gulf cross-dialect rows when the model returned any. Collapses to
 * a single header so it never pushes the words and notes off the screen.
 */
@Composable
private fun MoreTranslationsCard(result: TranslationResult, onCopy: (String) -> Unit) {
    val palette = LensTheme.palette
    var open by remember(result.primary) { mutableStateOf(true) }
    val variants = result.alternatives
    val regional = result.regionalAlternatives
    LensCard(contentPadding = PaddingValues(0.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (variants.isEmpty()) stringResource(R.string.more_translations_gulf_only)
                    else pluralStringResource(R.plurals.more_translations_ways, variants.size, variants.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.text,
                )
                Text(
                    if (variants.isEmpty()) stringResource(R.string.more_translations_gulf_subtitle)
                    else stringResource(R.string.more_translations_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                )
            }
            TextButton(onClick = { open = !open }) {
                Text(
                    stringResource(if (open) R.string.more_translations_collapse else R.string.more_translations_show),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentDeep,
                )
            }
        }
        AnimatedVisibility(open) {
            Column(Modifier.fillMaxWidth()) {
                variants.forEachIndexed { index, variant ->
                    if (index > 0) HairlineDivider(Modifier.padding(horizontal = 18.dp))
                    VariantRow(variant, onCopy)
                }
                if (regional.isNotEmpty()) {
                    if (variants.isNotEmpty()) HairlineDivider(Modifier.padding(horizontal = 18.dp))
                    Text(
                        stringResource(R.string.more_translations_gulf_only),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 2.dp),
                    )
                    regional.forEach { variant ->
                        val dialect = Dialect.fromId(variant.dialect)
                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
                            Text(
                                "${dialect.flag} ${dialect.labelEn}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(112.dp),
                            )
                            Text(
                                variant.text,
                                style = arabicStyle(size = 18),
                                color = palette.text,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

/**
 * "How to reply": the lines the other person says back to a greeting, blessing or condolence, with
 * their own copy button. Rows reuse [VariantRow] and carry no tier, so no register chip shows.
 */
@Composable
private fun ReplyCard(result: TranslationResult, onCopy: (String) -> Unit) {
    LensCard(contentPadding = PaddingValues(0.dp)) {
        Text(
            stringResource(R.string.reply_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = LensTheme.palette.textMuted,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp),
        )
        result.replies.forEachIndexed { index, reply ->
            if (index > 0) HairlineDivider(Modifier.padding(horizontal = 18.dp))
            VariantRow(reply, onCopy)
        }
    }
}

@Composable
private fun VariantRow(variant: TranslationVariant, onCopy: (String) -> Unit) {
    val palette = LensTheme.palette
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            variant.tier.takeIf { it.isNotBlank() }?.let { TierTag(it) }
            Text(
                variant.text,
                style = arabicStyle(size = 20).copy(textDirection = TextDirection.Content),
                color = palette.text,
                modifier = Modifier.fillMaxWidth(),
            )
            if (variant.arabizi.isNotBlank()) {
                Text(
                    variant.arabizi,
                    style = MaterialTheme.typography.labelSmall,
                    fontStyle = FontStyle.Italic,
                    color = palette.textMuted,
                )
            }
            if (variant.note.isNotBlank()) {
                Text(
                    variant.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                )
            }
        }
        IconButton(onClick = { onCopy(variant.text) }, modifier = Modifier.size(44.dp)) {
            Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = stringResource(R.string.more_translations_copy),
                tint = palette.textMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun TierTag(tier: String) {
    val palette = LensTheme.palette
    val label = stringResource(
        when (tier) {
            TranslationVariant.LOCAL -> R.string.tier_local
            TranslationVariant.POLITE -> R.string.tier_polite
            TranslationVariant.PRO -> R.string.tier_pro
            TranslationVariant.SLANG -> R.string.tier_slang
            TranslationVariant.CLASSIC -> R.string.tier_classic
            TranslationVariant.FORMAL -> R.string.tier_formal
            else -> R.string.tier_standard
        },
    )
    Text(
        label.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = palette.accentDeep,
        letterSpacing = 0.8.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(palette.accent.copy(alpha = 0.14f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun FalseFriendList(result: TranslationResult) {
    val palette = LensTheme.palette
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        result.falseFriends.forEach { ff ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.warning.copy(alpha = 0.08f))
                    .border(1.dp, palette.warning.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
            ) {
                Icon(Icons.Rounded.Lightbulb, null, tint = palette.warning, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        ff.word,
                        style = arabicStyle(size = 19, weight = FontWeight.SemiBold),
                        color = palette.text,
                    )
                    Text(
                        "Looks like: ${ff.apparent}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                    )
                    Text(
                        "Actually: ${ff.actual}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.text,
                    )
                }
            }
        }
    }
}

@Composable
private fun GrammarList(result: TranslationResult) {
    val palette = LensTheme.palette
    var open by remember { mutableStateOf(0) }
    LensCard {
        result.grammarNotes.forEachIndexed { index, note ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .pressable { open = if (open == index) -1 else index }
                    .padding(vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "0${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        modifier = Modifier.width(26.dp),
                    )
                    Text(
                        note.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.text,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        null,
                        tint = palette.border,
                        modifier = Modifier.size(14.dp),
                    )
                }
                AnimatedVisibility(visible = open == index) {
                    Text(
                        note.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        modifier = Modifier.padding(start = 26.dp, top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WarningBlock(result: TranslationResult) {
    val palette = LensTheme.palette
    LensCard(background = palette.danger.copy(alpha = 0.06f), border = false) {
        Row {
            Icon(Icons.Rounded.WarningAmber, null, tint = palette.danger, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                result.warnings.forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = palette.text)
                }
                if (result.medicalTerms.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Medical terms kept precise: ${result.medicalTerms.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun FooterMeta(result: TranslationResult) {
    val palette = LensTheme.palette
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            result.model?.let { "via $it" } ?: "KhaleejiLens engine",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
        )
        if (result.elapsedMs > 0) {
            Text(
                "${(result.elapsedMs / 100) / 10.0}s",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
            )
        }
        if (result.fromCache) {
            Text("cached", style = MaterialTheme.typography.labelSmall, color = palette.accent)
        }
    }
}

@Composable
private fun ResultSkeleton(modifier: Modifier = Modifier) {
    val palette = LensTheme.palette
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "alpha",
    )
    LensCard(modifier = modifier, contentPadding = PaddingValues(18.dp)) {
        Box(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(6.dp)).background(palette.surfaceHigh.copy(alpha = alpha)))
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth(0.85f).height(34.dp).clip(RoundedCornerShape(8.dp)).background(palette.surfaceHigh.copy(alpha = alpha)))
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth(0.6f).height(14.dp).clip(RoundedCornerShape(6.dp)).background(palette.surfaceHigh.copy(alpha = alpha)))
    }
}

@Composable
private fun KeyMissingCard(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LensTheme.palette
    LensCard(modifier = modifier, background = palette.accentSoft.copy(alpha = 0.5f), border = false) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = palette.accentDeep, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Bring your own key", style = MaterialTheme.typography.titleSmall, color = palette.accentDeep)
                Text(
                    "Claude, Gemini or any OpenAI-compatible endpoint. The key is encrypted with the Android Keystore and never leaves the device except to your provider.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accentDeep, contentColor = palette.onAccent),
        ) {
            Text("Open settings", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LensTheme.palette
    LensCard(modifier = modifier, background = palette.danger.copy(alpha = 0.06f), border = false) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WarningAmber, null, tint = palette.danger, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = palette.text, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onRetry, contentPadding = PaddingValues(horizontal = 4.dp)) {
            Icon(Icons.Rounded.Refresh, null, Modifier.size(15.dp), tint = palette.danger)
            Spacer(Modifier.width(6.dp))
            Text("Try again", style = MaterialTheme.typography.labelMedium, color = palette.danger)
        }
    }
}

@Composable
private fun StarterPrompts(dialect: Dialect, onPick: (String) -> Unit) {
    val palette = LensTheme.palette
    val prompts = remember(dialect) {
        when (dialect) {
            Dialect.EMIRATI, Dialect.EMIRATI_BEDOUIN -> listOf(
                "Where is the nearest metro station?",
                "Can we split the bill, please?",
                "GG, let's queue again",
            )
            Dialect.KUWAITI -> listOf(
                "Send me the location when you arrive",
                "Is this diwaniya open tonight?",
                "How much is the tea?",
            )
            Dialect.NAJDI, Dialect.HEJAZI, Dialect.SHARQIYA, Dialect.JANUBI -> listOf(
                "I'll be there in ten minutes",
                "Do you deliver to Riyadh?",
                "Thanks, that was delicious",
            )
            Dialect.QATARI, Dialect.BAHRANI, Dialect.BAHRAINI -> listOf(
                "Park the car behind the majlis",
                "Are you coming to the wedding?",
                "This is too expensive",
            )
            Dialect.OMANI, Dialect.DHOFARI -> listOf(
                "How far is the fort?",
                "Is the souq open after sunset?",
                "I need a little help",
            )
            Dialect.MSA -> listOf("Please submit the form by Sunday", "The meeting starts at nine")
            Dialect.ENGLISH -> listOf("Thanks for the invite, I'll be there", "Could you repeat that slowly?")
        }
    }
    if (prompts.isEmpty()) return
    Column {
        SectionLabel("Try one")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            prompts.forEach { prompt ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .pressable { onPick(prompt) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.GTranslate, null, tint = palette.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.text,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun GlossaryTeaser(dialect: Dialect) {
    val palette = LensTheme.palette
    val samples = remember(dialect) {
        com.khaleejilens.data.glossary.Glossary.forText(
            when (dialect) {
                Dialect.KUWAITI -> "شلون وايد شنو"
                Dialect.NAJDI, Dialect.HEJAZI -> "وش الحين مرّة"
                Dialect.OMANI, Dialect.DHOFARI -> "شو تو وايد"
                else -> "شو وايد كيف"
            },
            dialect.id,
            4,
        )
    }
    if (samples.isEmpty()) return
    LensCard(background = palette.surfaceAlt, border = false) {
        Text(
            "From the lens glossary",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textMuted,
        )
        Spacer(Modifier.height(8.dp))
        samples.forEach { hit ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    hit.arabic,
                    style = arabicStyle(size = 18),
                    color = palette.text,
                )
                Spacer(Modifier.width(10.dp))
                Text(hit.arabizi, style = MaterialTheme.typography.labelSmall, color = palette.accent)
                Spacer(Modifier.weight(1f))
                Text(
                    hit.english,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}
