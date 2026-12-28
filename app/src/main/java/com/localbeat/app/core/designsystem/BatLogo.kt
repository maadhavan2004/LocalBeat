package com.localbeat.app.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Restrained Bat Emblem. Strictly used only on:
 * 1. Splash screen (via XML vector)
 * 2. Empty State & Permission Denied state (paired with lock badge)
 * 3. Default fallback album art
 * 4. The 56dp Floating Action Button (FAB)
 */
@Composable
fun BatLogo(
    modifier: Modifier = Modifier,
    tint: Color = TextPrimary
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sx = w / 100f
        val sy = h / 100f

        val path = Path().apply {
            moveTo(50f * sx, 38f * sy)
            cubicTo(47f * sx, 38f * sy, 45f * sx, 34f * sy, 44f * sx, 30f * sy)
            lineTo(42f * sx, 38f * sy)
            cubicTo(37f * sx, 39f * sy, 33f * sx, 35f * sy, 30f * sx, 28f * sy)
            cubicTo(26f * sx, 38f * sy, 18f * sx, 40f * sy, 8f * sx, 35f * sy)
            cubicTo(11f * sx, 44f * sy, 12f * sx, 50f * sy, 5f * sx, 57f * sy)
            cubicTo(15f * sx, 55f * sy, 23f * sx, 60f * sy, 26f * sx, 69f * sy)
            cubicTo(32f * sx, 62f * sy, 39f * sx, 62f * sy, 44f * sx, 69f * sy)
            cubicTo(46f * sx, 72f * sy, 48f * sx, 76f * sy, 50f * sx, 81f * sy)
            cubicTo(52f * sx, 76f * sy, 54f * sx, 72f * sy, 56f * sx, 69f * sy)
            cubicTo(61f * sx, 62f * sy, 68f * sx, 62f * sy, 74f * sx, 69f * sy)
            cubicTo(77f * sx, 60f * sy, 85f * sx, 55f * sy, 95f * sx, 57f * sy)
            cubicTo(88f * sx, 50f * sy, 89f * sx, 44f * sy, 92f * sx, 35f * sy)
            cubicTo(82f * sx, 40f * sy, 74f * sx, 38f * sy, 70f * sx, 28f * sy)
            cubicTo(67f * sx, 35f * sy, 63f * sx, 39f * sy, 58f * sx, 38f * sy)
            lineTo(56f * sx, 30f * sy)
            cubicTo(55f * sx, 34f * sy, 53f * sx, 38f * sy, 50f * sx, 38f * sy)
            close()
        }
        drawPath(path = path, color = tint)
    }
}

@Composable
fun BatWithLockBadge(
    modifier: Modifier = Modifier,
    size: Dp = 104.dp
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(SurfaceCard)
                .border(1.dp, HairlineBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            BatLogo(
                modifier = Modifier.size(size * 0.62f),
                tint = TextPrimary
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-2).dp, y = (-2).dp)
                .size(34.dp)
                .clip(CircleShape)
                .background(AccentWhite)
                .border(2.dp, PureBlack, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = OnAccentBlack,
                modifier = Modifier
                    .padding(6.dp)
                    .fillMaxSize()
            )
        }
    }
}
