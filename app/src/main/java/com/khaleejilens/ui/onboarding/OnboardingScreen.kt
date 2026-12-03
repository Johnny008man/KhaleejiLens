package com.khaleejilens.ui.onboarding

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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khaleejilens.data.provider.ProviderKind
import com.khaleejilens.overlay.ScreenFrames
import com.khaleejilens.ui.components.Chip
import com.khaleejilens.ui.components.pressable
import com.khaleejilens.ui.settings.SettingsViewModel
import com.khaleejilens.ui.theme.LensTheme
import com.khaleejilens.ui.theme.arabicStyle
import com.khaleejilens.util.Permissions

@Composable
fun OnboardingScreen(
    viewModel: SettingsViewModel,
    onRequestCapture: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val settings = ui.settings
    val palette = LensTheme.palette
    val context = LocalContext.current
    val captureRunning by ScreenFrames.running.collectAsStateWithLifecycle()
    var overlayGranted by remember { mutableStateOf(Permissions.canDrawOverlays(context)) }
    var accessibilityGranted by remember { mutableStateOf(Permissions.accessibilityEnabled(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayGranted = Permissions.canDrawOverlays(context)
                accessibilityGranted = Permissions.accessibilityEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(palette.accentDeep, palette.accent, palette.background),
                        endY = 620f,
                    ),
                )
                .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
                .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            Text(
                "ع",
                style = arabicStyle(size = 190, weight = FontWeight.Bold),
                color = Color.White.copy(alpha = 0.10f),
                modifier = Modifier.align(Alignment.CenterEnd).offset(x = 34.dp, y = (-8).dp),
            )
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color.White.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("ع", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(9.dp))
                    Text(
                        "KHALEEJILENS",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        letterSpacing = 2.sp,
                    )
                }
                Spacer(Modifier.height(26.dp))
                Text(
                    "The Gulf,\nword by word.",
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Fourteen living dialects, from Najdi to Dhofari. Every answer comes with the word breakdown, the grammar and the false friends — so you can say it like a local, not like a textbook.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.86f),
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("14 dialects", "BYOK", "on-device OCR").forEach {
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }
            }
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(4.dp))
            StepCard(
                index = 1,
                title = "Add your model key",
                body = "KhaleejiLens has no server of its own. Pick a provider and paste its key; it is encrypted with the Android Keystore and sent only to that provider.",
                completed = settings.hasKey,
            ) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProviderKind.entries.forEach { kind ->
                        Chip(
                            label = kind.label.substringBefore(" ("),
                            selected = settings.provider == kind,
                            onClick = { viewModel.selectProvider(kind) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = ui.keyDraft,
                    onValueChange = viewModel::onKeyDraft,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(settings.provider.keyHint, style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    shape = RoundedCornerShape(14.dp),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border,
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface,
                    ),
                )
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = viewModel::saveKey,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                    ) { Text("Save key", style = MaterialTheme.typography.labelLarge) }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = viewModel::testConnection) {
                        Text("Test", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                    }
                }
                ui.keyStatus?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = palette.success)
                }
            }

            Spacer(Modifier.height(12.dp))
            StepCard(
                index = 2,
                title = "Let the lens float",
                body = "Display-over-apps lets the bubble and translation cards sit on top of any app you are using.",
                completed = overlayGranted,
            ) {
                PermissionButton(
                    icon = Icons.Rounded.Layers,
                    label = if (overlayGranted) "Overlay permission granted" else "Grant display over other apps",
                    granted = overlayGranted,
                    onClick = { context.startActivity(Permissions.overlayIntent(context)) },
                )
            }

            Spacer(Modifier.height(12.dp))
            StepCard(
                index = 3,
                title = "Screen and camera reading",
                body = "Screen translation needs the one-time Android capture prompt. Everything is read on this device and frames are thrown away after translation.",
                completed = captureRunning,
                optional = true,
            ) {
                PermissionButton(
                    icon = Icons.Rounded.ScreenShare,
                    label = if (captureRunning) "Screen capture active" else "Grant screen capture",
                    granted = captureRunning,
                    onClick = onRequestCapture,
                )
                Spacer(Modifier.height(8.dp))
                PermissionButton(
                    icon = Icons.Rounded.Accessibility,
                    label = if (accessibilityGranted) "Magic Dot service enabled" else "Enable Magic Dot (optional)",
                    granted = accessibilityGranted,
                    onClick = { Permissions.openAccessibilitySettings(context) },
                )
            }

            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onDone,
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentDeep, contentColor = Color.White),
            ) {
                Text("Start translating", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.ArrowForward, null, Modifier.size(17.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (settings.hasKey) {
                    "You can change provider, model and dialect defaults any time in Settings."
                } else {
                    "No key yet? You can still explore the app; translations unlock once you add one."
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
            )
            Spacer(Modifier.height(26.dp))
        }
    }
}

@Composable
private fun StepCard(
    index: Int,
    title: String,
    body: String,
    completed: Boolean,
    optional: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LensTheme.palette
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.surface)
            .border(1.dp, if (completed) palette.accent.copy(alpha = 0.45f) else palette.border, RoundedCornerShape(20.dp))
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (completed) palette.accent else palette.surfaceAlt),
                contentAlignment = Alignment.Center,
            ) {
                if (completed) {
                    Icon(Icons.Rounded.Check, null, tint = palette.onAccent, modifier = Modifier.size(15.dp))
                } else {
                    Text("$index", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
            )
            if (optional) {
                Spacer(Modifier.width(8.dp))
                Text("optional", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun PermissionButton(
    icon: ImageVector,
    label: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    val palette = LensTheme.palette
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (granted) palette.accentSoft else palette.surfaceAlt)
            .pressable(enabled = !granted, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (granted) palette.accentDeep else palette.textMuted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (granted) palette.accentDeep else palette.text,
            modifier = Modifier.weight(1f),
        )
        if (granted) {
            Icon(Icons.Rounded.Check, null, tint = palette.accentDeep, modifier = Modifier.size(16.dp))
        } else {
            Icon(Icons.Rounded.ArrowForward, null, tint = palette.textMuted, modifier = Modifier.size(15.dp))
        }
    }
}
