package com.localbeat.app.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.localbeat.app.R

enum class TopNavDestination(
    val labelRes: Int,
    val icon: ImageVector
) {
    HOME(R.string.nav_home, Icons.Rounded.Home),
    SEARCH(R.string.nav_search, Icons.Rounded.Search),
    LIBRARY(R.string.nav_library, Icons.Rounded.LibraryMusic),
    PLAYLISTS(R.string.nav_playlists, Icons.AutoMirrored.Rounded.QueueMusic)
}

/**
 * Full-screen dim scrim + 56dp Bat FAB + evenly stacked vertical menu.
 * Placed ABOVE the MiniPlayer so the dim overlay covers the mini player too.
 */
@Composable
fun BatFabMenuOverlay(
    expanded: Boolean,
    activeDestination: TopNavDestination?,
    bottomOffset: Dp,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    onSelect: (TopNavDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DimOverlay)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = bottomOffset),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + slideInVertically { it / 3 } + scaleIn(initialScale = 0.92f),
                exit = fadeOut() + slideOutVertically { it / 3 } + scaleOut(targetScale = 0.92f)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TopNavDestination.entries.forEach { destination ->
                        val isActive = destination == activeDestination
                        val label = stringResource(destination.labelRes)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .clickable(role = Role.Button) { onSelect(destination) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (isActive) AccentWhite else SurfaceElevated)
                                    .border(1.dp, if (isActive) AccentWhite else HairlineBorder, RoundedCornerShape(20.dp))
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isActive) OnAccentBlack else TextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) AccentWhite else SurfaceElevated)
                                    .border(1.dp, if (isActive) AccentWhite else HairlineBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = label,
                                    tint = if (isActive) OnAccentBlack else TextPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            val fabCd = stringResource(
                if (expanded) R.string.cd_close_nav_menu else R.string.cd_open_nav_menu
            )
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(if (expanded) SurfaceElevated else AccentWhite)
                    .border(1.dp, if (expanded) HairlineBorder else AccentWhite, CircleShape)
                    .semantics { contentDescription = fabCd }
                    .clickable(role = Role.Button, onClick = onToggle),
                contentAlignment = Alignment.Center
            ) {
                if (expanded) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    BatLogo(
                        modifier = Modifier.size(34.dp),
                        tint = OnAccentBlack
                    )
                }
            }
        }
    }
}
