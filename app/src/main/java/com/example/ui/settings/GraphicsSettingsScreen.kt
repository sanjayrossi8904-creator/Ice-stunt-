package com.example.ui.settings

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.GraphicsPreset
import com.example.data.PlayerSettings
import com.example.game.parseHexColor
import com.example.ui.theme.ArcticBorder
import com.example.ui.theme.ArcticDeep
import com.example.ui.theme.ArcticVoid
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.NitroAmber
import kotlin.math.roundToInt

/**
 * Section 16 & 17: Graphics, FPS Cap (auto-detecting display refresh rate),
 * and local Persistent Skater Customization (zero account needed).
 */
@Composable
fun GraphicsSettingsScreen(
    settings: PlayerSettings,
    measuredFps: Int,
    onUpdateSettings: (PlayerSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val maxDisplayHz = remember(context) { detectMaxRefreshRate(context) }
    val supports60Fps = maxDisplayHz >= 55
    var nameDraft by remember(settings.displayName) { mutableStateOf(settings.displayName) }

    val suitPalette = remember {
        listOf("#33E8FF", "#FF9F2E", "#2EE8A5", "#FF5468", "#A78BFA", "#FACC15", "#F8FAFC")
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ArcticVoid),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionCard(title = "LIVE PERFORMANCE TELEMETRY", accent = AuroraEmerald) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricBox(label = "MEASURED FPS", value = "$measuredFps", accent = if (measuredFps >= 45) AuroraEmerald else NitroAmber, modifier = Modifier.weight(1f))
                    MetricBox(label = "TARGET CAP", value = "${settings.fpsCap}", accent = GlacierCyan, modifier = Modifier.weight(1f))
                    MetricBox(label = "DISPLAY MAX", value = "${maxDisplayHz}Hz", accent = Color.White, modifier = Modifier.weight(1f))
                }
            }
        }

        item {
            SectionCard(title = "GRAPHICS PRESET", accent = GlacierCyan) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GraphicsPreset.entries.forEach { preset ->
                        val selected = settings.graphicsPreset == preset
                        val accent = when (preset) {
                            GraphicsPreset.LOW -> AuroraEmerald
                            GraphicsPreset.MEDIUM -> GlacierCyan
                            GraphicsPreset.HIGH -> NitroAmber
                        }
                        Surface(
                            onClick = { onUpdateSettings(settings.copy(graphicsPreset = preset)) },
                            color = if (selected) accent.copy(alpha = 0.16f) else ArcticDeep,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(if (selected) 2.dp else 1.dp, if (selected) accent else ArcticBorder, RoundedCornerShape(12.dp))
                                .testTag("graphics_preset_${preset.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        preset.label.uppercase(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (selected) accent else Color.White,
                                    )
                                    Text(
                                        preset.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (selected) {
                                    Box(
                                        modifier = Modifier.size(28.dp).clip(CircleShape).background(accent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = "Selected", tint = ArcticVoid, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionCard(title = "FRAME RATE LOCK", accent = NitroAmber) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onUpdateSettings(settings.copy(fpsCap = 30)) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (settings.fpsCap == 30) GlacierCyan else ArcticDeep,
                            contentColor = if (settings.fpsCap == 30) ArcticVoid else Color.White,
                        ),
                        modifier = Modifier.weight(1f).height(52.dp).testTag("fps_cap_30_button"),
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("30 FPS", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = { onUpdateSettings(settings.copy(fpsCap = 60)) },
                        enabled = supports60Fps,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (settings.fpsCap == 60) NitroAmber else ArcticDeep,
                            contentColor = if (settings.fpsCap == 60) ArcticVoid else Color.White,
                        ),
                        modifier = Modifier.weight(1f).height(52.dp).testTag("fps_cap_60_button"),
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("60 FPS", style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (!supports60Fps) {
                    Spacer(Modifier.height(6.dp))
                    Text("60 FPS disabled automatically for this ${maxDisplayHz}Hz display.", style = MaterialTheme.typography.bodySmall, color = NitroAmber)
                } else {
                    Spacer(Modifier.height(6.dp))
                    Text("Changes apply immediately to the live 3D rink without restarting.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            SectionCard(title = "SKATER PROFILE (SAVED ON DEVICE)", accent = GlacierCyan) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { if (it.length <= 24) nameDraft = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_display_name_input"),
                )
                Spacer(Modifier.height(8.dp))
                Text("SKATER SUIT COLOR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    suitPalette.forEach { hex ->
                        val c = parseHexColor(hex, GlacierCyan)
                        val selected = settings.skaterColorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else ArcticBorder, CircleShape)
                                .clickable { onUpdateSettings(settings.copy(skaterColorHex = hex)) }
                                .testTag("suit_color_${hex.removePrefix("#")}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = ArcticVoid, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onUpdateSettings(settings.copy(displayName = nameDraft.trim().ifBlank { "sanjay v" })) },
                    colors = ButtonDefaults.buttonColors(containerColor = GlacierCyan, contentColor = ArcticVoid),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_profile_name_button"),
                ) {
                    Text("SAVE & APPLY PROFILE", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Free play mode • No account or login needed. All settings save automatically on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AuroraEmerald,
                )
            }
        }
    }
}

@Composable
private fun MetricBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = ArcticDeep,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

private fun detectMaxRefreshRate(context: Context): Int {
    val dm = context.getSystemService(DisplayManager::class.java)
    val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return 60
    val modes = display.supportedModes
    val maxHz = modes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
    return maxHz.roundToInt().coerceAtLeast(30)
}
