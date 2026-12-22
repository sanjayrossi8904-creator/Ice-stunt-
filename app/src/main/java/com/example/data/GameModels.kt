package com.example.data

enum class SensitivityPreset(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    CUSTOM("Custom"),
}

enum class GraphicsPreset(val label: String, val summary: String) {
    LOW("Low", "Simplified ice surface, no shadows, max battery"),
    MEDIUM("Medium", "Balanced lighting, soft shadows, standard frost"),
    HIGH("High", "Dynamic ice reflections, dense snow, crisp shadows"),
}

enum class Handedness(val label: String) {
    RIGHT("Right-Handed"),
    LEFT("Left-Handed"),
}

enum class TrackId(
    val title: String,
    val subtitle: String,
    val lapLengthMeters: Float,
    val baseDifficulty: Float,
) {
    GLACIER("Glacier Circuit", "Crystal canyons & fast S-bends", 620f, 1.0f),
    AURORA("Aurora Valley", "Banked night drifts under northern lights", 700f, 1.15f),
    FROSTPEAK("Frostpeak Arena", "High-altitude championship oval", 540f, 1.25f),
}

enum class RoomStatus {
    LOBBY,
    RACING,
    FINISHED,
}

enum class ConnectionHealth(val label: String) {
    ONLINE("Ready"),
    RECONNECTING("Reconnecting"),
    DISCONNECTED("Offline"),
}

enum class HudControlId(val label: String, val shortTag: String) {
    JOYSTICK("Joystick", "MOVE"),
    JUMP("Jump", "JUMP"),
    DOWN("Down", "SLIDE"),
    FRONT("Front", "BOOST"),
    FAST("Fast", "SPRINT"),
}

data class HudControlTransform(
    val x: Float,      // Normalized 0.04..0.96
    val y: Float,      // Normalized 0.04..0.96
    val scale: Float,  // 0.30..1.50
    val alpha: Float,  // 0.10..1.00
) {
    fun clamped(): HudControlTransform = copy(
        x = x.coerceIn(0.05f, 0.95f),
        y = y.coerceIn(0.08f, 0.92f),
        scale = scale.coerceIn(0.30f, 1.50f),
        alpha = alpha.coerceIn(0.10f, 1.00f),
    )
}

data class HudSlotConfig(
    val slotIndex: Int = 1,
    val handedness: Handedness = Handedness.RIGHT,
    val actionSpacing: Float = 12f, // 0..48 dp
    val joystick: HudControlTransform = HudControlTransform(0.16f, 0.72f, 1.0f, 0.85f),
    val jump: HudControlTransform = HudControlTransform(0.88f, 0.56f, 0.90f, 0.88f),
    val down: HudControlTransform = HudControlTransform(0.73f, 0.82f, 0.86f, 0.88f),
    val front: HudControlTransform = HudControlTransform(0.86f, 0.77f, 0.96f, 0.92f),
    val fast: HudControlTransform = HudControlTransform(0.72f, 0.61f, 0.86f, 0.88f),
) {
    fun control(id: HudControlId): HudControlTransform = when (id) {
        HudControlId.JOYSTICK -> joystick
        HudControlId.JUMP -> jump
        HudControlId.DOWN -> down
        HudControlId.FRONT -> front
        HudControlId.FAST -> fast
    }

    fun withControl(id: HudControlId, transform: HudControlTransform): HudSlotConfig {
        val c = transform.clamped()
        return when (id) {
            HudControlId.JOYSTICK -> copy(joystick = c)
            HudControlId.JUMP -> copy(jump = c)
            HudControlId.DOWN -> copy(down = c)
            HudControlId.FRONT -> copy(front = c)
            HudControlId.FAST -> copy(fast = c)
        }
    }

    fun mirrored(target: Handedness): HudSlotConfig {
        if (target == handedness) return this
        return copy(
            handedness = target,
            joystick = joystick.copy(x = (1f - joystick.x).coerceIn(0.05f, 0.95f)),
            jump = jump.copy(x = (1f - jump.x).coerceIn(0.05f, 0.95f)),
            down = down.copy(x = (1f - down.x).coerceIn(0.05f, 0.95f)),
            front = front.copy(x = (1f - front.x).coerceIn(0.05f, 0.95f)),
            fast = fast.copy(x = (1f - fast.x).coerceIn(0.05f, 0.95f)),
        )
    }

    companion object {
        fun defaultForSlot(slotIndex: Int): HudSlotConfig = when (slotIndex) {
            2 -> HudSlotConfig(
                slotIndex = 2,
                handedness = Handedness.RIGHT,
                actionSpacing = 18f,
                joystick = HudControlTransform(0.15f, 0.70f, 1.10f, 0.82f),
                jump = HudControlTransform(0.89f, 0.50f, 0.95f, 0.90f),
                down = HudControlTransform(0.71f, 0.80f, 0.92f, 0.86f),
                front = HudControlTransform(0.85f, 0.74f, 1.05f, 0.95f),
                fast = HudControlTransform(0.72f, 0.57f, 0.90f, 0.86f),
            )
            3 -> HudSlotConfig(
                slotIndex = 3,
                handedness = Handedness.LEFT,
                actionSpacing = 14f,
                joystick = HudControlTransform(0.84f, 0.72f, 1.0f, 0.85f),
                jump = HudControlTransform(0.12f, 0.56f, 0.90f, 0.88f),
                down = HudControlTransform(0.27f, 0.82f, 0.86f, 0.88f),
                front = HudControlTransform(0.14f, 0.77f, 0.96f, 0.92f),
                fast = HudControlTransform(0.28f, 0.61f, 0.86f, 0.88f),
            )
            else -> HudSlotConfig(slotIndex = 1)
        }
    }
}

/**
 * Player sensitivity, camera rig, graphics, and profile settings.
 * Default values match Section 12 exactly:
 * Camera 70, Joystick 75, Horizontal 70, Vertical 60, Button Size 60%,
 * Camera Follow 75, Skating Acceleration 70.
 */
data class PlayerSettings(
    val displayName: String = "sanjay v",
    val skaterColorHex: String = "#33E8FF",
    val sensitivityPreset: SensitivityPreset = SensitivityPreset.CUSTOM,
    val cameraSensitivity: Int = 70,
    val joystickSensitivity: Int = 75,
    val horizontalSensitivity: Int = 70,
    val verticalSensitivity: Int = 60,
    val buttonSizePercent: Int = 60,
    val cameraFollowSensitivity: Int = 75,
    val skatingAccelSensitivity: Int = 70,
    val cameraDistance: Float = 6.5f,
    val cameraHeight: Float = 3.2f,
    val driftAssistEnabled: Boolean = true,
    val graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH,
    val fpsCap: Int = 60,
    val activeHudSlot: Int = 1,
) {
    fun applyPreset(preset: SensitivityPreset): PlayerSettings = when (preset) {
        SensitivityPreset.LOW -> copy(
            sensitivityPreset = SensitivityPreset.LOW,
            cameraSensitivity = 40,
            joystickSensitivity = 45,
            horizontalSensitivity = 42,
            verticalSensitivity = 36,
            buttonSizePercent = 70,
            cameraFollowSensitivity = 50,
            skatingAccelSensitivity = 50,
        )
        SensitivityPreset.MEDIUM -> copy(
            sensitivityPreset = SensitivityPreset.MEDIUM,
            cameraSensitivity = 65,
            joystickSensitivity = 68,
            horizontalSensitivity = 65,
            verticalSensitivity = 55,
            buttonSizePercent = 60,
            cameraFollowSensitivity = 70,
            skatingAccelSensitivity = 65,
        )
        SensitivityPreset.HIGH -> copy(
            sensitivityPreset = SensitivityPreset.HIGH,
            cameraSensitivity = 92,
            joystickSensitivity = 90,
            horizontalSensitivity = 90,
            verticalSensitivity = 82,
            buttonSizePercent = 55,
            cameraFollowSensitivity = 92,
            skatingAccelSensitivity = 90,
        )
        SensitivityPreset.CUSTOM -> copy(sensitivityPreset = SensitivityPreset.CUSTOM)
    }
}

data class RaceRoom(
    val roomCode: String = "",
    val ownerId: String = "",
    val trackId: String = "GLACIER",
    val laps: Long = 3L,
    val status: String = "LOBBY",
    val fillWithAiBots: Boolean = true,
    val memberUids: List<String> = emptyList(),
    val maxPlayers: Long = 8L,
) {
    val trackEnum: TrackId
        get() = TrackId.entries.firstOrNull { it.name == trackId } ?: TrackId.GLACIER

    val statusEnum: RoomStatus
        get() = RoomStatus.entries.firstOrNull { it.name == status } ?: RoomStatus.LOBBY
}

data class RoomPlayer(
    val userId: String = "",
    val roomOwnerId: String = "",
    val displayName: String = "Skater",
    val skaterColor: String = "#33E8FF",
    val ready: Boolean = false,
    val progressMeters: Double = 0.0,
    val currentLap: Long = 1L,
    val finished: Boolean = false,
    val finishTimeMs: Long = 0L,
    val speedKmh: Double = 0.0,
    val connectionState: String = "ONLINE",
    val lastHeartbeatMs: Long = 0L,
    val isAiBot: Boolean = false,
) {
    val connectionEnum: ConnectionHealth
        get() = ConnectionHealth.entries.firstOrNull { it.name == connectionState } ?: ConnectionHealth.ONLINE

    fun effectiveConnection(nowMs: Long): ConnectionHealth {
        if (isAiBot) return ConnectionHealth.ONLINE
        if (lastHeartbeatMs <= 0L) return connectionEnum
        val age = nowMs - lastHeartbeatMs
        return when {
            age > 20_000L -> ConnectionHealth.DISCONNECTED
            age > 8_500L -> ConnectionHealth.RECONNECTING
            else -> ConnectionHealth.ONLINE
        }
    }
}

data class LeaderboardEntry(
    val id: String,
    val displayName: String,
    val skaterColorHex: String,
    val progressMeters: Float,
    val currentLap: Int,
    val speedKmh: Float,
    val isLocalPlayer: Boolean,
    val isAiBot: Boolean,
    val finished: Boolean,
    val connectionHealth: ConnectionHealth = ConnectionHealth.ONLINE,
)

enum class AppTab(val label: String) {
    RACE("Race"),
    SENSITIVITY("Control"),
    GRAPHICS("Graphics"),
    ROOM("Room"),
}
