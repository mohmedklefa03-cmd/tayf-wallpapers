package app.tayf.wallpapers.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items as staggeredItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tayf.wallpapers.UiState
import app.tayf.wallpapers.data.Category
import app.tayf.wallpapers.data.Wallpaper
import app.tayf.wallpapers.ui.components.EmptyRetryState
import app.tayf.wallpapers.ui.components.WallpaperTile
import app.tayf.wallpapers.ui.icons.TayfIcons
import app.tayf.wallpapers.ui.theme.NumericStyle
import app.tayf.wallpapers.ui.theme.Readex
import app.tayf.wallpapers.ui.theme.Tayf
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest

private val CATEGORY_SUBTITLES = mapOf(
    "abstract" to "تصاميم ثلاثية الأبعاد وزجاج سائل",
    "amoled" to "تدرجات سوداء نقية لشاشات OLED",
    "nature" to "جبال وصحراء وأمواج وسماء صامتة",
    "space" to "سُدُم ومجرات وكواكب وأطوار القمر",
    "cars" to "تصوير سيارات أنيق دون أي أشخاص",
)

@Composable
fun CollectionsScreen(
    state: UiState,
    onSelectCategory: (String?) -> Unit,
    onOpenWallpaper: (Wallpaper) -> Unit,
    onToggleFavorite: (Wallpaper) -> Unit,
) {
    val activeCategory = state.feed.categories.firstOrNull { it.id == state.selectedCategoryId }
    if (activeCategory != null) {
        CategoryDetailScreen(
            category = activeCategory,
            wallpapers = state.feed.wallpapers.filter { it.category == activeCategory.id },
            favoriteIds = state.favoriteIds,
            onBack = { onSelectCategory(null) },
            onOpenWallpaper = onOpenWallpaper,
            onToggleFavorite = onToggleFavorite,
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(Tayf.Obsidian)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        item(key = "title") {
            Column(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "المجموعات",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Tayf.TextPrimary,
                )
                Text(
                    text = "خمس فئات نقية بدون أي كائنات حية",
                    style = MaterialTheme.typography.bodySmall,
                    color = Tayf.TextSecondary,
                )
            }
        }

        items(state.feed.categories, key = { it.id }) { category ->
            val itemsInCat = remember(state.feed.wallpapers, category.id) {
                state.feed.wallpapers.filter { it.category == category.id }
            }
            CollectionCard(
                category = category,
                cover = itemsInCat.firstOrNull(),
                count = itemsInCat.size,
                onClick = { onSelectCategory(category.id) },
            )
        }
    }
}

@Composable
private fun CollectionCard(
    category: Category,
    cover: Wallpaper?,
    count: Int,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val context = LocalContext.current
    val baseColor = cover?.let { Color(it.dominantArgb).copy(alpha = 0.6f) } ?: Tayf.SurfaceHigh

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(164.dp)
            .clip(shape)
            .background(baseColor)
            .border(1.dp, Tayf.Stroke, shape)
            .clickable(onClick = onClick),
    ) {
        if (cover != null) {
            SubcomposeAsyncImage(
                model = remember(cover.thumbUrl) {
                    ImageRequest.Builder(context)
                        .data(cover.thumbUrl)
                        .crossfade(240)
                        .build()
                },
                contentDescription = category.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { Box(Modifier.fillMaxSize().background(baseColor)) },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Tayf.bottomScrim),
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .clip(CircleShape)
                .background(Tayf.ScrimPill)
                .border(0.75.dp, Color(0x26F5F7FC), CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = "$count خلفية",
                style = NumericStyle.copy(fontSize = 11.sp),
                color = Tayf.TextPrimary,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = category.title,
                style = MaterialTheme.typography.titleLarge,
                color = Tayf.TextPrimary,
            )
            Text(
                text = CATEGORY_SUBTITLES[category.id].orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = Tayf.TextPrimary.copy(alpha = 0.88f),
            )
        }
    }
}

@Composable
private fun CategoryDetailScreen(
    category: Category,
    wallpapers: List<Wallpaper>,
    favoriteIds: Set<String>,
    onBack: () -> Unit,
    onOpenWallpaper: (Wallpaper) -> Unit,
    onToggleFavorite: (Wallpaper) -> Unit,
) {
    BackHandler(onBack = onBack)
    var amoledOnly by rememberSaveable(category.id) { mutableStateOf(false) }
    val filtered = remember(wallpapers, amoledOnly) {
        if (amoledOnly) wallpapers.filter { it.amoled } else wallpapers
    }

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
        item(span = StaggeredGridItemSpan.FullLine, key = "bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Tayf.SurfaceHigh)
                        .border(1.dp, Tayf.Stroke, CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = TayfIcons.Back,
                        contentDescription = "رجوع",
                        tint = Tayf.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Tayf.TextPrimary,
                    )
                    Text(
                        text = "${filtered.size} خلفية",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = Tayf.TextSecondary,
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (amoledOnly) Color(0x2E8FB4FF) else Tayf.SurfaceHigh)
                        .border(1.dp, if (amoledOnly) Tayf.Accent else Tayf.Stroke, CircleShape)
                        .clickable { amoledOnly = !amoledOnly }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = TayfIcons.Moon,
                        contentDescription = null,
                        tint = if (amoledOnly) Tayf.Accent else Tayf.TextSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "AMOLED",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = Readex,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = if (amoledOnly) Tayf.TextPrimary else Tayf.TextSecondary,
                    )
                }
            }
        }

        staggeredItems(filtered, key = { it.id }) { wallpaper ->
            WallpaperTile(
                wallpaper = wallpaper,
                isFavorite = wallpaper.id in favoriteIds,
                onClick = { onOpenWallpaper(wallpaper) },
                onToggleFavorite = { onToggleFavorite(wallpaper) },
            )
        }

        if (filtered.isEmpty()) {
            item(span = StaggeredGridItemSpan.FullLine, key = "empty") {
                EmptyRetryState(
                    icon = TayfIcons.Moon,
                    title = "لا توجد خلفيات مطابقة",
                    subtitle = "جرّب إلغاء التصفية لعرض جميع خلفيات هذه المجموعة",
                    actionLabel = if (amoledOnly) "إلغاء التصفية" else null,
                    onAction = if (amoledOnly) ({ amoledOnly = false }) else null,
                )
            }
        }
    }
}
