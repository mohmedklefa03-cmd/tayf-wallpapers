package app.tayf.wallpapers.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tayf.wallpapers.data.DEFAULT_CATEGORIES
import app.tayf.wallpapers.data.Wallpaper
import app.tayf.wallpapers.ui.icons.TayfIcons
import app.tayf.wallpapers.ui.theme.NumericStyle
import app.tayf.wallpapers.ui.theme.Readex
import app.tayf.wallpapers.ui.theme.Tayf
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest

enum class TayfTab(val label: String, val icon: ImageVector) {
    TODAY("اليوم", TayfIcons.Today),
    COLLECTIONS("المجموعات", TayfIcons.Collections),
    FAVORITES("المحفوظات", TayfIcons.Heart),
    SETTINGS("الإعدادات", TayfIcons.Settings),
}

fun categoryArabicTitle(categoryId: String): String =
    DEFAULT_CATEGORIES.firstOrNull { it.id == categoryId }?.title ?: categoryId

/**
 * Translucent glass pill/container: uses native RenderEffect blur glow on Android 12+
 * (SDK_INT >= 31) and falls back cleanly to a frosted dark surface on Android 8–11.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    borderWidth: Dp = 1.dp,
    borderColor: Color = Tayf.Stroke,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .border(BorderStroke(borderWidth, borderColor), shape),
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        renderEffect = BlurEffect(26f, 26f, TileMode.Clamp)
                    }
                    .background(Color(0xC20C111D)),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0x7306080E)),
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Tayf.GlassFallback),
            )
        }
        content()
    }
}

@Composable
fun FloatingGlassNavBar(
    current: TayfTab,
    onSelect: (TayfTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = CircleShape,
            borderColor = Color(0x2BF5F7FC),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TayfTab.entries.forEach { tab ->
                    val selected = tab == current
                    val bg by animateColorAsState(
                        if (selected) Color(0x298FB4FF) else Color.Transparent,
                        label = "navBg",
                    )
                    val fg by animateColorAsState(
                        if (selected) Tayf.TextPrimary else Tayf.TextSecondary,
                        label = "navFg",
                    )
                    val iconTint by animateColorAsState(
                        if (selected) Tayf.Accent else Tayf.TextSecondary,
                        label = "navIcon",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(bg)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(tab) },
                            )
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = fg,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** High-contrast frosted pill showing real resolution & size (e.g. `1440 × 3200 · 2.4 MB`). */
@Composable
fun ResolutionBadge(
    label: String,
    amoled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Tayf.ScrimPill)
            .border(0.75.dp, Color(0x22F5F7FC), CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (amoled) {
            Icon(
                imageVector = TayfIcons.Moon,
                contentDescription = "AMOLED",
                tint = Tayf.Accent,
                modifier = Modifier.size(11.dp),
            )
        }
        Text(
            text = label,
            style = NumericStyle.copy(fontSize = 10.5.sp),
            color = Tayf.TextPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun FavoritePillButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Tayf.ScrimPill)
            .border(0.75.dp, Color(0x24F5F7FC), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isFavorite) TayfIcons.HeartFilled else TayfIcons.Heart,
            contentDescription = if (isFavorite) "إزالة من المحفوظات" else "إضافة إلى المحفوظات",
            tint = if (isFavorite) Tayf.Heart else Tayf.TextPrimary,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

@Composable
fun WallpaperTile(
    wallpaper: Wallpaper,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    val ratio = wallpaper.aspectRatio.coerceIn(0.46f, 0.72f)
    val placeholderColor = Color(wallpaper.dominantArgb).copy(alpha = 0.55f)
    val context = LocalContext.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .clip(shape)
            .background(placeholderColor)
            .clickable(onClick = onClick),
    ) {
        SubcomposeAsyncImage(
            model = remember(wallpaper.thumbUrl) {
                ImageRequest.Builder(context)
                    .data(wallpaper.thumbUrl)
                    .crossfade(220)
                    .build()
            },
            contentDescription = wallpaper.title.ifBlank { categoryArabicTitle(wallpaper.category) },
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            loading = {
                Box(Modifier.fillMaxSize().background(placeholderColor))
            },
            error = {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Tayf.SurfaceHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = TayfIcons.WifiOff,
                        contentDescription = null,
                        tint = Tayf.TextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
        )

        // Smooth bottom dark scrim so overlaid badge stays readable at WCAG >= 4.5:1
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(92.dp)
                .background(Tayf.bottomScrim),
        )

        FavoritePillButton(
            isFavorite = isFavorite,
            onClick = onToggleFavorite,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            size = 34.dp,
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (wallpaper.title.isNotBlank()) {
                Text(
                    text = wallpaper.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = Readex, fontSize = 13.sp),
                    color = Tayf.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ResolutionBadge(
                label = wallpaper.badgeLabel,
                amoled = wallpaper.amoled,
            )
        }
    }
}

@Composable
fun FeaturedHeroCard(
    wallpaper: Wallpaper,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    val placeholderColor = Color(wallpaper.dominantArgb).copy(alpha = 0.6f)
    val context = LocalContext.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(392.dp)
            .clip(shape)
            .background(placeholderColor)
            .border(1.dp, Tayf.Stroke, shape)
            .clickable(onClick = onClick),
    ) {
        SubcomposeAsyncImage(
            model = remember(wallpaper.thumbUrl) {
                ImageRequest.Builder(context)
                    .data(wallpaper.thumbUrl)
                    .crossfade(280)
                    .build()
            },
            contentDescription = "خلفية اليوم",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            loading = { Box(Modifier.fillMaxSize().background(placeholderColor)) },
            error = {
                Box(
                    Modifier.fillMaxSize().background(Tayf.SurfaceHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = TayfIcons.WifiOff,
                        contentDescription = null,
                        tint = Tayf.TextSecondary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            },
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(80.dp)
                .background(Tayf.topScrim),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(175.dp)
                .background(Tayf.bottomScrim),
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp)
                .clip(CircleShape)
                .background(Tayf.ScrimPill)
                .border(0.75.dp, Color(0x2BF5F7FC), CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = TayfIcons.Sparkle,
                contentDescription = null,
                tint = Tayf.Accent,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "خلفية اليوم",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Tayf.TextPrimary,
            )
        }

        FavoritePillButton(
            isFavorite = isFavorite,
            onClick = onToggleFavorite,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp),
            size = 40.dp,
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = wallpaper.title.ifBlank { categoryArabicTitle(wallpaper.category) },
                style = MaterialTheme.typography.headlineMedium,
                color = Tayf.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Tayf.ScrimPill)
                        .border(0.75.dp, Color(0x22F5F7FC), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = categoryArabicTitle(wallpaper.category),
                        style = MaterialTheme.typography.labelSmall,
                        color = Tayf.TextPrimary,
                    )
                }
                ResolutionBadge(
                    label = wallpaper.badgeLabel,
                    amoled = wallpaper.amoled,
                )
            }
        }
    }
}

@Composable
fun OfflineBanner(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Tayf.SurfaceHigh)
            .border(1.dp, Tayf.Stroke, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = TayfIcons.WifiOff,
            contentDescription = null,
            tint = Tayf.Accent,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "تعذّر التحديث — يتم عرض الخلفيات المحفوظة",
            style = MaterialTheme.typography.bodySmall,
            color = Tayf.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "إعادة المحاولة",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Tayf.Accent,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onRetry)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun EmptyRetryState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Tayf.SurfaceHigh)
                .border(1.dp, Tayf.Stroke, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Tayf.TextSecondary,
                modifier = Modifier.size(28.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = Readex),
            color = Tayf.TextPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = Tayf.TextSecondary,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onAction,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Tayf.Accent,
                    contentColor = Tayf.AccentInk,
                ),
            ) {
                Icon(TayfIcons.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun BusyOverlay(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB806080E))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Tayf.SurfaceHigh,
            border = BorderStroke(1.dp, Tayf.Stroke),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CircularProgressIndicator(
                    color = Tayf.Accent,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Tayf.TextPrimary,
                )
            }
        }
    }
}
