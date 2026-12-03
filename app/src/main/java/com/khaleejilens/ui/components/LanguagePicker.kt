package com.khaleejilens.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaleejilens.data.settings.AppSettings
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.Languages
import com.khaleejilens.ui.theme.LensTheme

/** The "translate into" chip. Opens [TargetPickerSheet]. */
@Composable
fun TargetSelector(
    settings: AppSettings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LensTheme.palette
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceAlt)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .pressable { onClick() }
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(settings.targetFlag, fontSize = 18.sp)
        Column(Modifier.weight(1f)) {
            Text(
                settings.targetLabel,
                style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (settings.targetLanguage != null) "World language" else settings.targetDialect.region.labelEn,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            "Change",
            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
            color = palette.accent,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** The "translate from" label and chip, laid out the same way as [TargetSelector]. */
@Composable
fun SourceSelector(
    settings: AppSettings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LensTheme.palette
    Column(modifier) {
        Text(
            "Translate from",
            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
            color = palette.textMuted,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Chip(
            label = "${settings.sourceLanguage.flag}  ${settings.sourceLanguage.label}",
            selected = false,
            onClick = onClick,
        )
    }
}

private enum class PickerTab(val label: String) { LANGUAGES("Languages"), DIALECTS("Dialects") }

/**
 * Bottom sheet with two tabs, laid out like the reference: flag, English name, native name,
 * and a check on the current target. Languages covers the world; Dialects is Gulf-only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TargetPickerSheet(
    settings: AppSettings,
    onLanguage: (com.khaleejilens.domain.model.Language) -> Unit,
    onDialect: (Dialect) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LensTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by rememberSaveable { mutableStateOf(if (settings.targetLanguage != null) PickerTab.LANGUAGES else PickerTab.DIALECTS) }
    var query by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        scrimColor = palette.scrim,
        dragHandle = null,
    ) {
        Column(Modifier.padding(bottom = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 12.dp, top = 20.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Translate into",
                    style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
                    color = palette.text,
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .pressable { onDismiss() }
                        .padding(8.dp),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textMuted)
                }
            }

            Row(Modifier.fillMaxWidth()) {
                PickerTab.entries.forEach { entry ->
                    val active = entry == tab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .pressable { tab = entry }
                            .padding(top = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            entry.label,
                            style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                            color = if (active) palette.accent else palette.textMuted,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(if (active) palette.accent else androidx.compose.ui.graphics.Color.Transparent),
                        )
                    }
                }
            }
            HairlineDivider()

            if (tab == PickerTab.LANGUAGES) {
                SearchField(query, onChange = { query = it })
                val matches = Languages.all.filter {
                    query.isBlank() ||
                        it.labelEn.contains(query, true) ||
                        it.native.contains(query, true) ||
                        it.id.contains(query, true)
                }
                LazyColumn(Modifier.heightIn(max = 520.dp)) {
                    items(matches, key = { it.id }) { language ->
                        PickerRow(
                            flag = language.flag,
                            title = language.labelEn,
                            subtitle = language.native,
                            selected = settings.targetLanguage?.id == language.id,
                        ) { onLanguage(language) }
                    }
                }
            } else {
                LazyColumn(Modifier.heightIn(max = 560.dp)) {
                    Dialect.byRegion().forEach { (region, dialects) ->
                        if (dialects.isNotEmpty()) {
                            item(key = "h:${region.name}") {
                                Text(
                                    region.labelEn.uppercase(),
                                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 6.dp),
                                )
                            }
                            items(dialects, key = { it.id }) { dialect ->
                                PickerRow(
                                    flag = dialect.flag,
                                    title = dialect.labelEn,
                                    subtitle = dialect.labelAr,
                                    selected = settings.targetLanguage == null && settings.targetDialect == dialect,
                                ) { onDialect(dialect) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourcePickerSheet(
    settings: AppSettings,
    onSource: (com.khaleejilens.domain.model.SourceLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LensTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by rememberSaveable { mutableStateOf(PickerTab.LANGUAGES) }
    var query by rememberSaveable { mutableStateOf("") }
    val current = settings.sourceLanguage

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        scrimColor = palette.scrim,
        dragHandle = null,
    ) {
        Column(Modifier.padding(bottom = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 12.dp, top = 20.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Translate from",
                    style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
                    color = palette.text,
                )
                Spacer(Modifier.weight(1f))
                Box(Modifier.clip(RoundedCornerShape(10.dp)).pressable { onDismiss() }.padding(8.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textMuted)
                }
            }
            Row(Modifier.fillMaxWidth()) {
                PickerTab.entries.forEach { entry ->
                    val active = entry == tab
                    Column(
                        modifier = Modifier.weight(1f).pressable { tab = entry }.padding(top = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            entry.label,
                            style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                            color = if (active) palette.accent else palette.textMuted,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier.fillMaxWidth().height(2.dp)
                                .background(if (active) palette.accent else androidx.compose.ui.graphics.Color.Transparent),
                        )
                    }
                }
            }
            HairlineDivider()
            SearchField(query, onChange = { query = it })
            LazyColumn(Modifier.heightIn(max = 540.dp)) {
                item(key = "auto") {
                    PickerRow(
                        flag = "🌐",
                        title = "Auto-detect",
                        subtitle = "Let the model work out the language",
                        selected = current.isAuto,
                    ) { onSource(com.khaleejilens.domain.model.SourceLanguage.AUTO) }
                }
                item(key = "arabizi") {
                    PickerRow(
                        flag = "🔤",
                        title = "Arabizi",
                        subtitle = "Arabic written in Latin letters and numbers",
                        selected = current.kind == com.khaleejilens.domain.model.SourceLanguage.Kind.ARABIZI,
                    ) { onSource(com.khaleejilens.domain.model.SourceLanguage.ARABIZI) }
                }
                if (tab == PickerTab.LANGUAGES) {
                    val matches = Languages.all.filter {
                        query.isBlank() || it.labelEn.contains(query, true) ||
                            it.native.contains(query, true) || it.id.contains(query, true)
                    }
                    items(matches, key = { it.id }) { language ->
                        PickerRow(
                            flag = language.flag,
                            title = language.labelEn,
                            subtitle = language.native,
                            selected = current.id == language.id,
                        ) { onSource(com.khaleejilens.domain.model.SourceLanguage.of(language)) }
                    }
                } else {
                    Dialect.byRegion().forEach { (region, dialects) ->
                        item(key = "h:${region.name}") {
                            Text(
                                region.labelEn.uppercase(),
                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 6.dp),
                            )
                        }
                        items(dialects, key = { it.id }) { dialect ->
                            PickerRow(
                                flag = dialect.flag,
                                title = dialect.labelEn,
                                subtitle = dialect.labelAr,
                                selected = current.id == "d:${dialect.id}",
                            ) { onSource(com.khaleejilens.domain.model.SourceLanguage.of(dialect)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    val palette = LensTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceAlt)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textMuted, modifier = Modifier.width(18.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text("Search 129 languages", color = palette.textMuted, fontSize = 15.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = palette.text, fontSize = 15.sp),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Box(Modifier.clip(RoundedCornerShape(8.dp)).pressable { onChange("") }.padding(2.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = palette.textMuted, modifier = Modifier.width(16.dp))
            }
        }
    }
}

@Composable
private fun PickerRow(
    flag: String,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LensTheme.palette
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressable { onClick() }
                .padding(horizontal = 20.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(flag, fontSize = 26.sp)
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                    color = if (selected) palette.accent else palette.text,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = palette.accent)
            }
        }
        HairlineDivider(Modifier.padding(start = 60.dp))
    }
}
