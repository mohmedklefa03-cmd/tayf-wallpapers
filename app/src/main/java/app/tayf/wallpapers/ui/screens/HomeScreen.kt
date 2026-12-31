package app.tayf.wallpapers.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tayf.wallpapers.UiState
import app.tayf.wallpapers.data.Wallpaper
import app.tayf.wallpapers.ui.components.EmptyRetryState
import app.tayf.wallpapers.ui.components.FeaturedHeroCard
import app.tayf.wallpapers.ui.components.OfflineBanner
import app.tayf.wallpapers.ui.components.WallpaperTile
import app.tayf.wallpapers.ui.icons.TayfIcons
import app.tayf.wallpapers.ui.theme.Readex
import app.tayf.wallpapers.ui.theme.Tayf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onToggleAmoled: () -> Unit,
    onOpenWallpaper: (Wallpaper) -> Unit,
    onToggleFavorite: (Wallpaper) -> Unit,
) {
    val visible = remember(state.feed.wallpapers, state.amoledOnly) {
        if (state.amoledOnly) state.feed.wallpapers.filter { it.amoled }
        else state.feed.wallpapers
    }
    val featuredItem = state.featured?.takeIf { !state.amoledOnly || it.amoled }
    val gridItems = remember(visible, featuredItem) {
        if (featuredItem != null) visible.filter { it.id != featuredItem.id } else visible
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier
            .fillMaxSize()
            .background(Tayf.Obsidian),
    ) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalItemSpacing = 6.dp,
            contentPadding = PaddingValues(start = 6.dp, end = 6.dp, bottom = 112.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            item(span = StaggeredGridItemSpan.FullLine, key = "header") {
                HomeHeader(
                    amoledOnly = state.amoledOnly,
                    onToggleAmoled = onToggleAmoled,
                    onRefresh = onRefresh,
                )
            }

            if (state.isOffline && visible.isNotEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine, key = "offline") {
                    OfflineBanner(
                        onRetry = onRefresh,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                    )
                }
            }

            if (featuredItem != null) {
                item(span = StaggeredGridItemSpan.FullLine, key = "featured-${featuredItem.id}") {
                    FeaturedHeroCard(
                        wallpaper = featuredItem,
                        isFavorite = featuredItem.id in state.favoriteIds,
                        onClick = { onOpenWallpaper(featuredItem) },
                        onToggleFavorite = { onToggleFavorite(featuredItem) },
                        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
                    )
                }
            }

            if (gridItems.isNotEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine, key = "section-label") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (state.amoledOnly) "مختارات AMOLED" else "أحدث الخلفيات",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = Readex),
                            color = Tayf.TextPrimary,
                        )
                        Text(
                            text = "${visible.size} خلفية",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = Tayf.TextSecondary,
                        )
                    }
                }
            }

            items(gridItems, key = { it.id }) { wallpaper ->
                WallpaperTile(
                    wallpaper = wallpaper,
                    isFavorite = wallpaper.id in state.favoriteIds,
                    onClick = { onOpenWallpaper(wallpaper) },
                    onToggleFavorite = { onToggleFavorite(wallpaper) },
                )
            }

            if (visible.isEmpty() && !state.isLoading) {
                item(span = StaggeredGridItemSpan.FullLine, key = "empty") {
                    EmptyRetryState(
                        icon = if (state.amoledOnly) TayfIcons.Moon else TayfIcons.WifiOff,
                        title = if (state.amoledOnly) "لا توجد خلفيات AMOLED حالياً" else "تعذّر تحميل الخلفيات",
                        subtitle = if (state.amoledOnly) {
                            "أوقف تصفية AMOLED لعرض جميع الخلفيات عالية الدقة"
                        } else {
                            "تحقّق من اتصالك بالإنترنت ثم أعد المحاولة"
                        },
                        actionLabel = if (state.amoledOnly) "عرض الكل" else "إعادة المحاولة",
                        onAction = if (state.amoledOnly) onToggleAmoled else onRefresh,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    amoledOnly: Boolean,
    onToggleAmoled: () -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "طَيْف",
                style = MaterialTheme.typography.headlineMedium,
                color = Tayf.TextPrimary,
            )
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(Tayf.spectrum),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (amoledOnly) Color(0x2E8FB4FF) else Tayf.SurfaceHigh)
                    .border(
                        1.dp,
                        if (amoledOnly) Tayf.Accent else Tayf.Stroke,
                        CircleShape,
                    )
                    .clickable(onClick = onToggleAmoled)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = TayfIcons.Moon,
                    contentDescription = null,
                    tint = if (amoledOnly) Tayf.Accent else Tayf.TextSecondary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "AMOLED",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = Readex,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = if (amoledOnly) Tayf.TextPrimary else Tayf.TextSecondary,
                )
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Tayf.SurfaceHigh)
                    .border(1.dp, Tayf.Stroke, CircleShape)
                    .clickable(onClick = onRefresh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = TayfIcons.Refresh,
                    contentDescription = "تحديث الخلفيات",
                    tint = Tayf.TextPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
