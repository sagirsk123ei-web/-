package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tracking.AppIconCache
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurfaceElevated
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.PurpleContainer
import com.example.ui.theme.SignalAmber
import kotlin.math.abs

val LocalAppIconCache = staticCompositionLocalOf<AppIconCache?> { null }

/**
 * Displays a cached/live Android app icon with graceful monogram fallback for headless or
 * visibility-restricted packages, and a subtle desaturated amber rim when uninstalled.
 */
@Composable
fun AppIconView(
    packageName: String,
    appName: String,
    cachedIconPath: String?,
    isInstalled: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    isVisibilityRestricted: Boolean = false
) {
    val iconCache = LocalAppIconCache.current
    val initialBitmap = remember(packageName, iconCache) {
        iconCache?.getMemoryCached(packageName)
    }
    val bitmap: Bitmap? by produceState(initialValue = initialBitmap, packageName, cachedIconPath, iconCache) {
        if (value == null && iconCache != null) {
            value = iconCache.loadIconBitmap(packageName, cachedIconPath)
        }
    }

    val shape = RoundedCornerShape(size * 0.27f)
    val borderBrush = when {
        !isInstalled -> Brush.linearGradient(listOf(SignalAmber.copy(alpha = 0.65f), SignalAmber.copy(alpha = 0.25f)))
        isVisibilityRestricted -> Brush.linearGradient(listOf(ElectricPurple.copy(alpha = 0.65f), HyperCyan.copy(alpha = 0.35f)))
        else -> Brush.linearGradient(listOf(CardBorder, CardBorder.copy(alpha = 0.5f)))
    }
    val grayscaleFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.28f) })
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                if (abs(packageName.hashCode()) % 2 == 0) PurpleContainer.copy(alpha = 0.7f)
                else CyanContainer.copy(alpha = 0.7f)
            )
            .border(width = 1.dp, brush = borderBrush, shape = shape),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = "$appName icon",
                contentScale = ContentScale.Crop,
                colorFilter = if (isInstalled) null else grayscaleFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .background(CardSurfaceElevated)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(size * 0.20f))
                    .alpha(if (isInstalled) 1f else 0.78f)
            )
        } else if (isVisibilityRestricted) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = "$appName restricted icon",
                tint = HyperCyan.copy(alpha = 0.85f),
                modifier = Modifier.size(size * 0.5f)
            )
        } else {
            val monogram = remember(appName, packageName) {
                val source = appName.trim().ifEmpty { packageName.substringAfterLast('.') }
                val words = source.split(' ').filter { it.isNotBlank() }
                when {
                    words.size >= 2 -> "${words[0].first()}${words[1].first()}".uppercase()
                    source.length >= 2 -> source.take(2).uppercase()
                    else -> source.take(1).uppercase().ifEmpty { "?" }
                }
            }
            Text(
                text = monogram,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = (size.value * 0.34f).sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (!isInstalled) SignalAmber else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
