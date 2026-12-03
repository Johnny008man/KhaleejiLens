package com.khaleejilens.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khaleejilens.data.settings.ScreenScope
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.overlay.OverlayCommands
import com.khaleejilens.overlay.OverlayCommand
import com.khaleejilens.overlay.OverlayService
import com.khaleejilens.overlay.ScreenCaptureController
import com.khaleejilens.overlay.ScreenFrames
import com.khaleejilens.ui.components.Chip
import com.khaleejilens.ui.components.pressable
import com.khaleejilens.ui.theme.LensTheme
import com.khaleejilens.ui.theme.arabicStyle
import com.khaleejilens.util.Permissions

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = LensTheme.palette
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboard = LocalClipboardManager.current
    var mode by remember { mutableStateOf(0) }
    val captureRunning by ScreenFrames.running.collectAsStateWithLifecycle()
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPermission = granted
    }
    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(LifecycleCameraController.IMAGE_CAPTURE)
        }
    }
    DisposableEffect(lifecycleOwner) {
        controller.bindToLifecycle(lifecycleOwner)
        onDispose { controller.unbind() }
    }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        if (mode == 0 && hasCameraPermission) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        this.controller = controller
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize().background(palette.background))
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModeToggle(mode = mode, onMode = { mode = it })
                Spacer(Modifier.weight(1f))
                if (mode == 0) {
                    IconButton(onClick = { viewModel.swapLanguage() }) {
                        Icon(Icons.Rounded.Cameraswitch, "Swap language direction", tint = Color.White)
                    }
                }
            }
            Spacer(Modifier.weight(1f))

            if (state.error != null && mode == 0) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = Color(0xFFFFB74D), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(state.error.orEmpty(), color = Color.White, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(10.dp))
            }

            if (mode == 0) {
                CameraControls(
                    hasPermission = hasCameraPermission,
                    loading = state.loading,
                    target = state.settings.targetDialect,
                    onPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onCapture = {
                        controller.takePicture(
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    val bitmap = image.toBitmap()
                                    image.close()
                                    viewModel.analyze(bitmap, forceArabic = state.settings.targetDialect == Dialect.ENGLISH)
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    viewModel.reportCameraError(exception.message)
                                }
                            },
                        )
                    },
                )
            } else {
                ScreenModePanel(
                    scope = state.settings.screenScope,
                    running = captureRunning,
                    onScope = viewModel::setScreenScope,
                    onWhole = {
                        ScreenCaptureController.pending = OverlayCommand.FullScreen
                        if (Permissions.canDrawOverlays(context)) {
                            OverlayService.start(context)
                            ScreenCaptureController.request()
                        } else {
                            context.startActivity(Permissions.overlayIntent(context))
                        }
                    },
                    onRegion = {
                        ScreenCaptureController.pending = OverlayCommand.SelectRegion
                        if (Permissions.canDrawOverlays(context)) {
                            OverlayService.start(context)
                            ScreenCaptureController.request()
                        } else {
                            context.startActivity(Permissions.overlayIntent(context))
                        }
                    },
                    onAuto = {
                        ScreenCaptureController.pending = OverlayCommand.ToggleAuto
                        if (Permissions.canDrawOverlays(context)) {
                            OverlayService.start(context)
                            ScreenCaptureController.request()
                        } else {
                            context.startActivity(Permissions.overlayIntent(context))
                        }
                    },
                )
            }
        }

        if (state.pairs.isNotEmpty()) {
            ResultSheet(
                pairs = state.pairs,
                target = state.settings.targetDialect,
                onClose = viewModel::clear,
                onCopy = {
                    clipboard.setText(AnnotatedString(state.pairs.joinToString("\n") { it.second }))
                },
            )
        }
    }
}

@Composable
private fun ModeToggle(mode: Int, onMode: (Int) -> Unit) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(3.dp),
    ) {
        listOf("Camera", "Screen").forEachIndexed { index, label ->
            val selected = mode == index
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(if (selected) Color.White else Color.Transparent)
                    .pressable { onMode(index) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) Color(0xFF101917) else Color.White,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun CameraControls(
    hasPermission: Boolean,
    loading: Boolean,
    target: Dialect,
    onPermission: () -> Unit,
    onCapture: () -> Unit,
) {
    val palette = LensTheme.palette
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Translate, null, tint = Color.White, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                if (target == Dialect.ENGLISH) "Arabic → English" else "Text → ${target.labelEn} ${target.flag}",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Spacer(Modifier.height(18.dp))
        if (!hasPermission) {
            Button(
                onClick = onPermission,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
            ) { Text("Allow camera", style = MaterialTheme.typography.labelLarge) }
        } else {
            Box(
                Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f))
                    .pressable(enabled = !loading) { onCapture() },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = palette.accentDeep)
                    } else {
                        Icon(Icons.Rounded.PhotoCamera, "Capture", tint = Color(0xFF101917), modifier = Modifier.size(26.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (loading) "Reading the frame…" else "Frame the text, then tap",
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScreenModePanel(
    scope: ScreenScope,
    running: Boolean,
    onScope: (ScreenScope) -> Unit,
    onWhole: () -> Unit,
    onRegion: () -> Unit,
    onAuto: () -> Unit,
) {
    val palette = LensTheme.palette
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(24.dp))
            .padding(20.dp),
    ) {
        Text("Translate what's on screen", style = MaterialTheme.typography.headlineSmall, color = palette.text)
        Spacer(Modifier.height(6.dp))
        Text(
            "Android shows one consent prompt, then KhaleejiLens reads the pixels it needs, translates them and puts the result on top of the app you are using. Frames stay on this device.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
        )
        Spacer(Modifier.height(14.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ScreenScope.entries.forEach {
                Chip(it.label, scope == it, { onScope(it) })
            }
        }
        Spacer(Modifier.height(14.dp))
        ScreenAction(
            icon = Icons.Rounded.Layers,
            title = "Whole screen",
            subtitle = "Read every line, overlay the translation on top",
            onClick = onWhole,
        )
        Spacer(Modifier.height(8.dp))
        ScreenAction(
            icon = Icons.Rounded.CenterFocusStrong,
            title = "Choose an area",
            subtitle = "Drag a box over the subtitles or chat",
            onClick = onRegion,
        )
        Spacer(Modifier.height(8.dp))
        ScreenAction(
            icon = Icons.Rounded.ScreenShare,
            title = "Auto translate",
            subtitle = if (running) "Capture is active · re-reads when text changes" else "Starts capture, then watches for new text",
            onClick = onAuto,
        )
        Spacer(Modifier.height(12.dp))
        if (!running) {
            Text(
                "The bubble must stay on screen during capture. Grant display-over-apps if you have not yet.",
                style = MaterialTheme.typography.labelSmall,
                color = palette.warning,
            )
        }
    }
}

@Composable
private fun ScreenAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val palette = LensTheme.palette
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceAlt)
            .pressable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = palette.accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.text)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
        }
    }
}

@Composable
private fun ResultSheet(
    pairs: List<Pair<String, String>>,
    target: Dialect,
    onClose: () -> Unit,
    onCopy: () -> Unit,
) {
    val palette = LensTheme.palette
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .padding(12.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(22.dp)),
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 6.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${target.flag} ${target.labelEn} · ${pairs.size} lines",
                style = MaterialTheme.typography.labelMedium,
                color = palette.accentDeep,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onCopy) {
                Icon(Icons.Rounded.ContentCopy, "Copy all", tint = palette.textMuted, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, "Close", tint = palette.textMuted, modifier = Modifier.size(18.dp))
            }
        }
        androidx.compose.foundation.lazy.LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        ) {
            items(pairs.size) { index ->
                val (source, translated) = pairs[index]
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(
                        source,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 2,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        translated,
                        style = if (target.isArabic) arabicStyle(size = 20) else MaterialTheme.typography.bodyLarge,
                        color = palette.text,
                    )
                }
                if (index != pairs.lastIndex) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(palette.border))
                }
            }
        }
    }
}
