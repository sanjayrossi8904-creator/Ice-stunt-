package com.example.game

import com.example.data.PlayerSettings
import com.example.data.TrackId
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class SkaterAnimState {
    IDLE,
    GLIDE,
    DRIFT_LEAN,
    JUMP_TAKEOFF,
    MID_AIR_TUCK,
    LANDING_RECOVERY,
    BOOST_TUCK,
    SLIDE_CROUCH,
}

data class MultiTouchInput(
    val joyX: Float = 0f,        // -1..1
    val joyY: Float = 0f,        // -1..1 (negative = push forward)
    val sprintHeld: Boolean = false,
    val boostHeld: Boolean = false,
    val slideHeld: Boolean = false,
    val jumpQueued: Boolean = false,
    val cameraOrbitDeltaX: Float = 0f,
    val cameraOrbitDeltaY: Float = 0f,
)

data class RacerBody(
    val id: String,
    var displayName: String,
    var colorHex: String,
    val isLocal: Boolean,
    val isAiBot: Boolean,
    var trackS: Float = 0f,          // Distance along track (meters)
    var lateralOffset: Float = 0f,   // -1..1 lane position (half track width = 1.0)
    var heightY: Float = 0f,         // Jump height (meters)
    var verticalVel: Float = 0f,
    var speedMs: Float = 0f,         // Forward speed (m/s)
    var lateralVel: Float = 0f,      // Sideways drift velocity
    var headingOffset: Float = 0f,   // Relative yaw to track tangent (radians)
    var leanAngle: Float = 0f,       // Visual banking angle (-1..1)
    var driftSlip: Float = 0f,       // Drift intensity 0..1
    var nitroEnergy: Float = 100f,   // 0..100
    var stridePhase: Float = 0f,     // Skate stroke animation phase
    var animState: SkaterAnimState = SkaterAnimState.IDLE,
    var animBlend: Float = 0f,       // Smooth 0..1 transition weight
    var landingTimer: Float = 0f,
    var finished: Boolean = false,
    var finishTimeMs: Long = 0L,
    // AI tuning parameters
    var aiSkill: Float = 0.88f,
    var aiTargetLane: Float = 0f,
    var aiBoostCooldown: Float = 2f,
) {
    val speedKmh: Float get() = speedMs * 3.6f
    fun currentLap(lapLength: Float, totalLaps: Int): Int =
        ((trackS / lapLength).toInt() + 1).coerceIn(1, totalLaps)
}

data class CameraRigState(
    var orbitalYaw: Float = 0f,      // User-controlled camera yaw offset (radians)
    var orbitalPitch: Float = 0.14f, // User-controlled pitch offset (radians)
    var smoothedYaw: Float = 0f,
    var smoothedY: Float = 3.2f,
    var smoothedDistance: Float = 6.5f,
    var smoothedLookAhead: Float = 14f,
)

data class SnowParticle(
    var x: Float,      // Normalized screen/world offset
    var y: Float,
    var z: Float,      // Depth 0.2..2.5
    var speed: Float,
    var size: Float,
    var isSpark: Boolean = false,
)

/**
 * Pure Kotlin competitive ice skating physics engine with:
 * - Multi-touch simultaneous inputs (steer + sprint + boost + slide + jump)
 * - Natural ice drifting momentum & progressive braking
 * - Smart Ice Drift Assist (subtle AI recovery steering on over-drift)
 * - Smooth orbital camera rig with gentle jump/landing smoothing
 * - Adaptive AI rival bots that dynamically match race pace
 */
class SkatingPhysicsEngine {

    val camera = CameraRigState()
    var driftAssistTriggered: Boolean = false
        private set

    fun trackCurvatureAt(track: TrackId, distanceMeters: Float): Float {
        val phase = (distanceMeters / track.lapLengthMeters) * (Math.PI.toFloat() * 2f)
        return when (track) {
            TrackId.GLACIER -> sin(phase * 2f) * 0.65f + cos(phase * 3f) * 0.25f
            TrackId.AURORA -> sin(phase) * 0.55f + sin(phase * 3f) * 0.60f
            TrackId.FROSTPEAK -> sin(phase * 2f) * 0.85f
        }
    }

    fun isBoostPadAt(track: TrackId, distanceMeters: Float): Boolean {
        val local = distanceMeters % track.lapLengthMeters
        val spacing = track.lapLengthMeters / 4f
        val mod = local % spacing
        return mod in 45f..64f
    }

    fun stepPlayer(
        body: RacerBody,
        input: MultiTouchInput,
        settings: PlayerSettings,
        track: TrackId,
        totalLaps: Int,
        raceElapsedMs: Long,
        dt: Float,
    ) {
        val safeDt = dt.coerceIn(0.001f, 0.05f)
        val totalDistance = track.lapLengthMeters * totalLaps

        // Sensitivity multipliers derived directly from live sliders (Section 12)
        val joyMul = 0.45f + (settings.joystickSensitivity / 100f) * 1.15f
        val horizMul = 0.50f + (settings.horizontalSensitivity / 100f) * 1.0f
        val vertMul = 0.45f + (settings.verticalSensitivity / 100f) * 1.0f
        val accelMul = 0.55f + (settings.skatingAccelSensitivity / 100f) * 0.95f
        val camSensMul = 0.35f + (settings.cameraSensitivity / 100f) * 1.35f
        val camFollowMul = (0.04f + (settings.cameraFollowSensitivity / 100f) * 0.18f) * 60f * safeDt

        // Camera orbital input (horizontal & vertical sensitivity applied live)
        camera.orbitalYaw = (camera.orbitalYaw + input.cameraOrbitDeltaX * 0.0045f * camSensMul * horizMul)
            .coerceIn(-0.95f, 0.95f)
        camera.orbitalPitch = (camera.orbitalPitch + input.cameraOrbitDeltaY * 0.0030f * camSensMul * vertMul)
            .coerceIn(-0.18f, 0.42f)

        // Forward throttle from joystick forward push (-Y) + Sprint button + Boost button
        val joyThrottle = (-input.joyY * vertMul).coerceIn(-0.85f, 1.0f)
        val sprintBonus = if (input.sprintHeld) 1.0f else 0.0f
        val boosting = input.boostHeld && body.nitroEnergy > 4f
        val onPad = isBoostPadAt(track, body.trackS) && abs(body.lateralOffset) < 0.45f

        val baseCruiseMs = 15.5f
        val sprintMaxMs = 26.5f
        val boostMaxMs = 35.5f
        val targetMax = when {
            boosting || onPad -> boostMaxMs
            input.sprintHeld -> sprintMaxMs
            joyThrottle > 0.08f -> baseCruiseMs + joyThrottle * 10.5f
            joyThrottle < -0.15f -> 0f
            else -> 12.2f // Gentle automatic ice glide momentum in Rush mode
        }

        // Smooth acceleration curve & progressive braking (Down = Crouch/Slide brake)
        val accelRate = (11.5f + if (boosting) 16f else 0f) * accelMul
        val brakeRate = if (input.slideHeld || joyThrottle < -0.2f) 18.5f else 5.2f

        if (body.speedMs < targetMax) {
            val curve = 1f - (body.speedMs / (targetMax + 4f)).coerceIn(0f, 0.85f)
            body.speedMs = (body.speedMs + accelRate * (0.55f + curve * 0.65f) * safeDt).coerceAtMost(targetMax)
        } else {
            body.speedMs = (body.speedMs - brakeRate * safeDt).coerceAtLeast(targetMax)
        }
        if (onPad && body.speedMs < 33f) body.speedMs = 33f

        // Energy management
        if (boosting) {
            body.nitroEnergy = (body.nitroEnergy - 32f * safeDt).coerceAtLeast(0f)
        } else {
            val driftCharge = if (body.driftSlip > 0.35f) 18f else 7.5f
            body.nitroEnergy = (body.nitroEnergy + driftCharge * safeDt).coerceAtMost(100f)
        }

        // Track curvature induces outward centrifugal ice drift
        val curvature = trackCurvatureAt(track, body.trackS)
        val steerInput = (input.joyX * joyMul * horizMul).coerceIn(-1.4f, 1.4f)
        val centrifugal = -curvature * (body.speedMs / 30f) * 1.15f

        // Ice drift momentum: low grip during slide or sharp steering
        val grip = if (input.slideHeld) 2.2f else 4.6f
        val targetLatVel = steerInput * 1.55f + centrifugal * 0.65f
        body.lateralVel += (targetLatVel - body.lateralVel) * (grip * safeDt).coerceAtMost(1f)

        // Smart Ice Drift Assist (Section 18 — subtle AI steering recovery without stealing control)
        driftAssistTriggered = false
        if (settings.driftAssistEnabled) {
            val nearOuterWall = abs(body.lateralOffset) > 0.72f && body.lateralVel * body.lateralOffset > 0f
            val excessiveSlip = abs(body.lateralVel - steerInput * 1.2f) > 0.85f
            if (nearOuterWall || excessiveSlip) {
                val recoveryPush = -body.lateralOffset * 0.55f - body.lateralVel * 0.42f
                body.lateralVel += recoveryPush * safeDt * 3.8f
                driftAssistTriggered = true
            }
        }

        body.lateralOffset += body.lateralVel * safeDt
        if (abs(body.lateralOffset) > 0.96f) {
            body.lateralOffset = body.lateralOffset.coerceIn(-0.96f, 0.96f)
            body.lateralVel *= -0.25f
            body.speedMs *= 0.90f // Soft snow-wall graze slowdown
        }

        // Heading & drift slip metrics
        body.headingOffset += (steerInput * 0.38f - body.headingOffset) * (6.5f * safeDt).coerceAtMost(1f)
        body.leanAngle += ((steerInput * 0.78f + curvature * 0.35f).coerceIn(-1f, 1f) - body.leanAngle) * (8f * safeDt).coerceAtMost(1f)
        body.driftSlip = ((abs(body.lateralVel - steerInput * 0.95f) * 0.85f) + if (input.slideHeld) 0.4f else 0f).coerceIn(0f, 1f)

        // Jump takeoff, mid-air tuck, and landing recovery
        if (input.jumpQueued && body.heightY <= 0.01f) {
            body.verticalVel = 7.4f
            body.animState = SkaterAnimState.JUMP_TAKEOFF
            body.animBlend = 0f
        }
        if (body.heightY > 0f || body.verticalVel > 0f) {
            body.heightY += body.verticalVel * safeDt
            body.verticalVel -= 18.8f * safeDt
            if (body.heightY <= 0f) {
                body.heightY = 0f
                body.verticalVel = 0f
                body.landingTimer = 0.24f
            }
        }
        if (body.landingTimer > 0f) {
            body.landingTimer = (body.landingTimer - safeDt).coerceAtLeast(0f)
        }

        // Advance forward distance
        body.trackS += body.speedMs * safeDt
        body.stridePhase += (body.speedMs * 0.42f + sprintBonus * 1.4f) * safeDt

        if (!body.finished && body.trackS >= totalDistance) {
            body.finished = true
            body.finishTimeMs = raceElapsedMs
        }

        // Animation state blending
        val targetState = when {
            body.landingTimer > 0f -> SkaterAnimState.LANDING_RECOVERY
            body.heightY > 0.15f && body.verticalVel > 1.5f -> SkaterAnimState.JUMP_TAKEOFF
            body.heightY > 0.05f -> SkaterAnimState.MID_AIR_TUCK
            boosting || onPad -> SkaterAnimState.BOOST_TUCK
            input.slideHeld -> SkaterAnimState.SLIDE_CROUCH
            body.driftSlip > 0.36f -> SkaterAnimState.DRIFT_LEAN
            body.speedMs > 1.2f -> SkaterAnimState.GLIDE
            else -> SkaterAnimState.IDLE
        }
        if (targetState != body.animState) {
            body.animState = targetState
            body.animBlend = 0f
        } else {
            body.animBlend = (body.animBlend + safeDt * 6.5f).coerceAtMost(1f)
        }

        // Smooth camera rig — zero jitter, gentle jump/landing vertical damping
        val desiredYaw = body.headingOffset * 0.42f + curvature * 0.26f + camera.orbitalYaw
        camera.smoothedYaw += (desiredYaw - camera.smoothedYaw) * camFollowMul.coerceIn(0.03f, 0.35f)
        // Gently absorb orbital yaw back towards center when player is not actively dragging
        if (abs(input.cameraOrbitDeltaX) < 0.01f) {
            camera.orbitalYaw *= (1f - 1.2f * safeDt).coerceAtLeast(0f)
        }

        val targetCamY = settings.cameraHeight + body.heightY * 0.36f + camera.orbitalPitch * 2.2f
        camera.smoothedY += (targetCamY - camera.smoothedY) * (4.8f * safeDt).coerceAtMost(1f)
        val speedZoom = (body.speedMs / 36f) * 1.45f
        val targetDist = settings.cameraDistance + speedZoom
        camera.smoothedDistance += (targetDist - camera.smoothedDistance) * (4.2f * safeDt).coerceAtMost(1f)
        camera.smoothedLookAhead = 14f + body.speedMs * 0.35f
    }

    /**
     * Adaptive AI Rival Bot controller (Section 18).
     * Rubber-bands difficulty, drifting line, and boost timing dynamically
     * relative to the local player so races stay neck-and-neck and exciting.
     */
    fun stepAiBot(
        bot: RacerBody,
        playerS: Float,
        track: TrackId,
        totalLaps: Int,
        raceElapsedMs: Long,
        dt: Float,
    ) {
        val safeDt = dt.coerceIn(0.001f, 0.05f)
        val totalDistance = track.lapLengthMeters * totalLaps
        val delta = playerS - bot.trackS // positive means bot is behind player
        val adaptiveBoost = (delta / 85f).coerceIn(-0.18f, 0.24f)
        val curvature = trackCurvatureAt(track, bot.trackS)

        bot.aiBoostCooldown -= safeDt
        val wantsBoost = bot.aiBoostCooldown <= 0f && bot.nitroEnergy > 45f && abs(curvature) < 0.4f
        if (wantsBoost) {
            bot.aiBoostCooldown = 3.8f + (1f - bot.aiSkill) * 2.5f
            bot.nitroEnergy = (bot.nitroEnergy - 38f).coerceAtLeast(10f)
        } else {
            bot.nitroEnergy = (bot.nitroEnergy + 9f * safeDt).coerceAtMost(100f)
        }

        val targetSpeed = ((22.5f + bot.aiSkill * 6.5f) * (1f + adaptiveBoost) * (if (wantsBoost) 1.24f else 1f))
            .coerceIn(14f, 34f)
        bot.speedMs += (targetSpeed - bot.speedMs) * (3.2f * safeDt).coerceAtMost(1f)

        // Hug inside apex on curves
        val desiredLane = (-curvature * 0.65f + bot.aiTargetLane * 0.45f).coerceIn(-0.80f, 0.80f)
        bot.lateralOffset += (desiredLane - bot.lateralOffset) * (2.6f * safeDt).coerceAtMost(1f)
        bot.leanAngle = (-curvature * 0.7f + (desiredLane - bot.lateralOffset) * 1.2f).coerceIn(-1f, 1f)
        bot.driftSlip = abs(curvature).coerceIn(0f, 1f)
        bot.trackS += bot.speedMs * safeDt
        bot.stridePhase += bot.speedMs * 0.45f * safeDt
        bot.animState = when {
            wantsBoost -> SkaterAnimState.BOOST_TUCK
            bot.driftSlip > 0.42f -> SkaterAnimState.DRIFT_LEAN
            else -> SkaterAnimState.GLIDE
        }

        if (!bot.finished && bot.trackS >= totalDistance) {
            bot.finished = true
            bot.finishTimeMs = raceElapsedMs
        }
    }

    companion object {
        fun createAiBots(count: Int, track: TrackId): List<RacerBody> {
            val names = listOf("VortexAI", "GlacierBot", "FrostNova", "BladeRush", "CryoDrift", "AuroraX", "PolarAce")
            val colors = listOf("#FF9F2E", "#2EE8A5", "#FF5468", "#A78BFA", "#FACC15", "#FB7185", "#38BDF8")
            return (0 until count.coerceAtMost(7)).map { i ->
                val lane = ((i % 3) - 1) * 0.45f
                RacerBody(
                    id = "ai_bot_$i",
                    displayName = names[i % names.size],
                    colorHex = colors[i % colors.size],
                    isLocal = false,
                    isAiBot = true,
                    trackS = 4f + (i % 4) * 2.5f,
                    lateralOffset = lane,
                    speedMs = 15f + (i % 3) * 1.4f,
                    aiSkill = (0.78f + (i * 0.045f) * track.baseDifficulty).coerceIn(0.75f, 1.04f),
                    aiTargetLane = lane,
                    aiBoostCooldown = 1.8f + i * 0.7f,
                )
            }
        }

        fun distanceGapLabel(deltaMeters: Float): String {
            val rounded = deltaMeters.toInt()
            return when {
                rounded > 0 -> "+${rounded}m"
                rounded < 0 -> "${rounded}m"
                else -> "EVEN"
            }
        }

        fun formatTime(ms: Long): String {
            val totalSec = (ms / 1000).coerceAtLeast(0)
            val m = totalSec / 60
            val s = totalSec % 60
            val tenths = (ms % 1000) / 100
            return String.format("%d:%02d.%d", m, s, tenths)
        }

        fun safeAngleDeg(driftSlip: Float): Int = (driftSlip * 45f).toInt().coerceIn(0, 45)

        fun computeOptimalSensitivity(
            samples: List<Pair<Float, Long>>, // (deltaPx, timestampMs)
            screenWidthPx: Float,
            density: Float,
        ): Pair<Int, Int> {
            if (samples.isEmpty()) return 70 to 75
            val totalDistDp = samples.sumOf { abs(it.first).toDouble() }.toFloat() / density.coerceAtLeast(1f)
            val spanMs = ((samples.last().second - samples.first().second).coerceAtLeast(400L))
            val dpPerSec = totalDistDp / (spanMs / 1000f)
            val widthDp = screenWidthPx / density.coerceAtLeast(1f)
            // Fast thumb swipers get slightly crisper controlled camera, slower swipers get higher assist multiplier
            val screenFactor = (412f / widthDp.coerceIn(320f, 900f))
            val camSens = when {
                dpPerSec > 700f -> (58f * screenFactor + 6f)
                dpPerSec > 420f -> (72f * screenFactor)
                else -> (86f * screenFactor)
            }.toInt().coerceIn(35, 96)

            val joySens = when {
                dpPerSec > 650f -> (68f + (screenFactor - 1f) * 14f)
                dpPerSec > 380f -> (78f + (screenFactor - 1f) * 10f)
                else -> (88f + (screenFactor - 1f) * 6f)
            }.toInt().coerceIn(45, 98)
            return camSens to joySens
        }
    }
}
