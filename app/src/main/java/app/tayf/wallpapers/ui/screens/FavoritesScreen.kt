package app.tayf.wallpapers.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tayf.wallpapers.UiState
import app.tayf.wallpapers.data.Wallpaper
import app.tayf.wallpapers.ui.components.EmptyRetryState
import app.tayf.wallpapers.ui.components.WallpaperTile
import app.tayf.wallpapers.ui.icons.TayfIcons
import app.tayf.wallpapers.ui.theme.Tayf

@Composable
fun FavoritesScreen(
    state: UiState,
    onOpenWallpaper: (Wallpaper) -> Unit,
    onToggleFavorite: (Wallpaper) -> Unit,
) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalItemSpacing = 6.dp,
        contentPadding = PaddingValues(start = 6.dp, end = 6.dp, bottom = 112.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(Tayf.Obsidian)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        item(span = StaggeredGridItemSpan.FullLine, key = "header") {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "المحفوظات",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Tayf.TextPrimary,
                )
                Text(
                    text = if (state.favorites.isEmpty()) {
                        "تُحفظ محلياً للوصول إليها بدون إنترنت"
                    } else {
                        "${state.favorites.size} خلفية محفوظة محلياً"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = Tayf.TextSecondary,
                )
            }
        }

        items(state.favorites, key = { it.id }) { wallpaper ->
            WallpaperTile(
                wallpaper = wallpaper,
                isFavorite = true,
                onClick = { onOpenWallpaper(wallpaper) },
                onToggleFavorite = { onToggleFavorite(wallpaper) },
            )
        }

        if (state.favorites.isEmpty()) {
            item(span = StaggeredGridItemSpan.FullLine, key = "empty") {
                EmptyRetryState(
                    icon = TayfIcons.Heart,
                    title = "لا توجد خلفيات محفوظة بعد",
                    subtitle = "اضغط على أيقونة القلب في أي خلفية لتظهر هنا وتُستخدم في التغيير التلقائي",
                )
            }
        }
    }
}
