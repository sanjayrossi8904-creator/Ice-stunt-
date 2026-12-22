package com.example.viewmodel

import androidx.lifecycle.ViewModel
import com.example.data.AppTab
import com.example.data.ConnectionHealth
import com.example.data.GraphicsPreset
import com.example.data.HudSlotConfig
import com.example.data.LocalProfileStore
import com.example.data.LocalRoomManager
import com.example.data.PlayerSettings
import com.example.data.RaceRoom
import com.example.data.RoomPlayer
import com.example.data.RoomStatus
import com.example.data.TrackId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local-first game state ViewModel — zero account or Google Sign-In required.
 * Coordinates:
 *  - Instant zero-latency LocalProfileStore persistence & immediate live apply
 *  - 3 custom Free Fire-style HUD layout slots
 *  - Local private race room lobby state machine (up to 8 racers with Adaptive AI bots)
 */
class MainGameViewModel(
    private val localStore: LocalProfileStore,
    private val roomManager: LocalRoomManager = LocalRoomManager(),
) : ViewModel() {

    val localPlayerId: String = "local_player"

    private val _selectedTab = MutableStateFlow(AppTab.RACE)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _isHudEditing = MutableStateFlow(false)
    val isHudEditing: StateFlow<Boolean> = _isHudEditing.asStateFlow()

    private val _settings = MutableStateFlow(localStore.loadSettings())
    val settings: StateFlow<PlayerSettings> = _settings.asStateFlow()

    private val _hudSlots = MutableStateFlow(localStore.loadAllHudSlots())
    val hudSlots: StateFlow<Map<Int, HudSlotConfig>> = _hudSlots.asStateFlow()

    private val _selectedTrack = MutableStateFlow(TrackId.GLACIER)
    val selectedTrack: StateFlow<TrackId> = _selectedTrack.asStateFlow()

    private val _selectedLaps = MutableStateFlow(3)
    val selectedLaps: StateFlow<Int> = _selectedLaps.asStateFlow()

    private val _measuredFps = MutableStateFlow(60)
    val measuredFps: StateFlow<Int> = _measuredFps.asStateFlow()

    private val _activeRoom = MutableStateFlow<RaceRoom?>(null)
    val activeRoom: StateFlow<RaceRoom?> = _activeRoom.asStateFlow()

    private val _roomPlayers = MutableStateFlow<List<RoomPlayer>>(emptyList())
    val roomPlayers: StateFlow<List<RoomPlayer>> = _roomPlayers.asStateFlow()

    private val _connectionHealth = MutableStateFlow(ConnectionHealth.ONLINE)
    val connectionHealth: StateFlow<ConnectionHealth> = _connectionHealth.asStateFlow()

    private val _roomBusy = MutableStateFlow(false)
    val roomBusy: StateFlow<Boolean> = _roomBusy.asStateFlow()

    private val _roomError = MutableStateFlow<String?>(null)
    val roomError: StateFlow<String?> = _roomError.asStateFlow()

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun setHudEditing(editing: Boolean) {
        _isHudEditing.value = editing
        if (editing) _selectedTab.value = AppTab.RACE
    }

    fun updateMeasuredFps(fps: Int) {
        _measuredFps.value = fps
    }

    fun updateSettingsImmediate(updated: PlayerSettings) {
        _settings.value = updated
        localStore.saveSettings(updated)
        // Keep local player name/color synced in any open lobby
        val existingRoom = _activeRoom.value
        if (existingRoom != null) {
            _roomPlayers.value = _roomPlayers.value.map { p ->
                if (p.userId == localPlayerId) {
                    p.copy(displayName = updated.displayName, skaterColor = updated.skaterColorHex)
                } else p
            }
        }
    }

    fun applyRecommendedGraphics(preset: GraphicsPreset) {
        updateSettingsImmediate(_settings.value.copy(graphicsPreset = preset))
    }

    fun updateHudSlotLive(updated: HudSlotConfig) {
        val idx = updated.slotIndex.coerceIn(1, 3)
        _hudSlots.value = _hudSlots.value.toMutableMap().apply { put(idx, updated) }
    }

    fun saveHudSlot(slot: HudSlotConfig) {
        val idx = slot.slotIndex.coerceIn(1, 3)
        localStore.saveHudSlot(slot)
        _hudSlots.value = _hudSlots.value.toMutableMap().apply { put(idx, slot) }
    }

    fun switchHudSlot(slotIndex: Int) {
        val idx = slotIndex.coerceIn(1, 3)
        updateSettingsImmediate(_settings.value.copy(activeHudSlot = idx))
    }

    fun restoreDefaultHudSlot() {
        val idx = _settings.value.activeHudSlot.coerceIn(1, 3)
        saveHudSlot(HudSlotConfig.defaultForSlot(idx))
    }

    fun selectSoloTrack(track: TrackId) {
        _selectedTrack.value = track
    }

    fun selectSoloLaps(laps: Int) {
        _selectedLaps.value = laps.coerceIn(1, 5)
    }

    // --- Instant Local Private Room State Machine ---

    fun createRoom(track: TrackId, laps: Int, fillWithAiBots: Boolean) {
        _roomError.value = null
        val s = _settings.value
        val (room, players) = roomManager.createRoom(
            ownerId = localPlayerId,
            displayName = s.displayName,
            skaterColor = s.skaterColorHex,
            trackId = track,
            laps = laps,
            fillWithAiBots = fillWithAiBots,
        )
        _selectedTrack.value = track
        _selectedLaps.value = laps
        _activeRoom.value = room
        _roomPlayers.value = players
        _connectionHealth.value = ConnectionHealth.ONLINE
    }

    fun joinRoom(rawCode: String) {
        _roomError.value = null
        val s = _settings.value
        val result = roomManager.joinRoomByCode(
            rawCode = rawCode,
            localId = localPlayerId,
            displayName = s.displayName,
            skaterColor = s.skaterColorHex,
            defaultTrack = _selectedTrack.value,
            defaultLaps = _selectedLaps.value,
        )
        result.onSuccess { (room, players) ->
            _activeRoom.value = room
            _roomPlayers.value = players
            _connectionHealth.value = ConnectionHealth.ONLINE
        }.onFailure { err ->
            _roomError.value = err.message ?: "Invalid room code"
        }
    }

    fun requestReconnect() {
        _connectionHealth.value = ConnectionHealth.ONLINE
        val now = System.currentTimeMillis()
        _roomPlayers.value = _roomPlayers.value.map {
            if (it.userId == localPlayerId) it.copy(lastHeartbeatMs = now, connectionState = ConnectionHealth.ONLINE.name)
            else it
        }
    }

    fun leaveRoom() {
        _activeRoom.value = null
        _roomPlayers.value = emptyList()
        _roomError.value = null
    }

    fun toggleReady(ready: Boolean) {
        val now = System.currentTimeMillis()
        _roomPlayers.value = _roomPlayers.value.map {
            if (it.userId == localPlayerId) it.copy(ready = ready, lastHeartbeatMs = now)
            else it
        }
    }

    fun hostUpdateRoom(track: TrackId, laps: Int, fillBots: Boolean) {
        val room = _activeRoom.value ?: return
        _activeRoom.value = room.copy(
            trackId = track.name,
            laps = laps.coerceIn(1, 5).toLong(),
            fillWithAiBots = fillBots,
        )
        _selectedTrack.value = track
        _selectedLaps.value = laps.coerceIn(1, 5)
    }

    fun kickPlayer(targetUid: String) {
        val room = _activeRoom.value ?: return
        if (targetUid == localPlayerId) return
        _activeRoom.value = room.copy(memberUids = room.memberUids.filter { it != targetUid })
        _roomPlayers.value = _roomPlayers.value.filter { it.userId != targetUid }
    }

    fun startRace() {
        val room = _activeRoom.value ?: return
        _activeRoom.value = room.copy(status = RoomStatus.RACING.name)
        _selectedTab.value = AppTab.RACE
    }

    fun pushRaceTelemetry(
        progressMeters: Float,
        lap: Int,
        speedKmh: Float,
        finished: Boolean,
        finishMs: Long,
    ) {
        val room = _activeRoom.value ?: return
        val now = System.currentTimeMillis()
        _roomPlayers.value = _roomPlayers.value.map { p ->
            if (p.userId == localPlayerId) {
                p.copy(
                    progressMeters = progressMeters.toDouble(),
                    currentLap = lap.toLong(),
                    speedKmh = speedKmh.toDouble(),
                    finished = finished,
                    finishTimeMs = finishMs,
                    lastHeartbeatMs = now,
                    connectionState = ConnectionHealth.ONLINE.name,
                )
            } else p
        }
        if (finished && room.statusEnum == RoomStatus.RACING) {
            _activeRoom.value = room.copy(status = RoomStatus.FINISHED.name)
        }
    }
}
