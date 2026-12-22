package com.example.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.Handedness
import com.example.data.HudControlId
import com.example.data.HudSlotConfig
import com.example.ui.theme.ArcticBorder
import com.example.ui.theme.ArcticDeep
import com.example.ui.theme.ArcticVoid
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.NitroAmber
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive Free Fire-Style drag-and-drop HUD Editor overlay on top of the live 3D game screen.
 * Features:
 *  - Drag & clamp any of the 5 controls (Joystick, Jump, Down/Slide, Front/Boost, Fast/Sprint)
 *  - Scale button size (30% to 150%) and Opacity (10% to 100%)
 *  - Adjust spacing/padding between action buttons (0 to 48 dp)
 *  - Toggle Right-Handed / Left-Handed (mirrored) layout presets
 *  - Switch between Layout 1, Layout 2, and Layout 3
 *  - Save Layout & Restore Default actions
 */
@Composable
fun HudEditorOverlay(
    slot: HudSlotConfig,
    containerWidthPx: Float,
    containerHeightPx: Float,
    onSlotChange: (HudSlotConfig) -> Unit,
    onSwitchSlot: (Int) -> Unit,
    onSave: () -> Unit,
    onRestoreDefault: () -> Unit,
    onCancel: () -> Unit,
) {
    var selectedControl by remember { mutableStateOf(HudControlId.FRONT) }
    val density = LocalDensity.current
    val selectedTransform = slot.control(selectedControl)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcticVoid.copy(alpha = 0.42f))
            .testTag("hud_editor_overlay")
    ) {
        // Subtle editor grid border hint
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
                .border(1.dp, GlacierCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
        )

        // Draggable controls
        HudControlId.entries.forEach { controlId ->
            val cfg = slot.control(controlId)
            val isSelected = controlId == selectedControl
            val baseDp = if (controlId == HudControlId.JOYSTICK) 96f else 62f
            val visualDp = (baseDp * cfg.scale).coerceIn(32f, 152f).dp
            val visualPx = with(density) { visualDp.toPx() }
            val accent = when (controlId) {
                HudControlId.JOYSTICK -> GlacierCyan
                HudControlId.JUMP -> GlacierCyan
                HudControlId.DOWN -> Color(0xFF93C5FD)
                HudControlId.FRONT -> NitroAmber
                HudControlId.FAST -> AuroraEmerald
            }
            val icon = when (controlId) {
                HudControlId.JOYSTICK -> Icons.Default.Gamepad
                HudControlId.JUMP -> Icons.Default.ArrowUpward
                HudControlId.DOWN -> Icons.Default.ArrowDownward
                HudControlId.FRONT -> Icons.Default.Bolt
                HudControlId.FAST -> Icons.Default.FastForward
            }

            Box(
                modifier = Modifier
                    .offset {
                        val cx = (cfg.x * containerWidthPx).coerceIn(visualPx * 0.5f, (containerWidthPx - visualPx * 0.5f).coerceAtLeast(visualPx * 0.5f))
                        val cy = (cfg.y * containerHeightPx).coerceIn(visualPx * 0.5f, (containerHeightPx - visualPx * 0.5f).coerceAtLeast(visualPx * 0.5f))
                        IntOffset((cx - visualPx * 0.5f).roundToInt(), (cy - visualPx * 0.5f).roundToInt())
                    }
                    .size(visualDp)
                    .alpha(cfg.alpha.coerceAtLeast(0.28f)) // Keep faintly selectable inside editor
                    .clip(CircleShape)
                    .background(if (isSelected) accent.copy(alpha = 0.32f) else ArcticVoid.copy(alpha = 0.72f))
                    .border(
                        width = if (isSelected) 3.dp else 1.5.dp,
                        color = if (isSelected) Color.White else accent,
                        shape = CircleShape,
                    )
                    .pointerInput(controlId, containerWidthPx, containerHeightPx, slot) {
                        detectDragGestures(
                            onDragStart = { selectedControl = controlId },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val current = slot.control(controlId)
                                val nx = ((current.x * containerWidthPx + dragAmount.x) / containerWidthPx.coerceAtLeast(1f))
                                val ny = ((current.y * containerHeightPx + dragAmount.y) / containerHeightPx.coerceAtLeast(1f))
                                onSlotChange(
                                    slot.withControl(controlId, current.copy(x = nx, y = ny))
                                )
                            },
                        )
                    }
                    .testTag("hud_drag_${controlId.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icon, contentDescription = controlId.label, tint = accent, modifier = Modifier.size((visualDp * 0.36f).coerceIn(14.dp, 34.dp)))
                    if (visualDp >= 44.dp) {
                        Text(
                            text = controlId.shortTag,
                            style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }

        // Top Inspector Control Panel (compact so lower screen stays draggable)
        Surface(
            color = ArcticDeep.copy(alpha = 0.94f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(10.dp)
                .border(1.dp, GlacierCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Row 1: Slot Selector + Mirror Handedness + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        (1..3).forEach { idx ->
                            FilterChip(
                                selected = slot.slotIndex == idx,
                                onClick = { onSwitchSlot(idx) },
                                label = { Text("L$idx", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GlacierCyan,
                                    selectedLabelColor = ArcticVoid,
                                ),
                                modifier = Modifier.testTag("hud_slot_$idx"),
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = {
                                val next = if (slot.handedness == Handedness.RIGHT) Handedness.LEFT else Handedness.RIGHT
                                onSlotChange(slot.mirrored(next))
                            },
                            modifier = Modifier.height(48.dp).testTag("hud_mirror_button"),
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (slot.handedness == Handedness.RIGHT) "RIGHT" else "LEFT", style = MaterialTheme.typography.labelSmall)
                        }
                        Surface(
                            onClick = onCancel,
                            color = ArcticVoid,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.size(48.dp).border(1.dp, ArcticBorder, RoundedCornerShape(8.dp)).testTag("hud_cancel_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Close, contentDescription = "Close Editor", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }

                // Row 2: Selected control selector + Size & Opacity sliders
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "DRAG TO MOVE • ${selectedControl.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlacierCyan,
                    )
                    Text(
                        text = "X ${(selectedTransform.x * 100).roundToInt()}%  Y ${(selectedTransform.y * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Size (30% - 150%) & Transparency (10% - 100%)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "SIZE ${(selectedTransform.scale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                        Slider(
                            value = selectedTransform.scale,
                            onValueChange = { s ->
                                onSlotChange(slot.withControl(selectedControl, selectedTransform.copy(scale = s)))
                            },
                            valueRange = 0.30f..1.50f,
                            colors = SliderDefaults.colors(thumbColor = GlacierCyan, activeTrackColor = GlacierCyan),
                            modifier = Modifier.testTag("hud_size_slider"),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "OPACITY ${(selectedTransform.alpha * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                        Slider(
                            value = selectedTransform.alpha,
                            onValueChange = { a ->
                                onSlotChange(slot.withControl(selectedControl, selectedTransform.copy(alpha = a)))
                            },
                            valueRange = 0.10f..1.00f,
                            colors = SliderDefaults.colors(thumbColor = NitroAmber, activeTrackColor = NitroAmber),
                            modifier = Modifier.testTag("hud_opacity_slider"),
                        )
                    }
                }

                // Action Button Spacing Slider (re-arranges the 4 action buttons radially live!)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "SPACING ${slot.actionSpacing.roundToInt()}dp",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.width(88.dp),
                    )
                    Slider(
                        value = slot.actionSpacing,
                        onValueChange = { spacing ->
                            val anchor = slot.front
                            val radiusX = (0.095f + spacing * 0.0022f).coerceIn(0.08f, 0.22f)
                            val radiusY = (0.135f + spacing * 0.0032f).coerceIn(0.11f, 0.29f)
                            val sign = if (slot.handedness == Handedness.RIGHT) -1f else 1f
                            val updated = slot.copy(
                                actionSpacing = spacing,
                                jump = slot.jump.copy(
                                    x = (anchor.x + cos(Math.toRadians(95.0)).toFloat() * radiusX * -sign).coerceIn(0.06f, 0.94f),
                                    y = (anchor.y - radiusY * 1.35f).coerceIn(0.12f, 0.90f),
                                ),
                                fast = slot.fast.copy(
                                    x = (anchor.x + sign * radiusX * 1.08f).coerceIn(0.06f, 0.94f),
                                    y = (anchor.y - radiusY * 0.96f).coerceIn(0.12f, 0.90f),
                                ),
                                down = slot.down.copy(
                                    x = (anchor.x + sign * radiusX * 1.15f).coerceIn(0.06f, 0.94f),
                                    y = (anchor.y + sin(Math.toRadians(22.0)).toFloat() * radiusY * 0.95f).coerceIn(0.12f, 0.90f),
                                ),
                            )
                            onSlotChange(updated)
                        },
                        valueRange = 0f..48f,
                        colors = SliderDefaults.colors(thumbColor = AuroraEmerald, activeTrackColor = AuroraEmerald),
                        modifier = Modifier.weight(1f).testTag("hud_spacing_slider"),
                    )
                }

                // Bottom action row: Restore Default & Save Layout
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onRestoreDefault,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("hud_restore_default_button"),
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("RESTORE", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = onSave,
                        colors = ButtonDefaults.buttonColors(containerColor = GlacierCyan, contentColor = ArcticVoid),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("hud_save_layout_button"),
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SAVE LAYOUT", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
