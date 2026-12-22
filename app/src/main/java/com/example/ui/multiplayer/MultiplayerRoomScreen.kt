package com.example.ui.multiplayer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ConnectionHealth
import com.example.data.RaceRoom
import com.example.data.RoomPlayer
import com.example.data.RoomStatus
import com.example.data.TrackId
import com.example.game.parseHexColor
import com.example.ui.settings.SectionCard
import com.example.ui.theme.ArcticBorder
import com.example.ui.theme.ArcticDeep
import com.example.ui.theme.ArcticVoid
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.GoldRank
import com.example.ui.theme.HazardCoral
import com.example.ui.theme.NitroAmber

/**
 * Section 15 & 18: 8-Player Private Multiplayer Room Lobby State Machine.
 * Backed by real-time Firestore snapshot listeners with disconnect detection & auto-reconnect.
 */
@Composable
fun MultiplayerRoomScreen(
    currentUserId: String,
    activeRoom: RaceRoom?,
    roomPlayers: List<RoomPlayer>,
    selectedTrack: TrackId,
    selectedLaps: Int,
    connectionHealth: ConnectionHealth,
    isBusy: Boolean,
    errorMessage: String?,
    onSelectSoloTrack: (TrackId) -> Unit,
    onSelectSoloLaps: (Int) -> Unit,
    onCreateRoom: (TrackId, Int, Boolean) -> Unit,
    onJoinRoom: (String) -> Unit,
    onLeaveRoom: () -> Unit,
    onToggleReady: (Boolean) -> Unit,
    onHostUpdateRoom: (TrackId, Int, Boolean) -> Unit,
    onKickPlayer: (String) -> Unit,
    onStartRace: () -> Unit,
    onJumpToRace: () -> Unit,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var joinCode by remember { mutableStateOf("") }
    var createFillBots by remember { mutableStateOf(true) }
    var createLaps by remember(selectedLaps) { mutableIntStateOf(selectedLaps) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ArcticVoid),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (errorMessage != null) {
            item {
                Surface(
                    color = HazardCoral.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, HazardCoral, RoundedCornerShape(10.dp)),
                ) {
                    Text(errorMessage, color = HazardCoral, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                }
            }
        }

        if (activeRoom == null) {
            // --- No Active Room: Track Selection + Create / Join ---
            item {
                SectionCard(title = "SELECT RACE TRACK", accent = GlacierCyan) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TrackId.entries.forEach { track ->
                            val selected = selectedTrack == track
                            Surface(
                                onClick = { onSelectSoloTrack(track) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                                    .border(if (selected) 2.dp else 1.dp, if (selected) GlacierCyan else ArcticBorder, RoundedCornerShape(14.dp))
                                    .testTag("track_card_${track.name.lowercase()}"),
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    TrackArtBackdrop(track = track, modifier = Modifier.fillMaxSize())
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Brush.horizontalGradient(listOf(ArcticVoid.copy(alpha = 0.88f), Color.Transparent)))
                                    )
                                    Column(
                                        modifier = Modifier.align(Alignment.CenterStart).padding(14.dp),
                                    ) {
                                        Text(track.title.uppercase(), style = MaterialTheme.typography.titleLarge, color = if (selected) GlacierCyan else Color.White)
                                        Text(track.subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                                        Spacer(Modifier.height(4.dp))
                                        Text("${track.lapLengthMeters.toInt()}m / lap", style = MaterialTheme.typography.labelSmall, color = NitroAmber)
                                    }
                                    if (selected) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "Selected track",
                                            tint = GlacierCyan,
                                            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(24.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(title = "PRIVATE MULTIPLAYER ROOM (UP TO 8)", accent = NitroAmber) {
                    Text("RACE DISTANCE (LAPS)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        (1..5).forEach { lap ->
                            FilterChip(
                                selected = createLaps == lap,
                                onClick = {
                                    createLaps = lap
                                    onSelectSoloLaps(lap)
                                },
                                label = { Text("$lap", style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NitroAmber, selectedLabelColor = ArcticVoid),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.SmartToy, contentDescription = null, tint = AuroraEmerald, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Fill empty slots with Adaptive AI Bots", style = MaterialTheme.typography.bodySmall, color = Color.White)
                        }
                        Switch(
                            checked = createFillBots,
                            onCheckedChange = { createFillBots = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = ArcticVoid, checkedTrackColor = AuroraEmerald),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onCreateRoom(selectedTrack, createLaps, createFillBots) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = GlacierCyan, contentColor = ArcticVoid),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_room_button"),
                    ) {
                        if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = ArcticVoid, strokeWidth = 2.dp)
                        else {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("CREATE PRIVATE ROOM", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = joinCode,
                            onValueChange = { if (it.length <= 6) joinCode = it.uppercase() },
                            label = { Text("6-Char Room Code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("join_room_code_input"),
                        )
                        Button(
                            onClick = { onJoinRoom(joinCode) },
                            enabled = !isBusy && joinCode.length == 6,
                            colors = ButtonDefaults.buttonColors(containerColor = NitroAmber, contentColor = ArcticVoid),
                            modifier = Modifier.height(54.dp).testTag("join_room_button"),
                        ) {
                            Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("JOIN", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        } else {
            // --- Active Private Room Lobby ---
            val isHost = activeRoom.ownerId == currentUserId
            val myPlayer = roomPlayers.firstOrNull { it.userId == currentUserId }
            val myReady = myPlayer?.ready ?: false
            val allOthersReady = roomPlayers.filter { it.userId != activeRoom.ownerId }.all { it.ready }
            val nowMs = System.currentTimeMillis()

            item {
                SectionCard(title = "ROOM CODE • ${activeRoom.statusEnum.name}", accent = GlacierCyan) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                activeRoom.roomCode,
                                style = MaterialTheme.typography.displayLarge.copy(color = GlacierCyan),
                                modifier = Modifier.testTag("active_room_code_text"),
                            )
                            Text(
                                "${roomPlayers.size}/8 Players • ${activeRoom.trackEnum.title} • ${activeRoom.laps} Laps",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            color = when (connectionHealth) {
                                ConnectionHealth.ONLINE -> AuroraEmerald.copy(alpha = 0.18f)
                                else -> HazardCoral.copy(alpha = 0.22f)
                            },
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier.size(7.dp).clip(CircleShape)
                                        .background(if (connectionHealth == ConnectionHealth.ONLINE) AuroraEmerald else HazardCoral)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(connectionHealth.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Room Code", activeRoom.roomCode))
                                Toast.makeText(context, "Copied code ${activeRoom.roomCode}", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("copy_room_code_button"),
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("COPY CODE", style = MaterialTheme.typography.labelSmall)
                        }
                        Button(
                            onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join my ICE SKATING RUSH 3D private room! Code: ${activeRoom.roomCode} (${activeRoom.trackEnum.title}, ${activeRoom.laps} laps) - sanjay v"
                                    )
                                }
                                context.startActivity(Intent.createChooser(share, "Invite Friends"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GlacierCyan, contentColor = ArcticVoid),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("invite_friends_button"),
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("INVITE", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (connectionHealth != ConnectionHealth.ONLINE) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = onReconnect, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("RE-SYNC CONNECTION", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Host Controls
            if (isHost && activeRoom.statusEnum == RoomStatus.LOBBY) {
                item {
                    SectionCard(title = "HOST CONTROLS", accent = NitroAmber) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            TrackId.entries.forEach { t ->
                                FilterChip(
                                    selected = activeRoom.trackEnum == t,
                                    onClick = { onHostUpdateRoom(t, activeRoom.laps.toInt(), activeRoom.fillWithAiBots) },
                                    label = { Text(t.title.substringBefore(" "), style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GlacierCyan, selectedLabelColor = ArcticVoid),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            (1..5).forEach { lap ->
                                FilterChip(
                                    selected = activeRoom.laps.toInt() == lap,
                                    onClick = { onHostUpdateRoom(activeRoom.trackEnum, lap, activeRoom.fillWithAiBots) },
                                    label = { Text("${lap}L", style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NitroAmber, selectedLabelColor = ArcticVoid),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Fill with Adaptive AI Bots (${(8 - roomPlayers.size).coerceAtLeast(0)} slots)", style = MaterialTheme.typography.bodySmall, color = Color.White)
                            Switch(
                                checked = activeRoom.fillWithAiBots,
                                onCheckedChange = { onHostUpdateRoom(activeRoom.trackEnum, activeRoom.laps.toInt(), it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = ArcticVoid, checkedTrackColor = AuroraEmerald),
                            )
                        }
                    }
                }
            }

            // Player Roster (Ready/Unready + Kick + Heartbeat Health)
            item {
                SectionCard(title = "LOBBY ROSTER (${roomPlayers.size}/8)", accent = AuroraEmerald) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        roomPlayers.sortedByDescending { it.userId == activeRoom.ownerId }.forEach { player ->
                            val health = player.effectiveConnection(nowMs)
                            val playerIsOwner = player.userId == activeRoom.ownerId
                            Surface(
                                color = ArcticDeep,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().border(1.dp, ArcticBorder, RoundedCornerShape(10.dp)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier.size(14.dp).clip(CircleShape)
                                                .background(parseHexColor(player.skaterColor, GlacierCyan))
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                "${player.displayName}${if (playerIsOwner) " (HOST)" else ""}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (playerIsOwner) GoldRank else Color.White,
                                            )
                                            Text(
                                                "${health.label} • ${player.progressMeters.toInt()}m",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (health == ConnectionHealth.ONLINE) AuroraEmerald else HazardCoral,
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Surface(
                                            color = if (player.ready || playerIsOwner) AuroraEmerald.copy(alpha = 0.2f) else ArcticVoid,
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                if (player.ready || playerIsOwner) "READY" else "WAIT",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (player.ready || playerIsOwner) AuroraEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                        if (isHost && !playerIsOwner) {
                                            IconButton(onClick = { onKickPlayer(player.userId) }) {
                                                Icon(Icons.Default.PersonRemove, contentDescription = "Kick ${player.displayName}", tint = HazardCoral, modifier = Modifier.size(20.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (activeRoom.fillWithAiBots && roomPlayers.size < 8) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                Icon(Icons.Default.Groups, contentDescription = null, tint = GlacierCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "+${8 - roomPlayers.size} Adaptive AI Rival Bots ready to race",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlacierCyan,
                                )
                            }
                        }
                    }
                }
            }

            // Room Action Buttons
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (activeRoom.statusEnum == RoomStatus.RACING) {
                        Button(
                            onClick = onJumpToRace,
                            colors = ButtonDefaults.buttonColors(containerColor = AuroraEmerald, contentColor = ArcticVoid),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("enter_live_race_button"),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("ENTER LIVE RACE", style = MaterialTheme.typography.labelLarge)
                        }
                    } else if (isHost) {
                        Button(
                            onClick = onStartRace,
                            enabled = allOthersReady && !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = NitroAmber, contentColor = ArcticVoid),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("host_start_race_button"),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (allOthersReady) "START RACE NOW" else "WAITING FOR PLAYERS...", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Button(
                            onClick = { onToggleReady(!myReady) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (myReady) ArcticDeep else AuroraEmerald,
                                contentColor = if (myReady) Color.White else ArcticVoid,
                            ),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("toggle_ready_button"),
                        ) {
                            Text(if (myReady) "SET UNREADY" else "I'M READY", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    OutlinedButton(
                        onClick = onLeaveRoom,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("leave_room_button"),
                    ) {
                        Icon(Icons.Default.ExitToApp, contentDescription = null, tint = HazardCoral, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("LEAVE ROOM", color = HazardCoral, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackArtBackdrop(track: TrackId, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bg = when (track) {
            TrackId.GLACIER -> listOf(Color(0xFF061627), Color(0xFF0E3F66), Color(0xFF19688E))
            TrackId.AURORA -> listOf(Color(0xFF041317), Color(0xFF0A3A3A), Color(0xFF115E59))
            TrackId.FROSTPEAK -> listOf(Color(0xFF0E1326), Color(0xFF23325B), Color(0xFF425982))
        }
        drawRect(Brush.linearGradient(bg, start = Offset(0f, 0f), end = Offset(w, h)))

        // Stylized mountain peaks / stadium arches
        val peaks = Path().apply {
            moveTo(w * 0.35f, h)
            lineTo(w * 0.56f, h * 0.28f)
            lineTo(w * 0.72f, h * 0.70f)
            lineTo(w * 0.85f, h * 0.16f)
            lineTo(w, h * 0.62f)
            lineTo(w, h)
            close()
        }
        drawPath(
            peaks,
            color = when (track) {
                TrackId.GLACIER -> GlacierCyan.copy(alpha = 0.24f)
                TrackId.AURORA -> AuroraEmerald.copy(alpha = 0.28f)
                TrackId.FROSTPEAK -> NitroAmber.copy(alpha = 0.20f)
            },
        )

        // Glowing racing curve ribbon
        val curve = Path().apply {
            moveTo(w * 0.42f, h)
            cubicTo(w * 0.68f, h * 0.62f, w * 0.55f, h * 0.38f, w, h * 0.28f)
        }
        drawPath(
            curve,
            color = if (track == TrackId.AURORA) AuroraEmerald else GlacierCyan,
            style = Stroke(width = 7f),
        )
        drawPath(
            curve,
            color = Color.White.copy(alpha = 0.65f),
            style = Stroke(width = 2f),
        )

        // Accent gate ring
        drawCircle(
            color = NitroAmber.copy(alpha = 0.55f),
            radius = h * 0.24f,
            center = Offset(w * 0.82f, h * 0.52f),
            style = Stroke(width = 3f),
        )
    }
}

