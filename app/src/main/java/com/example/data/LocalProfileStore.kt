package com.example.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Zero-latency local persistence layer (Android SharedPreferences) backing
 * Section 17 Persistent Save & Immediate Apply System.
 * All sensitivity values, 3 custom HUD layout slots, graphics presets, FPS caps,
 * and skater customization persist across app restarts and apply instantly.
 */
class LocalProfileStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSettings(): PlayerSettings = PlayerSettings(
        displayName = prefs.getString("display_name", "sanjay v") ?: "sanjay v",
        skaterColorHex = prefs.getString("skater_color", "#33E8FF") ?: "#33E8FF",
        sensitivityPreset = SensitivityPreset.entries.firstOrNull {
            it.name == prefs.getString("sensitivity_preset", SensitivityPreset.CUSTOM.name)
        } ?: SensitivityPreset.CUSTOM,
        cameraSensitivity = prefs.getInt("camera_sens", 70).coerceIn(1, 100),
        joystickSensitivity = prefs.getInt("joystick_sens", 75).coerceIn(1, 100),
        horizontalSensitivity = prefs.getInt("horiz_sens", 70).coerceIn(1, 100),
        verticalSensitivity = prefs.getInt("vert_sens", 60).coerceIn(1, 100),
        buttonSizePercent = prefs.getInt("button_size_pct", 60).coerceIn(30, 150),
        cameraFollowSensitivity = prefs.getInt("cam_follow_sens", 75).coerceIn(1, 100),
        skatingAccelSensitivity = prefs.getInt("skate_accel_sens", 70).coerceIn(1, 100),
        cameraDistance = prefs.getFloat("cam_dist", 6.5f).coerceIn(3.0f, 12.0f),
        cameraHeight = prefs.getFloat("cam_height", 3.2f).coerceIn(1.5f, 7.0f),
        driftAssistEnabled = prefs.getBoolean("drift_assist", true),
        graphicsPreset = GraphicsPreset.entries.firstOrNull {
            it.name == prefs.getString("graphics_preset", GraphicsPreset.HIGH.name)
        } ?: GraphicsPreset.HIGH,
        fpsCap = if (prefs.getInt("fps_cap", 60) == 30) 30 else 60,
        activeHudSlot = prefs.getInt("active_hud_slot", 1).coerceIn(1, 3),
    )

    fun saveSettings(s: PlayerSettings) {
        prefs.edit()
            .putString("display_name", s.displayName.take(40).ifBlank { "sanjay v" })
            .putString("skater_color", s.skaterColorHex)
            .putString("sensitivity_preset", s.sensitivityPreset.name)
            .putInt("camera_sens", s.cameraSensitivity.coerceIn(1, 100))
            .putInt("joystick_sens", s.joystickSensitivity.coerceIn(1, 100))
            .putInt("horiz_sens", s.horizontalSensitivity.coerceIn(1, 100))
            .putInt("vert_sens", s.verticalSensitivity.coerceIn(1, 100))
            .putInt("button_size_pct", s.buttonSizePercent.coerceIn(30, 150))
            .putInt("cam_follow_sens", s.cameraFollowSensitivity.coerceIn(1, 100))
            .putInt("skate_accel_sens", s.skatingAccelSensitivity.coerceIn(1, 100))
            .putFloat("cam_dist", s.cameraDistance.coerceIn(3.0f, 12.0f))
            .putFloat("cam_height", s.cameraHeight.coerceIn(1.5f, 7.0f))
            .putBoolean("drift_assist", s.driftAssistEnabled)
            .putString("graphics_preset", s.graphicsPreset.name)
            .putInt("fps_cap", if (s.fpsCap == 30) 30 else 60)
            .putInt("active_hud_slot", s.activeHudSlot.coerceIn(1, 3))
            .apply()
    }

    fun loadHudSlot(slotIndex: Int): HudSlotConfig {
        val idx = slotIndex.coerceIn(1, 3)
        val p = "hud_s${idx}_"
        val def = HudSlotConfig.defaultForSlot(idx)
        return HudSlotConfig(
            slotIndex = idx,
            handedness = Handedness.entries.firstOrNull {
                it.name == prefs.getString("${p}hand", def.handedness.name)
            } ?: def.handedness,
            actionSpacing = prefs.getFloat("${p}spacing", def.actionSpacing).coerceIn(0f, 48f),
            joystick = readControl(p, "joy", def.joystick),
            jump = readControl(p, "jump", def.jump),
            down = readControl(p, "down", def.down),
            front = readControl(p, "front", def.front),
            fast = readControl(p, "fast", def.fast),
        )
    }

    fun saveHudSlot(slot: HudSlotConfig) {
        val idx = slot.slotIndex.coerceIn(1, 3)
        val p = "hud_s${idx}_"
        prefs.edit().apply {
            putString("${p}hand", slot.handedness.name)
            putFloat("${p}spacing", slot.actionSpacing.coerceIn(0f, 48f))
            writeControl(this, p, "joy", slot.joystick.clamped())
            writeControl(this, p, "jump", slot.jump.clamped())
            writeControl(this, p, "down", slot.down.clamped())
            writeControl(this, p, "front", slot.front.clamped())
            writeControl(this, p, "fast", slot.fast.clamped())
            apply()
        }
    }

    fun loadAllHudSlots(): Map<Int, HudSlotConfig> = mapOf(
        1 to loadHudSlot(1),
        2 to loadHudSlot(2),
        3 to loadHudSlot(3),
    )

    private fun readControl(prefix: String, key: String, def: HudControlTransform): HudControlTransform =
        HudControlTransform(
            x = prefs.getFloat("${prefix}${key}_x", def.x),
            y = prefs.getFloat("${prefix}${key}_y", def.y),
            scale = prefs.getFloat("${prefix}${key}_s", def.scale),
            alpha = prefs.getFloat("${prefix}${key}_a", def.alpha),
        ).clamped()

    private fun writeControl(editor: SharedPreferences.Editor, prefix: String, key: String, t: HudControlTransform) {
        editor.putFloat("${prefix}${key}_x", t.x)
        editor.putFloat("${prefix}${key}_y", t.y)
        editor.putFloat("${prefix}${key}_s", t.scale)
        editor.putFloat("${prefix}${key}_a", t.alpha)
    }

    companion object {
        private const val PREFS_NAME = "ice_skating_rush_profile_v1"
    }
}
