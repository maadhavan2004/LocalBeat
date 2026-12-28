package com.localbeat.app.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.localbeat.app.R
import com.localbeat.app.core.common.AudioArtRequest

/**
 * Downsampled album art loader using Coil 3.
 * Falls back cleanly to the minimalist bat silhouette on #121212 surface.
 */
@Composable
fun AlbumArt(
    contentUri: String?,
    coverUri: String? = null,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    val model: Any? = when {
        !coverUri.isNullOrBlank() -> coverUri
        !contentUri.isNullOrBlank() -> AudioArtRequest(contentUri)
        else -> null
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(SurfaceCard)
            .border(0.5.dp, HairlineBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        if (model == null) {
            BatLogo(
                modifier = Modifier.fillMaxSize(0.52f),
                tint = TextSecondary
            )
        } else {
            SubcomposeAsyncImage(
                model = model,
                contentDescription = stringResource(R.string.cd_album_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(SurfaceCard),
                        contentAlignment = Alignment.Center
                    ) {
                        BatLogo(
                            modifier = Modifier.fillMaxSize(0.45f),
                            tint = HairlineBorder
                        )
                    }
                },
                error = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(SurfaceCard),
                        contentAlignment = Alignment.Center
                    ) {
                        BatLogo(
                            modifier = Modifier.fillMaxSize(0.52f),
                            tint = TextSecondary
                        )
                    }
                }
            )
        }
    }
}
