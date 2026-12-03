package com.khaleejilens.ui.wordbook

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khaleejilens.data.db.WordEntry
import com.khaleejilens.ui.components.LensCard
import com.khaleejilens.ui.components.ReadableWidth
import com.khaleejilens.ui.components.SectionLabel
import com.khaleejilens.ui.components.StatTile
import com.khaleejilens.ui.components.pressable
import com.khaleejilens.ui.theme.LensTheme
import com.khaleejilens.ui.theme.arabicStyle
import com.khaleejilens.util.Speech

@Composable
fun WordbookScreen(
    viewModel: WordbookViewModel,
    modifier: Modifier = Modifier,
) {
    val words by viewModel.words.collectAsStateWithLifecycle()
    val due by viewModel.dueCount.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val palette = LensTheme.palette
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<WordEntry?>(null) }

    val filtered = remember(words, ui.filter) {
        if (ui.filter.isBlank()) words
        else words.filter {
            it.arabic.contains(ui.filter, true) ||
                it.english.contains(ui.filter, true) ||
                it.arabizi.contains(ui.filter, true)
        }
    }

    if (ui.session.active) {
        ReviewPane(
            session = ui.session,
            onReveal = viewModel::reveal,
            onGrade = viewModel::grade,
            onClose = viewModel::endReview,
            onSpeak = { Speech.speak(context, it) },
            modifier = modifier,
        )
        return
    }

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
                Text("Wordbook", style = MaterialTheme.typography.displayMedium, color = palette.text)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Words you saved from translations, queued for spaced review.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("saved words", words.size.toString(), Modifier.weight(1f), accent = true)
                    StatTile("due today", due.toString(), Modifier.weight(1f))
                }
                Spacer(Modifier.height(16.dp))
                if (words.isNotEmpty()) {
                    Button(
                        onClick = { viewModel.startReview(onlyDue = due > 0) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                    ) {
                        Icon(Icons.Rounded.Style, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (due > 0) "Review $due due cards" else "Review ${words.size} cards",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = ui.filter,
                    onValueChange = viewModel::setFilter,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search Arabic, arabizi or English", style = MaterialTheme.typography.bodyMedium) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = palette.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border,
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface,
                    ),
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyWordbook(
                    hasWords = words.isNotEmpty(),
                    onStart = { viewModel.startReview(onlyDue = false) },
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        } else {
            item {
                SectionLabel("Saved words", Modifier.padding(horizontal = 20.dp))
            }
            items(filtered, key = { it.id }) { entry ->
                WordRow(
                    entry = entry,
                    dueLabel = viewModel.daysUntil(entry),
                    dialectLabel = viewModel.dialectOf(entry).let { "${it.flag} ${it.labelEn}" },
                    onSpeak = { Speech.speak(context, entry.arabic) },
                    onDelete = { pendingDelete = entry },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
        }
    }

    pendingDelete?.let { entry ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Remove this word?") },
            text = { Text("${entry.arabic} — ${entry.english}") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(entry)
                    pendingDelete = null
                }) { Text("Remove", color = palette.danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Keep") }
            },
            containerColor = palette.surface,
        )
    }
}

@Composable
private fun WordRow(
    entry: WordEntry,
    dueLabel: String,
    dialectLabel: String,
    onSpeak: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LensTheme.palette
    LensCard(modifier = modifier, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        entry.arabic,
                        style = arabicStyle(size = 22, weight = FontWeight.SemiBold),
                        color = palette.text,
                    )
                    if (entry.arabizi.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(entry.arabizi, style = MaterialTheme.typography.labelMedium, color = palette.accent)
                    }
                }
                Text(
                    entry.english,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    maxLines = 2,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(dialectLabel, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    Text(" · ", style = MaterialTheme.typography.labelSmall, color = palette.border)
                    Text(
                        dueLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.dueAt <= System.currentTimeMillis()) palette.accent else palette.textMuted,
                    )
                    if (entry.lapses > 0) {
                        Text(
                            " · ${entry.lapses} slip${if (entry.lapses > 1) "s" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.warning,
                        )
                    }
                }
            }
            IconButton(onClick = onSpeak) {
                Icon(Icons.Rounded.VolumeUp, "Speak", tint = palette.textMuted, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, "Delete", tint = palette.border, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun EmptyWordbook(hasWords: Boolean, onStart: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LensTheme.palette
    LensCard(modifier = modifier, background = palette.surfaceAlt, border = false) {
        Text(
            if (hasWords) "Nothing matches that search" else "Your wordbook is empty",
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (hasWords) {
                "Try the Arabic spelling, the arabizi form, or the English meaning."
            } else {
                "Translate something, then tap any word in the breakdown under the result to keep it. Saved words come back here for spaced review."
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
        )
        if (!hasWords) {
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onStart, contentPadding = PaddingValues(4.dp)) {
                Text("Start a review anyway", color = palette.accent)
            }
        }
    }
}

@Composable
private fun ReviewPane(
    session: ReviewSession,
    onReveal: () -> Unit,
    onGrade: (Boolean) -> Unit,
    onClose: () -> Unit,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LensTheme.palette
    val current = session.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
            .padding(horizontal = 20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 10.dp),
        ) {
            Text("Review", style = MaterialTheme.typography.titleLarge, color = palette.text, modifier = Modifier.weight(1f))
            Text(
                if (session.queue.isEmpty()) "0 of 0" else "${(session.index + 1).coerceAtMost(session.queue.size)} of ${session.queue.size}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted,
            )
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, "Close review", tint = palette.textMuted)
            }
        }
        LinearProgressIndicator(
            progress = { session.progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = palette.accent,
            trackColor = palette.surfaceHigh,
        )

        if (session.finished || current == null) {
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(palette.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, null, tint = palette.accentDeep, modifier = Modifier.size(34.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text("Session done", style = MaterialTheme.typography.headlineMedium, color = palette.text)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${session.remembered} recalled · ${session.missed} to revisit",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onClose,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                ) { Text("Back to wordbook", style = MaterialTheme.typography.labelLarge) }
            }
            Spacer(Modifier.weight(1f))
            return@Column
        }

        Spacer(Modifier.height(18.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(24.dp))
                .pressable { if (!session.revealed) onReveal() }
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = session.revealed,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "card",
            ) { revealed ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    if (!revealed) {
                        Text(
                            "What does this mean in ${com.khaleejilens.domain.model.Dialect.fromId(current.dialectId).labelEn}?",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            current.english.ifBlank { "…" },
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.text,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(28.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.accentSoft)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Tap to reveal", style = MaterialTheme.typography.labelMedium, color = palette.accentDeep)
                        }
                    } else {
                        Text(
                            current.arabic,
                            style = arabicStyle(size = 34, weight = FontWeight.SemiBold),
                            color = palette.text,
                            textAlign = TextAlign.Center,
                        )
                        if (current.arabizi.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                current.arabizi,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.accent,
                            )
                        }
                        if (current.note.isNotBlank()) {
                            Spacer(Modifier.height(16.dp))
                            Text(
                                current.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                                textAlign = TextAlign.Center,
                                fontStyle = FontStyle.Italic,
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        TextButton(onClick = { onSpeak(current.arabic) }) {
                            Icon(Icons.Rounded.VolumeUp, null, Modifier.size(16.dp), tint = palette.accent)
                            Spacer(Modifier.width(6.dp))
                            Text("Hear it", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        if (session.revealed) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onGrade(false) },
                    modifier = Modifier.weight(1f).heightIn(min = 54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.surfaceAlt,
                        contentColor = palette.text,
                    ),
                ) { Text("Again · 10 min", style = MaterialTheme.typography.labelLarge) }
                Button(
                    onClick = { onGrade(true) },
                    modifier = Modifier.weight(1f).heightIn(min = 54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) { Text("Got it", style = MaterialTheme.typography.labelLarge) }
            }
        } else {
            Button(
                onClick = onReveal,
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentDeep, contentColor = Color.White),
            ) { Text("Reveal the dialect", style = MaterialTheme.typography.labelLarge) }
        }
        Spacer(Modifier.height(24.dp))
    }
}
