package com.khaleejilens.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.ui.theme.LensTheme

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    val palette = LensTheme.palette
    Row(
        modifier = modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text.uppercase(),
            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
            color = palette.textMuted,
            letterSpacing = 1.1.sp,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
fun LensCard(
    modifier: Modifier = Modifier,
    background: Color = LensTheme.palette.surface,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    border: Boolean = true,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val palette = LensTheme.palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 2.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = palette.text.copy(alpha = 0.06f),
                spotColor = palette.text.copy(alpha = 0.08f),
            )
            .clip(RoundedCornerShape(18.dp))
            .background(background)
            .then(if (border) Modifier.border(1.dp, palette.border, RoundedCornerShape(18.dp)) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun DialectPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: String? = null,
) {
    val palette = LensTheme.palette
    val bg = if (selected) palette.accent else palette.surfaceAlt
    val fg = if (selected) palette.onAccent else palette.text
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .then(if (selected) Modifier else Modifier.border(1.dp, palette.border, RoundedCornerShape(14.dp)))
            .pressable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        leading?.let { Text(it, fontSize = 15.sp) }
        Text(
            text = label,
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun Chip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LensTheme.palette
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(if (selected) palette.accentSoft else Color.Transparent)
            .then(
                if (selected) Modifier.border(1.dp, palette.accent.copy(alpha = 0.5f), CircleShape)
                else Modifier.border(1.dp, palette.border, CircleShape),
            )
            .pressable { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
            color = if (selected) palette.accentDeep else palette.textMuted,
            maxLines = 1,
        )
    }
}

@Composable
fun DialectSelector(
    selected: Dialect,
    onSelected: (Dialect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LensTheme.palette
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surfaceAlt)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .pressable { expanded = true }
                .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(selected.flag, fontSize = 16.sp)
            Column {
                Text(
                    selected.labelEn,
                    style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                    color = palette.text,
                )
                Text(
                    selected.region.labelEn,
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                )
            }
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Change dialect", tint = palette.textMuted)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(palette.surface),
        ) {
            Dialect.byRegion().forEach { (region, dialects) ->
                Text(
                    region.labelEn.uppercase(),
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 4.dp),
                )
                dialects.forEach { dialect ->
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(dialect.flag, fontSize = 15.sp)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    dialect.labelEn,
                                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                                    color = if (dialect == selected) palette.accent else palette.text,
                                    fontWeight = if (dialect == selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        },
                        onClick = {
                            onSelected(dialect)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    val palette = LensTheme.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (accent) palette.accentSoft else palette.surfaceAlt)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            value,
            style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
            color = if (accent) palette.accentDeep else palette.text,
        )
        Text(
            label,
            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
            color = palette.textMuted,
        )
    }
}

@Composable
fun IconBadge(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = LensTheme.palette.accent) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(LensTheme.palette.border),
    )
}

@Composable
fun AccentWash(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val palette = LensTheme.palette
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                listOf(palette.accent.copy(alpha = 0.10f), Color.Transparent),
            ),
        ),
    ) { content() }
}

/** Phone-first layout width: full width on a phone, centred and capped on a tablet. */
val ReadableWidth = 680.dp
