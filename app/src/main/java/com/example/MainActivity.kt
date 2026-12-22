package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppTab
import com.example.data.HudSlotConfig
import com.example.data.LocalProfileStore
import com.example.game.RacePlayfieldScreen
import com.example.ui.components.SanjayBottomNavBar
import com.example.ui.components.SanjayTopBar
import com.example.ui.multiplayer.MultiplayerRoomScreen
import com.example.ui.settings.GraphicsSettingsScreen
import com.example.ui.settings.SensitivitySettingsScreen
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.IceSkatingRushTheme
import com.example.viewmodel.MainGameViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IceSkatingRushTheme {
                FreePlayGameShell()
            }
        }
    }
}

@Composable
private fun FreePlayGameShell() {
    val viewModel: MainGameViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                MainGameViewModel(localStore = LocalProfileStore(app))
            }
        },
    )

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isHudEditing by viewModel.isHudEditing.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hudSlots by viewModel.hudSlots.collectAsStateWithLifecycle()
    val selectedTrack by viewModel.selectedTrack.collectAsStateWithLifecycle()
    val selectedLaps by viewModel.selectedLaps.collectAsStateWithLifecycle()
    val measuredFps by viewModel.measuredFps.collectAsStateWithLifecycle()
    val activeRoom by viewModel.activeRoom.collectAsStateWithLifecycle()
    val roomPlayers by viewModel.roomPlayers.collectAsStateWithLifecycle()
    val connectionHealth by viewModel.connectionHealth.collectAsStateWithLifecycle()
    val roomBusy by viewModel.roomBusy.collectAsStateWithLifecycle()
    val roomError by viewModel.roomError.collectAsStateWithLifecycle()

    val activeSlot = hudSlots[settings.activeHudSlot] ?: HudSlotConfig.defaultForSlot(settings.activeHudSlot)

    BackHandler(enabled = isHudEditing || selectedTab != AppTab.RACE) {
        if (isHudEditing) {
            viewModel.setHudEditing(false)
        } else {
            viewModel.selectTab(AppTab.RACE)
        }
    }

    val subtitle = when {
        isHudEditing -> "HUD EDITOR • L${settings.activeHudSlot}"
        selectedTab == AppTab.RACE -> selectedTrack.title.uppercase()
        selectedTab == AppTab.SENSITIVITY -> "SENSITIVITY • ${settings.sensitivityPreset.label.uppercase()}"
        selectedTab == AppTab.GRAPHICS -> "GRAPHICS • ${settings.graphicsPreset.label.uppercase()}"
        else -> activeRoom?.let { "ROOM ${it.roomCode}" } ?: "PRIVATE ROOM"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Persistent Top Header with "sanjay v"
        SanjayTopBar(
            subtitle = subtitle,
            rightContent = {
                Text(
                    text = activeRoom?.let { "${roomPlayers.size}/8 P" } ?: "${settings.fpsCap} FPS",
                    style = MaterialTheme.typography.labelSmall,
                    color = GlacierCyan,
                    modifier = Modifier.padding(end = 4.dp),
                )
            },
        )

        // Main Workspace Viewport — jumps straight into live 3D skating race!
        Box(modifier = Modifier.weight(1f)) {
            when (selectedTab) {
                AppTab.RACE -> RacePlayfieldScreen(
                    currentUserId = viewModel.localPlayerId,
                    settings = settings,
                    activeHudSlot = activeSlot,
                    selectedTrack = selectedTrack,
                    totalLaps = selectedLaps,
                    activeRoom = activeRoom,
                    roomPlayers = roomPlayers,
                    connectionHealth = connectionHealth,
                    isHudEditing = isHudEditing,
                    onToggleHudEditor = viewModel::setHudEditing,
                    onUpdateHudSlotLive = viewModel::updateHudSlotLive,
                    onSaveHudSlot = viewModel::saveHudSlot,
                    onRestoreDefaultHud = viewModel::restoreDefaultHudSlot,
                    onSwitchHudSlot = viewModel::switchHudSlot,
                    onApplyRecommendedGraphics = viewModel::applyRecommendedGraphics,
                    onPushTelemetry = viewModel::pushRaceTelemetry,
                    onRequestReconnect = viewModel::requestReconnect,
                    onFpsMeasured = viewModel::updateMeasuredFps,
                )

                AppTab.SENSITIVITY -> SensitivitySettingsScreen(
                    settings = settings,
                    onUpdateSettings = viewModel::updateSettingsImmediate,
                    onOpenHudEditor = { viewModel.setHudEditing(true) },
                )

                AppTab.GRAPHICS -> GraphicsSettingsScreen(
                    settings = settings,
                    measuredFps = measuredFps,
                    onUpdateSettings = viewModel::updateSettingsImmediate,
                )

                AppTab.ROOM -> MultiplayerRoomScreen(
                    currentUserId = viewModel.localPlayerId,
                    activeRoom = activeRoom,
                    roomPlayers = roomPlayers,
                    selectedTrack = selectedTrack,
                    selectedLaps = selectedLaps,
                    connectionHealth = connectionHealth,
                    isBusy = roomBusy,
                    errorMessage = roomError,
                    onSelectSoloTrack = viewModel::selectSoloTrack,
                    onSelectSoloLaps = viewModel::selectSoloLaps,
                    onCreateRoom = viewModel::createRoom,
                    onJoinRoom = viewModel::joinRoom,
                    onLeaveRoom = viewModel::leaveRoom,
                    onToggleReady = viewModel::toggleReady,
                    onHostUpdateRoom = viewModel::hostUpdateRoom,
                    onKickPlayer = viewModel::kickPlayer,
                    onStartRace = viewModel::startRace,
                    onJumpToRace = { viewModel.selectTab(AppTab.RACE) },
                    onReconnect = viewModel::requestReconnect,
                )
            }
        }

        // Persistent Bottom Navigation + "sanjay v" footer strip
        if (!isHudEditing) {
            SanjayBottomNavBar(
                selectedTab = selectedTab,
                onSelectTab = viewModel::selectTab,
                roomBadgeCount = roomPlayers.size,
            )
        }
    }
}
