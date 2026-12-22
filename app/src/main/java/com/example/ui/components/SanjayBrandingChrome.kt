package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppTab
import com.example.ui.theme.ArcticBorder
import com.example.ui.theme.ArcticDeep
import com.example.ui.theme.ArcticVoid
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.NitroAmber

/**
 * Persistent top esports header featuring the requested "sanjay v" badge
 * across every screen while respecting camera notch / status bar insets.
 */
@Composable
fun SanjayTopBar(
    subtitle: String,
    rightContent: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = ArcticVoid.copy(alpha = 0.94f),
        modifier = modifier
            .fillMaxWidth()
            .border(width = 0.5.dp, color = ArcticBorder.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(GlacierCyan, NitroAmber.copy(alpha = 0.85f))
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.ElectricBolt,
                        contentDescription = "Ice Skating Rush",
                        tint = ArcticVoid,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(ArcticDeep)
                        .border(1.dp, GlacierCyan.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("top_sanjay_v_badge"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(AuroraEmerald)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "sanjay v",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = GlacierCyan,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (rightContent != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    rightContent()
                }
            }
        }
    }
}

/**
 * Persistent bottom footer & navigation bar displaying "sanjay v"
 * and providing fast 1-tap switching across Race, Sensitivity, Graphics, and Multiplayer Room.
 */
@Composable
fun SanjayBottomNavBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    roomBadgeCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = ArcticVoid.copy(alpha = 0.96f),
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(width = 0.5.dp, color = ArcticBorder.copy(alpha = 0.7f)),
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        AppTab.RACE -> Icons.Default.SportsScore
                        AppTab.SENSITIVITY -> Icons.Default.Tune
                        AppTab.GRAPHICS -> Icons.Default.Memory
                        AppTab.ROOM -> Icons.Default.Groups
                    }
                    NavigationBarItem(
                        selected = tab == selectedTab,
                        onClick = { onSelectTab(tab) },
                        icon = {
                            Box {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = tab.label,
                                    modifier = Modifier.size(21.dp),
                                )
                                if (tab == AppTab.ROOM && roomBadgeCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(AuroraEmerald)
                                    )
                                }
                            }
                        },
                        label = {
                            Text(
                                text = tab.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ArcticVoid,
                            selectedTextColor = GlacierCyan,
                            indicatorColor = GlacierCyan,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                    )
                }
            }
            // Dedicated bottom "sanjay v" signature strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, GlacierCyan.copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
                    .padding(vertical = 3.dp)
                    .testTag("bottom_sanjay_v_badge"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "ICE SKATING RUSH 3D  •  sanjay v",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = GlacierCyan.copy(alpha = 0.92f),
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
    }
}

/**
 * Compact standalone bottom signature strip for screens without the tab bar (e.g., Auth).
 */
@Composable
fun SanjayBottomFooterStrip(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(ArcticVoid.copy(alpha = 0.92f))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(vertical = 8.dp)
            .testTag("bottom_sanjay_v_strip"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "sanjay v",
            style = MaterialTheme.typography.labelLarge.copy(
                color = GlacierCyan,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}
