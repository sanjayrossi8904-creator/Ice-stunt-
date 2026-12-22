package com.example.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PlayerSettings
import com.example.data.SensitivityPreset
import com.example.game.SkatingPhysicsEngine
import com.example.ui.theme.ArcticBorder
import com.example.ui.theme.ArcticDeep
import com.example.ui.theme.ArcticSurface
import com.example.ui.theme.ArcticVoid
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.NitroAmber
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Section 12 & 18: Advanced Sensitivity Settings + Live Preview Arena + 1-Tap AI Calibration.
 * Adjusting any slider manually automatically switches the preset to "Custom".
 */
@Composable
fun SensitivitySettingsScreen(
    settings: PlayerSettings,
    onUpdateSettings: (PlayerSettings) -> Unit,
    onOpenHudEditor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current.density

    // Live Preview interactive reticle state
    var previewX by remember { mutableFloatStateOf(0f) }
    var previewY by remember { mutableFloatStateOf(0f) }
    var lastThumbSpeedDp by remember { mutableFloatStateOf(0f) }

    // AI Auto-Sensitivity 5-second Calibration state
    var calibrating by remember { mutableStateOf(false) }
    var calRemainingSec by remember { mutableIntStateOf(5) }
    var calResultText by remember { mutableStateOf<String?>(null) }
    var previewWidthPx by remember { mutableFloatStateOf(1080f) }
    val calSamples = remember { mutableStateListOf<Pair<Float, Long>>() }

    LaunchedEffect(calibrating) {
        if (!calibrating) return@LaunchedEffect
        calSamples.clear()
        calRemainingSec = 5
        calResultText = null
        while (calRemainingSec > 0) {
            delay(1000L)
            calRemainingSec--
        }
        val (recCam, recJoy) = SkatingPhysicsEngine.computeOptimalSensitivity(
            samples = calSamples.toList(),
            screenWidthPx = previewWidthPx,
            density = density,
        )
        calibrating = false
        onUpdateSettings(
            settings.copy(
                sensitivityPreset = SensitivityPreset.CUSTOM,
                cameraSensitivity = recCam,
                joystickSensitivity = recJoy,
            )
        )
        calResultText = "Applied AI Calibration: Camera $recCam • Joystick $recJoy"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ArcticVoid),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Preset Selector Card
        item {
            SectionCard(title = "SENSITIVITY PRESET", accent = GlacierCyan) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SensitivityPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = settings.sensitivityPreset == preset,
                            onClick = { onUpdateSettings(settings.applyPreset(preset)) },
                            label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GlacierCyan,
                                selectedLabelColor = ArcticVoid,
                            ),
                            modifier = Modifier.weight(1f).testTag("preset_chip_${preset.name.lowercase()}"),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onUpdateSettings(PlayerSettings(displayName = settings.displayName, skaterColorHex = settings.skaterColorHex, graphicsPreset = settings.graphicsPreset, fpsCap = settings.fpsCap)) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("reset_defaults_sens_button"),
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("DEFAULTS", style = MaterialTheme.typography.labelSmall)
                    }
                    Button(
                        onClick = onOpenHudEditor,
                        colors = ButtonDefaults.buttonColors(containerColor = GlacierCyan, contentColor = ArcticVoid),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("launch_hud_editor_from_settings"),
                    ) {
                        Icon(Icons.Default.DashboardCustomize, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("HUD EDITOR", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Live Preview Mini Test Arena + AI 5-Second Auto-Sensitivity Calibrator
        item {
            SectionCard(title = "LIVE PREVIEW & AI CALIBRATOR", accent = NitroAmber) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (calibrating) "Swipe left & right fast! (${calRemainingSec}s)" else "Drag to feel live camera & joystick response",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (calibrating) NitroAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${lastThumbSpeedDp.roundToInt()} dp/s",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlacierCyan,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(136.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF0A1F33), Color(0xFF06111D)))
                        )
                        .border(
                            width = if (calibrating) 2.dp else 1.dp,
                            color = if (calibrating) NitroAmber else GlacierCyan.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                        )
                        .pointerInput(settings.cameraSensitivity, settings.horizontalSensitivity, settings.verticalSensitivity, calibrating) {
                            previewWidthPx = size.width.toFloat()
                            detectDragGestures(
                                onDragEnd = { previewX = 0f; previewY = 0f },
                                onDragCancel = { previewX = 0f; previewY = 0f },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val hScale = (settings.cameraSensitivity / 70f) * (settings.horizontalSensitivity / 70f)
                                    val vScale = (settings.cameraSensitivity / 70f) * (settings.verticalSensitivity / 60f)
                                    previewX = (previewX + dragAmount.x * 0.0045f * hScale).coerceIn(-1f, 1f)
                                    previewY = (previewY + dragAmount.y * 0.0045f * vScale).coerceIn(-1f, 1f)
                                    val dpMove = (abs(dragAmount.x) + abs(dragAmount.y)) / density
                                    lastThumbSpeedDp = (dpMove * 60f).coerceIn(0f, 1400f)
                                    if (calibrating) {
                                        calSamples.add(dragAmount.x to System.currentTimeMillis())
                                    }
                                },
                            )
                        }
                        .testTag("sensitivity_live_preview_pad"),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        drawLine(GlacierCyan.copy(alpha = 0.22f), Offset(0f, c.y), Offset(size.width, c.y), 1.5f)
                        drawLine(GlacierCyan.copy(alpha = 0.22f), Offset(c.x, 0f), Offset(c.x, size.height), 1.5f)
                        val r = size.minDimension * 0.32f
                        drawCircle(GlacierCyan.copy(alpha = 0.35f), r, c, style = Stroke(width = 2f))
                        val dot = Offset(c.x + previewX * size.width * 0.38f, c.y + previewY * size.height * 0.36f)
                        drawCircle(if (calibrating) NitroAmber else GlacierCyan, 16f, dot)
                        drawCircle(Color.White, 6f, dot)
                    }
                    if (!calibrating && previewX == 0f && previewY == 0f) {
                        Row(
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.TouchApp, contentDescription = null, tint = GlacierCyan.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("TOUCH & DRAG TEST AREA", style = MaterialTheme.typography.labelSmall, color = GlacierCyan.copy(alpha = 0.75f))
                        }
                    }
                }
                if (calibrating) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { ((5 - calRemainingSec) / 5f).coerceIn(0f, 1f) },
                        color = NitroAmber,
                        trackColor = ArcticDeep,
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { if (!calibrating) calibrating = true },
                        enabled = !calibrating,
                        colors = ButtonDefaults.buttonColors(containerColor = NitroAmber, contentColor = ArcticVoid),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_calibrate_button"),
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (calibrating) "CALIBRATING... ${calRemainingSec}S" else "AI CALIBRATE SENSITIVITY (5S)",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                if (calResultText != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AuroraEmerald, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(calResultText!!, style = MaterialTheme.typography.labelSmall, color = AuroraEmerald)
                    }
                }
            }
        }

        // All 7 Live Sensitivity Sliders (auto-switches preset to CUSTOM on manual edit)
        item {
            SectionCard(title = "PRECISION SLIDERS (1–100)", accent = GlacierCyan) {
                SensitivitySliderRow(
                    label = "Camera Sensitivity",
                    value = settings.cameraSensitivity,
                    range = 1..100,
                    suffix = "",
                    tag = "slider_camera_sens",
                    onChange = { onUpdateSettings(settings.copy(sensitivityPreset = SensitivityPreset.CUSTOM, cameraSensitivity = it)) },
                )
                SensitivitySliderRow(
                    label = "Joystick Sensitivity",
                    value = settings.joystickSensitivity,
                    range = 1..100,
                    suffix = "",
                    tag = "slider_joystick_sens",
                    onChange = { onUpdateSettings(settings.copy(sensitivityPreset = SensitivityPreset.CUSTOM, joystickSensitivity = it)) },
                )
                SensitivitySliderRow(
                    label = "Horizontal Sensitivity",
                    value = settings.horizontalSensitivity,
                    range = 1..100,
                    suffix = "",
                    tag = "slider_horiz_sens",
                    onChange = { onUpdateSettings(settings.copy(sensitivityPreset = SensitivityPreset.CUSTOM, horizontalSensitivity = it)) },
                )
                SensitivitySliderRow(
                    label = "Vertical Sensitivity",
                    value = settings.verticalSensitivity,
                    range = 1..100,
                    suffix = "",
                    tag = "slider_vert_sens",
                    onChange = { onUpdateSettings(settings.copy(sensitivityPreset = SensitivityPreset.CUSTOM, verticalSensitivity = it)) },
                )
                SensitivitySliderRow(
                    label = "Button Size",
                    value = settings.buttonSizePercent,
                    range = 30..150,
                    suffix = "%",
                    tag = "slider_button_size",
                    onChange = { onUpdateSettings(settings.copy(sensitivityPreset = SensitivityPreset.CUSTOM, buttonSizePercent = it)) },
                )
                SensitivitySliderRow(
                    label = "Camera Follow Sensitivity",
                    value = settings.cameraFollowSensitivity,
                    range = 1..100,
                    suffix = "",
                    tag = "slider_cam_follow",
                    onChange = { onUpdateSettings(settings.copy(sensitivityPreset = SensitivityPreset.CUSTOM, cameraFollowSensitivity = it)) },
                )
                SensitivitySliderRow(
                    label = "Skating Acceleration Sensitivity",
                    value = settings.skatingAccelSensitivity,
                    range = 1..100,
                    suffix = "",
                    tag = "slider_skate_accel",
                    onChange = { onUpdateSettings(settings.copy(sensitivityPreset = SensitivityPreset.CUSTOM, skatingAccelSensitivity = it)) },
                )
            }
        }

        // Camera Rig & Smart Ice Drift Assist
        item {
            SectionCard(title = "CAMERA RIG & SMART DRIFT ASSIST", accent = AuroraEmerald) {
                FloatSliderRow(
                    label = "Camera Follow Distance",
                    value = settings.cameraDistance,
                    range = 3.0f..12.0f,
                    unit = "m",
                    onChange = { onUpdateSettings(settings.copy(cameraDistance = it)) },
                )
                FloatSliderRow(
                    label = "Camera Height",
                    value = settings.cameraHeight,
                    range = 1.5f..7.0f,
                    unit = "m",
                    onChange = { onUpdateSettings(settings.copy(cameraHeight = it)) },
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = AuroraEmerald, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Smart Ice Drift Assist", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(
                                "Subtle AI corner recovery without taking manual control",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = settings.driftAssistEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(driftAssistEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = ArcticVoid, checkedTrackColor = AuroraEmerald),
                        modifier = Modifier.testTag("switch_drift_assist"),
                    )
                }
            }
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    accent: Color,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Surface(
        color = ArcticSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ArcticBorder.copy(alpha = 0.8f), RoundedCornerShape(14.dp)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 4.dp, height = 16.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accent)
                )
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.labelLarge, color = accent)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SensitivitySliderRow(
    label: String,
    value: Int,
    range: IntRange,
    suffix: String,
    tag: String,
    onChange: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Text(
                "$value$suffix",
                style = MaterialTheme.typography.labelMedium,
                color = GlacierCyan,
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(range.first, range.last)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = GlacierCyan,
                activeTrackColor = GlacierCyan,
                inactiveTrackColor = ArcticDeep,
            ),
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun FloatSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Text(String.format("%.1f %s", value, unit), style = MaterialTheme.typography.labelMedium, color = AuroraEmerald)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = AuroraEmerald, activeTrackColor = AuroraEmerald, inactiveTrackColor = ArcticDeep),
        )
    }
}
