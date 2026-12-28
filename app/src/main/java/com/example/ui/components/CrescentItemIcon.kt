package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.CrescentItemKeys
import com.example.model.DeviceAppInfo
import com.example.ui.theme.OnSkyPrimary

data class ResolvedCrescentItem(
    val key: String,
    val label: String,
    val appInfo: DeviceAppInfo? = null,
)

fun resolveCrescentItem(
    key: String,
    installedApps: List<DeviceAppInfo>,
): ResolvedCrescentItem? = when (key) {
    CrescentItemKeys.SKYLIGHT -> ResolvedCrescentItem(key, "Skylight")
    CrescentItemKeys.APPS -> ResolvedCrescentItem(key, "Apps")
    CrescentItemKeys.SHADE -> ResolvedCrescentItem(key, "Shade")
    CrescentItemKeys.SETTINGS -> ResolvedCrescentItem(key, "Settings")
    CrescentItemKeys.STOCK_OS -> ResolvedCrescentItem(key, "Stock OS")
    else -> {
        val pkg = CrescentItemKeys.packageFromKey(key) ?: return null
        val app = installedApps.firstOrNull { it.packageName == pkg } ?: return null
        ResolvedCrescentItem(key, app.label, appInfo = app)
    }
}

@Composable
fun CrescentItemIcon(
    item: ResolvedCrescentItem,
    size: Dp = 52.dp,
    cornerRadius: Dp = 15.dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val skylightPreviewPainter = if (LocalInspectionMode.current && item.key == CrescentItemKeys.SKYLIGHT) {
        painterResource(R.drawable.skylight_weather_icon_1798426798991)
    } else null

    when (item.key) {
        CrescentItemKeys.SKYLIGHT -> AsyncImage(
            model = R.drawable.skylight_weather_icon_1798426798991,
            contentDescription = item.label,
            placeholder = skylightPreviewPainter,
            error = skylightPreviewPainter,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
                .border(0.8.dp, Color.White.copy(alpha = 0.25f), shape),
        )

        CrescentItemKeys.APPS -> BuiltInGlyphBox(
            size = size,
            shape = shape,
            background = Color.White.copy(alpha = 0.14f),
            modifier = modifier,
        ) {
            Icon(Icons.Rounded.Apps, contentDescription = item.label, tint = OnSkyPrimary, modifier = Modifier.size(size * 0.48f))
        }

        CrescentItemKeys.SHADE -> BuiltInGlyphBox(
            size = size,
            shape = shape,
            background = Color.White.copy(alpha = 0.14f),
            modifier = modifier,
        ) {
            Icon(Icons.Rounded.Tune, contentDescription = item.label, tint = OnSkyPrimary, modifier = Modifier.size(size * 0.48f))
        }

        CrescentItemKeys.SETTINGS -> BuiltInGlyphBox(
            size = size,
            shape = shape,
            background = Color(0xFF1D355E),
            modifier = modifier,
        ) {
            Icon(Icons.Rounded.Settings, contentDescription = item.label, tint = OnSkyPrimary, modifier = Modifier.size(size * 0.5f))
        }

        CrescentItemKeys.STOCK_OS -> BuiltInGlyphBox(
            size = size,
            shape = shape,
            background = Color(0xFF28374E),
            modifier = modifier,
        ) {
            Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = item.label, tint = OnSkyPrimary, modifier = Modifier.size(size * 0.46f))
        }

        else -> {
            val iconDrawable = item.appInfo?.icon
            if (iconDrawable != null) {
                AsyncImage(
                    model = iconDrawable,
                    contentDescription = item.label,
                    contentScale = ContentScale.Crop,
                    modifier = modifier
                        .size(size)
                        .clip(shape),
                )
            } else {
                BuiltInGlyphBox(
                    size = size,
                    shape = shape,
                    background = Color.White.copy(alpha = 0.14f),
                    modifier = modifier,
                ) {
                    Text(
                        text = item.label.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = OnSkyPrimary,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun BuiltInGlyphBox(
    size: Dp,
    shape: RoundedCornerShape,
    background: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(background)
            .border(0.8.dp, Color.White.copy(alpha = 0.22f), shape),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
