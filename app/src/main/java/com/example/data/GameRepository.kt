package com.example.data

import kotlin.random.Random

/**
 * Pure local private room helper generating 6-character room codes and managing
 * local lobby state with zero account or sign-in requirement.
 */
class LocalRoomManager {
    fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    fun isValidCode(raw: String): Boolean =
        raw.trim().uppercase().matches(Regex("^[A-Z0-9]{6}$"))

    fun createRoom(
        ownerId: String,
        displayName: String,
        skaterColor: String,
        trackId: TrackId,
        laps: Int,
        fillWithAiBots: Boolean,
    ): Pair<RaceRoom, List<RoomPlayer>> {
        val code = generateRoomCode()
        val now = System.currentTimeMillis()
        val owner = RoomPlayer(
            userId = ownerId,
            roomOwnerId = ownerId,
            displayName = displayName.trim().take(40).ifBlank { "sanjay v" },
            skaterColor = skaterColor,
            ready = true,
            connectionState = ConnectionHealth.ONLINE.name,
            lastHeartbeatMs = now,
        )
        val room = RaceRoom(
            roomCode = code,
            ownerId = ownerId,
            trackId = trackId.name,
            laps = laps.coerceIn(1, 5).toLong(),
            status = RoomStatus.LOBBY.name,
            fillWithAiBots = fillWithAiBots,
            memberUids = listOf(ownerId),
            maxPlayers = 8L,
        )
        return room to listOf(owner)
    }

    fun joinRoomByCode(
        rawCode: String,
        localId: String,
        displayName: String,
        skaterColor: String,
        defaultTrack: TrackId,
        defaultLaps: Int,
    ): Result<Pair<RaceRoom, List<RoomPlayer>>> {
        val code = rawCode.trim().uppercase()
        if (!isValidCode(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character room code."))
        }
        val now = System.currentTimeMillis()
        val me = RoomPlayer(
            userId = localId,
            roomOwnerId = localId,
            displayName = displayName.trim().take(40).ifBlank { "sanjay v" },
            skaterColor = skaterColor,
            ready = true,
            connectionState = ConnectionHealth.ONLINE.name,
            lastHeartbeatMs = now,
        )
        val room = RaceRoom(
            roomCode = code,
            ownerId = localId,
            trackId = defaultTrack.name,
            laps = defaultLaps.coerceIn(1, 5).toLong(),
            status = RoomStatus.LOBBY.name,
            fillWithAiBots = true,
            memberUids = listOf(localId),
            maxPlayers = 8L,
        )
        return Result.success(room to listOf(me))
    }
}
