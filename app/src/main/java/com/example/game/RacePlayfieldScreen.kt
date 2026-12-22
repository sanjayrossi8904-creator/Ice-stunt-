package com.example.game

import android.annotation.SuppressLint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.ConnectionHealth
import com.example.data.GraphicsPreset
import com.example.data.HudControlId
import com.example.data.HudSlotConfig
import com.example.data.LeaderboardEntry
import com.example.data.PlayerSettings
import com.example.data.RaceRoom
import com.example.data.RoomPlayer
import com.example.data.TrackId
import com.example.ui.theme.ArcticBorder
import com.example.ui.theme.ArcticDeep
import com.example.ui.theme.ArcticVoid
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.GoldRank
import com.example.ui.theme.HazardCoral
import com.example.ui.theme.NitroAmber
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Full-bleed live 3D skating race viewport with:
 *  - Simultaneous multi-touch Free Fire-style controls (Joystick + Jump + Down + Front + Fast)
 *  - Live drag camera orbiting on open ice area
 *  - 30/60 FPS frame pacing & Dynamic Auto-Graphics Advisor (monitors first 10 seconds!)
 *  - Interactive Free Fire-Style HUD Editor overlay trigger
 *  - Live 1st-8th leaderboard & distance gap markers
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun RacePlayfieldScreen(
    currentUserId: String,
    settings: PlayerSettings,
    activeHudSlot: HudSlotConfig,
    selectedTrack: TrackId,
    totalLaps: Int,
    activeRoom: RaceRoom?,
    roomPlayers: List<RoomPlayer>,
    connectionHealth: ConnectionHealth,
    isHudEditing: Boolean,
    onToggleHudEditor: (Boolean) -> Unit,
    onUpdateHudSlotLive: (HudSlotConfig) -> Unit,
    onSaveHudSlot: (HudSlotConfig) -> Unit,
    onRestoreDefaultHud: () -> Unit,
    onSwitchHudSlot: (Int) -> Unit,
    onApplyRecommendedGraphics: (GraphicsPreset) -> Unit,
    onPushTelemetry: (progressMeters: Float, lap: Int, speedKmh: Float, finished: Boolean, finishMs: Long) -> Unit,
    onRequestReconnect: () -> Unit,
    onFpsMeasured: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val engine = remember { SkatingPhysicsEngine() }
    var raceStarted by remember(selectedTrack, activeRoom?.roomCode) { mutableStateOf(true) }
    var raceElapsedMs by remember(selectedTrack, activeRoom?.roomCode) { mutableLongStateOf(0L) }
    var frameTick by remember { mutableIntStateOf(0) }
    var measuredFps by remember { mutableIntStateOf(settings.fpsCap) }
    var advisorDismissed by remember(settings.graphicsPreset) { mutableStateOf(false) }
    var showGraphicsAdvisor by remember(settings.graphicsPreset) { mutableStateOf(false) }
    var advisorSuggestedPreset by remember { mutableStateOf(GraphicsPreset.MEDIUM) }

    val localRacer = remember(selectedTrack, activeRoom?.roomCode) {
        RacerBody(
            id = "local_player",
            displayName = settings.displayName,
            colorHex = settings.skaterColorHex,
            isLocal = true,
            isAiBot = false,
            speedMs = 13f,
        )
    }
    LaunchedEffect(settings.displayName, settings.skaterColorHex) {
        localRacer.displayName = settings.displayName
        localRacer.colorHex = settings.skaterColorHex
    }

    val fillBots = activeRoom?.fillWithAiBots ?: true
    val neededBots = if (fillBots) (8 - maxOf(1, roomPlayers.size)).coerceIn(0, 7) else 0
    val aiBots = remember(selectedTrack, neededBots, activeRoom?.roomCode) {
        SkatingPhysicsEngine.createAiBots(neededBots, selectedTrack)
    }

    // Remote racers synced from Firestore room
    val remoteRacers = remember(roomPlayers, currentUserId) {
        roomPlayers
            .filter { it.userId.isNotBlank() && it.userId != currentUserId }
            .map { rp ->
                RacerBody(
                    id = rp.userId,
                    displayName = rp.displayName,
                    colorHex = rp.skaterColor,
                    isLocal = false,
                    isAiBot = false,
                    trackS = rp.progressMeters.toFloat(),
                    lateralOffset = ((rp.userId.hashCode() % 5) - 2) * 0.30f,
                    speedMs = (rp.speedKmh / 3.6).toFloat(),
                    finished = rp.finished,
                    finishTimeMs = rp.finishTimeMs,
                )
            }
    }

    val particles = remember {
        mutableStateListOf<SnowParticle>().apply {
            repeat(55) {
                add(
                    SnowParticle(
                        x = Random.nextFloat(),
                        y = Random.nextFloat(),
                        z = 0.4f + Random.nextFloat() * 1.9f,
                        speed = 0.28f + Random.nextFloat() * 0.65f,
                        size = 1.6f + Random.nextFloat() * 3.0f,
                        isSpark = false,
                    )
                )
            }
        }
    }

    // Live multi-touch input states (updated synchronously from pointerInput)
    var joyX by remember { mutableFloatStateOf(0f) }
    var joyY by remember { mutableFloatStateOf(0f) }
    var sprintHeld by remember { mutableStateOf(false) }
    var boostHeld by remember { mutableStateOf(false) }
    var slideHeld by remember { mutableStateOf(false) }
    var jumpQueued by remember { mutableStateOf(false) }
    var camDeltaX by remember { mutableFloatStateOf(0f) }
    var camDeltaY by remember { mutableFloatStateOf(0f) }

    // Frame loop honoring FPS cap (30 / 60 FPS lock) + Dynamic Auto-Graphics Advisor
    LaunchedEffect(selectedTrack, settings.fpsCap, isHudEditing, raceStarted) {
        var lastFrameNs = 0L
        var lastTelemetryMs = 0L
        var fpsWindowStartNs = 0L
        var fpsCount = 0
        var lowFpsSeconds = 0
        var raceMonitorSec = 0f

        while (true) {
            withFrameNanos { nowNs ->
                if (lastFrameNs == 0L) {
                    lastFrameNs = nowNs
                    fpsWindowStartNs = nowNs
                    return@withFrameNanos
                }
                val minFrameIntervalNs = if (settings.fpsCap == 30) 31_000_000L else 14_000_000L
                val elapsedNs = nowNs - lastFrameNs
                if (elapsedNs < minFrameIntervalNs) return@withFrameNanos

                val dt = (elapsedNs / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastFrameNs = nowNs

                if (raceStarted && !isHudEditing) {
                    raceElapsedMs += (dt * 1000f).toLong()
                    engine.stepPlayer(
                        body = localRacer,
                        input = MultiTouchInput(
                            joyX = joyX,
                            joyY = joyY,
                            sprintHeld = sprintHeld,
                            boostHeld = boostHeld,
                            slideHeld = slideHeld,
                            jumpQueued = jumpQueued,
                            cameraOrbitDeltaX = camDeltaX,
                            cameraOrbitDeltaY = camDeltaY,
                        ),
                        settings = settings,
                        track = selectedTrack,
                        totalLaps = totalLaps,
                        raceElapsedMs = raceElapsedMs,
                        dt = dt,
                    )
                    jumpQueued = false
                    camDeltaX = 0f
                    camDeltaY = 0f

                    aiBots.forEach { bot ->
                        engine.stepAiBot(bot, localRacer.trackS, selectedTrack, totalLaps, raceElapsedMs, dt)
                    }

                    // Update particles
                    for (i in particles.indices) {
                        val p = particles[i]
                        p.y += p.speed * dt * (0.6f + localRacer.speedMs / 25f)
                        p.x += (localRacer.leanAngle * -0.18f + (if (p.isSpark) (Random.nextFloat() - 0.5f) * 0.4f else 0f)) * dt
                        if (p.y > 1.02f || p.x < -0.05f || p.x > 1.05f) {
                            p.y = if (p.isSpark) 0.82f else -0.04f
                            p.x = if (p.isSpark) 0.48f + (Random.nextFloat() - 0.5f) * 0.14f else Random.nextFloat()
                        }
                    }

                    // Periodic multiplayer room sync (~1.2s interval)
                    if (activeRoom != null && (raceElapsedMs - lastTelemetryMs) > 1200L) {
                        lastTelemetryMs = raceElapsedMs
                        onPushTelemetry(
                            localRacer.trackS,
                            localRacer.currentLap(selectedTrack.lapLengthMeters, totalLaps),
                            localRacer.speedKmh,
                            localRacer.finished,
                            localRacer.finishTimeMs,
                        )
                    }

                    // FPS monitor & Dynamic Auto-Graphics Advisor (first 10 seconds of race)
                    fpsCount++
                    raceMonitorSec += dt
                    if (nowNs - fpsWindowStartNs >= 1_000_000_000L) {
                        measuredFps = fpsCount.coerceAtMost(settings.fpsCap)
                        onFpsMeasured(measuredFps)
                        fpsCount = 0
                        fpsWindowStartNs = nowNs
                        if (raceMonitorSec <= 10.5f && measuredFps < 28 && settings.graphicsPreset != GraphicsPreset.LOW) {
                            lowFpsSeconds++
                            if (lowFpsSeconds >= 2 && !advisorDismissed) {
                                advisorSuggestedPreset = if (settings.graphicsPreset == GraphicsPreset.HIGH) GraphicsPreset.MEDIUM else GraphicsPreset.LOW
                                showGraphicsAdvisor = true
                            }
                        }
                    }
                }
                frameTick++
            }
        }
    }

    // Build live sorted leaderboard (1st-8th)
    val leaderboard = remember(frameTick / 4, localRacer.trackS, aiBots.size, remoteRacers.size) {
        buildList {
            add(
                LeaderboardEntry(
                    id = localRacer.id,
                    displayName = localRacer.displayName,
                    skaterColorHex = localRacer.colorHex,
                    progressMeters = localRacer.trackS,
                    currentLap = localRacer.currentLap(selectedTrack.lapLengthMeters, totalLaps),
                    speedKmh = localRacer.speedKmh,
                    isLocalPlayer = true,
                    isAiBot = false,
                    finished = localRacer.finished,
                    connectionHealth = connectionHealth,
                )
            )
            remoteRacers.forEach { r ->
                add(
                    LeaderboardEntry(
                        id = r.id,
                        displayName = r.displayName,
                        skaterColorHex = r.colorHex,
                        progressMeters = r.trackS,
                        currentLap = r.currentLap(selectedTrack.lapLengthMeters, totalLaps),
                        speedKmh = r.speedKmh,
                        isLocalPlayer = false,
                        isAiBot = false,
                        finished = r.finished,
                    )
                )
            }
            aiBots.forEach { b ->
                add(
                    LeaderboardEntry(
                        id = b.id,
                        displayName = b.displayName,
                        skaterColorHex = b.colorHex,
                        progressMeters = b.trackS,
                        currentLap = b.currentLap(selectedTrack.lapLengthMeters, totalLaps),
                        speedKmh = b.speedKmh,
                        isLocalPlayer = false,
                        isAiBot = true,
                        finished = b.finished,
                    )
                )
            }
        }.sortedByDescending { it.progressMeters }.take(8)
    }
    val localRank = (leaderboard.indexOfFirst { it.isLocalPlayer } + 1).coerceAtLeast(1)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ArcticVoid)
            .pointerInput(isHudEditing) {
                if (isHudEditing) return@pointerInput
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { change ->
                            val d = change.positionChange()
                            if (change.pressed && !change.isConsumed && (d.x != 0f || d.y != 0f)) {
                                camDeltaX += d.x
                                camDeltaY += d.y
                            }
                        }
                    }
                }
            }
    ) {
        val boxW = constraints.maxWidth.toFloat()
        val boxH = constraints.maxHeight.toFloat()
        val density = LocalDensity.current

        // Force Compose read of frameTick so Canvas updates cleanly at locked FPS
        val _tick = frameTick
        IceTrackCanvas3D(
            track = selectedTrack,
            graphicsPreset = settings.graphicsPreset,
            localRacer = localRacer,
            rivals = remoteRacers + aiBots,
            camera = engine.camera,
            engine = engine,
            particles = particles,
            modifier = Modifier.fillMaxSize(),
        )

        // --- Compact Esports Telemetry HUD (Top Left) ---
        if (!isHudEditing) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    HudPill(
                        label = "${ordinal(localRank)}/${leaderboard.size}",
                        accent = if (localRank == 1) GoldRank else GlacierCyan,
                        testTag = "hud_rank_pill",
                    )
                    HudPill(
                        label = "LAP ${localRacer.currentLap(selectedTrack.lapLengthMeters, totalLaps)}/$totalLaps",
                        accent = Color.White,
                    )
                    HudPill(
                        label = "$measuredFps FPS • ${settings.graphicsPreset.label.uppercase()}",
                        accent = if (measuredFps >= 45) AuroraEmerald else NitroAmber,
                        testTag = "hud_fps_pill",
                    )
                }

                // Speed & Nitro Meter
                Surface(
                    color = ArcticVoid.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.border(1.dp, ArcticBorder.copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).width(142.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text(
                                text = "${localRacer.speedKmh.roundToInt()}",
                                style = MaterialTheme.typography.headlineMedium.copy(color = GlacierCyan),
                            )
                            Text(
                                text = "KM/H • ${SkatingPhysicsEngine.safeAngleDeg(localRacer.driftSlip)}°",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        LinearProgressIndicator(
                            progress = { (localRacer.nitroEnergy / 100f).coerceIn(0f, 1f) },
                            color = NitroAmber,
                            trackColor = ArcticDeep,
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                        )
                        if (engine.driftAssistTriggered) {
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = AuroraEmerald, modifier = Modifier.size(11.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("DRIFT ASSIST", style = MaterialTheme.typography.labelSmall, color = AuroraEmerald)
                            }
                        }
                    }
                }
            }

            // --- Live Leaderboard Strip + Quick Actions (Top Right) ---
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = { onToggleHudEditor(true) },
                        color = ArcticVoid.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(1.dp, GlacierCyan.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                            .testTag("open_hud_editor_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.DashboardCustomize, contentDescription = "Edit HUD", tint = GlacierCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("HUD", style = MaterialTheme.typography.labelSmall, color = GlacierCyan)
                        }
                    }
                    Surface(
                        onClick = {
                            localRacer.trackS = 0f
                            localRacer.speedMs = 13f
                            localRacer.lateralOffset = 0f
                            localRacer.finished = false
                            raceElapsedMs = 0L
                            aiBots.forEachIndexed { idx, bot ->
                                bot.trackS = 4f + idx * 1.5f
                                bot.finished = false
                            }
                        },
                        color = ArcticVoid.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(1.dp, ArcticBorder, RoundedCornerShape(10.dp))
                            .testTag("restart_race_button"),
                    ) {
                        Box(modifier = Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Refresh, contentDescription = "Restart Race", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Compact Live Leaderboard (top 4 visible + player)
                Surface(
                    color = ArcticVoid.copy(alpha = 0.70f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.border(0.8.dp, ArcticBorder.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp).width(140.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        leaderboard.take(4).forEachIndexed { idx, entry ->
                            val gap = entry.progressMeters - localRacer.trackS
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${idx + 1}. ${entry.displayName.take(8)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (entry.isLocalPlayer) GlacierCyan else Color.White.copy(alpha = 0.88f),
                                        fontWeight = if (entry.isLocalPlayer) FontWeight.Bold else FontWeight.Normal,
                                    ),
                                    maxLines = 1,
                                )
                                Text(
                                    text = if (entry.isLocalPlayer) "YOU" else SkatingPhysicsEngine.distanceGapLabel(gap),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (entry.isLocalPlayer) AuroraEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // Disconnect / Auto-reconnect Banner
            if (connectionHealth != ConnectionHealth.ONLINE) {
                Surface(
                    color = HazardCoral.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 64.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.WifiOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(connectionHealth.label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                        Spacer(Modifier.width(6.dp))
                        TextButton(onClick = onRequestReconnect) {
                            Text("RECONNECT", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // --- Free Fire-Style Multi-Touch Gameplay Controls (Bound LIVE to Active Slot & Sensitivity) ---
            val baseBtnScale = (settings.buttonSizePercent / 60f).coerceIn(0.65f, 1.5f)

            // Virtual Joystick
            val joyCfg = activeHudSlot.joystick
            val joyVisualDp = (98f * joyCfg.scale * baseBtnScale.coerceAtMost(1.25f)).coerceIn(56f, 148.dp.value).dp
            val joyVisualPx = with(density) { joyVisualDp.toPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (joyCfg.x * boxW - joyVisualPx * 0.5f).roundToInt(),
                            (joyCfg.y * boxH - joyVisualPx * 0.5f).roundToInt(),
                        )
                    }
                    .size(joyVisualDp)
                    .alpha(joyCfg.alpha)
                    .pointerInput(settings.joystickSensitivity) {
                        awaitEachGesture {
                            while (true) {
                                val event = awaitPointerEvent()
                                val active = event.changes.firstOrNull { it.pressed }
                                if (active != null) {
                                    active.consume()
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val maxR = (size.width * 0.40f).coerceAtLeast(12f)
                                    val dx = active.position.x - center.x
                                    val dy = active.position.y - center.y
                                    val dist = hypot(dx, dy)
                                    val clamped = if (dist > maxR) maxR / dist else 1f
                                    joyX = (dx * clamped) / maxR
                                    joyY = (dy * clamped) / maxR
                                } else {
                                    joyX = 0f
                                    joyY = 0f
                                }
                            }
                        }
                    }
                    .testTag("hud_virtual_joystick"),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val r = size.minDimension * 0.46f
                    drawCircle(ArcticVoid.copy(alpha = 0.52f), radius = r, center = c)
                    drawCircle(GlacierCyan.copy(alpha = 0.72f), radius = r, center = c, style = Stroke(width = 3f))
                    val thumb = Offset(c.x + joyX * r * 0.65f, c.y + joyY * r * 0.65f)
                    drawCircle(GlacierCyan.copy(alpha = 0.85f), radius = r * 0.34f, center = thumb)
                    drawCircle(Color.White.copy(alpha = 0.9f), radius = r * 0.14f, center = thumb)
                }
            }

            // Action Buttons (Jump, Down/Slide, Front/Boost, Fast/Sprint)
            ActionHudButton(
                id = HudControlId.JUMP,
                cfg = activeHudSlot.jump,
                baseBtnScale = baseBtnScale,
                boxW = boxW,
                boxH = boxH,
                accent = GlacierCyan,
                icon = Icons.Default.ArrowUpward,
                onPressChange = { pressed -> if (pressed) jumpQueued = true },
            )
            ActionHudButton(
                id = HudControlId.DOWN,
                cfg = activeHudSlot.down,
                baseBtnScale = baseBtnScale,
                boxW = boxW,
                boxH = boxH,
                accent = Color(0xFF93C5FD),
                icon = Icons.Default.ArrowDownward,
                onPressChange = { slideHeld = it },
            )
            ActionHudButton(
                id = HudControlId.FRONT,
                cfg = activeHudSlot.front,
                baseBtnScale = baseBtnScale,
                boxW = boxW,
                boxH = boxH,
                accent = NitroAmber,
                icon = Icons.Default.Bolt,
                onPressChange = { boostHeld = it },
            )
            ActionHudButton(
                id = HudControlId.FAST,
                cfg = activeHudSlot.fast,
                baseBtnScale = baseBtnScale,
                boxW = boxW,
                boxH = boxH,
                accent = AuroraEmerald,
                icon = Icons.Default.FastForward,
                onPressChange = { sprintHeld = it },
            )

            // Finish Line Podium Card
            if (localRacer.finished) {
                Surface(
                    color = ArcticVoid.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .border(2.dp, GoldRank, RoundedCornerShape(18.dp))
                        .padding(horizontal = 24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("FINISH • ${ordinal(localRank)} PLACE", style = MaterialTheme.typography.headlineMedium, color = GoldRank)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "TIME ${SkatingPhysicsEngine.formatTime(localRacer.finishTimeMs)}  •  ${selectedTrack.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = GlacierCyan,
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                localRacer.trackS = 0f
                                localRacer.speedMs = 13f
                                localRacer.finished = false
                                raceElapsedMs = 0L
                                aiBots.forEachIndexed { idx, bot ->
                                    bot.trackS = 4f + idx * 1.5f
                                    bot.finished = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GlacierCyan, contentColor = ArcticVoid),
                            modifier = Modifier.testTag("race_again_button"),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("RACE AGAIN", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Dynamic Auto-Graphics Advisor (Section 18 — non-intrusive popup if FPS drops < 30 in first 10s)
            if (showGraphicsAdvisor) {
                Surface(
                    color = ArcticDeep.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .border(1.5.dp, NitroAmber, RoundedCornerShape(14.dp))
                        .testTag("graphics_advisor_popup"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AUTO-GRAPHICS ADVISOR", style = MaterialTheme.typography.labelLarge, color = NitroAmber)
                            Text(
                                "FPS dropped to $measuredFps. Switch to ${advisorSuggestedPreset.label} for smoother skating?",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                            )
                        }
                        TextButton(onClick = {
                            advisorDismissed = true
                            showGraphicsAdvisor = false
                        }) {
                            Text("KEEP", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = {
                                onApplyRecommendedGraphics(advisorSuggestedPreset)
                                showGraphicsAdvisor = false
                                advisorDismissed = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NitroAmber, contentColor = ArcticVoid),
                        ) {
                            Text("SWITCH", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        } else {
            // --- Interactive Free Fire-Style Drag-and-Drop HUD Editor Overlay ---
            HudEditorOverlay(
                slot = activeHudSlot,
                containerWidthPx = boxW,
                containerHeightPx = boxH,
                onSlotChange = onUpdateHudSlotLive,
                onSwitchSlot = onSwitchHudSlot,
                onSave = {
                    onSaveHudSlot(activeHudSlot)
                    onToggleHudEditor(false)
                },
                onRestoreDefault = onRestoreDefaultHud,
                onCancel = { onToggleHudEditor(false) },
            )
        }
    }
}

@Composable
private fun ActionHudButton(
    id: HudControlId,
    cfg: com.example.data.HudControlTransform,
    baseBtnScale: Float,
    boxW: Float,
    boxH: Float,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onPressChange: (Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val visualDp = (62f * cfg.scale * baseBtnScale.coerceAtMost(1.35f)).coerceIn(48f, 108f).dp
    val visualPx = with(density) { visualDp.toPx() }
    var isPressed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (cfg.x * boxW - visualPx * 0.5f).roundToInt(),
                    (cfg.y * boxH - visualPx * 0.5f).roundToInt(),
                )
            }
            .size(visualDp)
            .alpha(if (isPressed) 1f else cfg.alpha)
            .clip(CircleShape)
            .background(if (isPressed) accent.copy(alpha = 0.85f) else ArcticVoid.copy(alpha = 0.62f))
            .border(
                width = if (isPressed) 3.dp else 2.dp,
                color = accent,
                shape = CircleShape,
            )
            .pointerInput(id) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        val anyDown = event.changes.any { it.pressed }
                        if (anyDown != isPressed) {
                            isPressed = anyDown
                            onPressChange(anyDown)
                        }
                        event.changes.forEach { it.consume() }
                    }
                }
            }
            .testTag("hud_btn_${id.name.lowercase()}"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = id.label,
                tint = if (isPressed) ArcticVoid else accent,
                modifier = Modifier.size((visualDp * 0.38f).coerceIn(18.dp, 36.dp)),
            )
            Text(
                text = id.shortTag,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (isPressed) ArcticVoid else Color.White,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

@Composable
private fun HudPill(
    label: String,
    accent: Color,
    testTag: String? = null,
) {
    Surface(
        color = ArcticVoid.copy(alpha = 0.78f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

private fun ordinal(rank: Int): String = when (rank) {
    1 -> "1st"
    2 -> "2nd"
    3 -> "3rd"
    else -> "${rank}th"
}
