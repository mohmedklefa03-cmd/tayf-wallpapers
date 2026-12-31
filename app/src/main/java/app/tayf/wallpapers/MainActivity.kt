package app.tayf.wallpapers

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tayf.wallpapers.ui.components.BusyOverlay
import app.tayf.wallpapers.ui.components.FloatingGlassNavBar
import app.tayf.wallpapers.ui.components.TayfTab
import app.tayf.wallpapers.ui.screens.CollectionsScreen
import app.tayf.wallpapers.ui.screens.DetailScreen
import app.tayf.wallpapers.ui.screens.FavoritesScreen
import app.tayf.wallpapers.ui.screens.HomeScreen
import app.tayf.wallpapers.ui.screens.SettingsScreen
import app.tayf.wallpapers.ui.theme.Tayf
import app.tayf.wallpapers.ui.theme.TayfTheme

class MainActivity : ComponentActivity() {

    private val vm: TayfViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        setContent {
            TayfTheme {
                val state by vm.state.collectAsStateWithLifecycle()
                var currentTab by rememberSaveable { mutableStateOf(TayfTab.TODAY) }
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(state.snackbarMessage) {
                    val msg = state.snackbarMessage ?: return@LaunchedEffect
                    snackbarHostState.showSnackbar(msg)
                    vm.consumeSnackbar()
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Tayf.Obsidian),
                ) {
                    Crossfade(targetState = currentTab, label = "tabs") { tab ->
                        when (tab) {
                            TayfTab.TODAY -> HomeScreen(
                                state = state,
                                onRefresh = { vm.refresh(silent = false) },
                                onToggleAmoled = vm::toggleAmoledOnly,
                                onOpenWallpaper = vm::openWallpaper,
                                onToggleFavorite = vm::toggleFavorite,
                            )
                            TayfTab.COLLECTIONS -> CollectionsScreen(
                                state = state,
                                onSelectCategory = vm::openCategory,
                                onOpenWallpaper = vm::openWallpaper,
                                onToggleFavorite = vm::toggleFavorite,
                            )
                            TayfTab.FAVORITES -> FavoritesScreen(
                                state = state,
                                onOpenWallpaper = vm::openWallpaper,
                                onToggleFavorite = vm::toggleFavorite,
                            )
                            TayfTab.SETTINGS -> SettingsScreen(
                                state = state,
                                onUpdateAutoChange = vm::updateAutoChange,
                                onRotateNow = vm::rotateNow,
                                onRefreshFeed = { vm.refresh(silent = false) },
                                onClearCache = vm::clearImageCache,
                            )
                        }
                    }

                    // Floating translucent glass bottom pill navigation
                    AnimatedVisibility(
                        visible = state.selectedWallpaper == null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        FloatingGlassNavBar(
                            current = currentTab,
                            onSelect = { tab ->
                                if (tab != TayfTab.COLLECTIONS) vm.openCategory(null)
                                currentTab = tab
                            },
                        )
                    }

                    // Full-screen wallpaper detail & preview overlay
                    AnimatedVisibility(
                        visible = state.selectedWallpaper != null,
                        enter = slideInVertically { it / 8 } + fadeIn(),
                        exit = slideOutVertically { it / 8 } + fadeOut(),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val wallpaper = state.selectedWallpaper
                        if (wallpaper != null) {
                            DetailScreen(
                                wallpaper = wallpaper,
                                isFavorite = wallpaper.id in state.favoriteIds,
                                onBack = { vm.openWallpaper(null) },
                                onToggleFavorite = { vm.toggleFavorite(wallpaper) },
                                onApply = { target, tweaks -> vm.applyWallpaper(wallpaper, target, tweaks) },
                                onSaveToGallery = { vm.saveToGallery(wallpaper) },
                            )
                        }
                    }

                    // Snackbar floating cleanly above the bottom nav / action bar
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 92.dp),
                    ) { data ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Tayf.SurfaceHigh,
                            modifier = Modifier.border(1.dp, Tayf.Stroke, RoundedCornerShape(16.dp)),
                        ) {
                            Text(
                                text = data.visuals.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Tayf.TextPrimary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }

                    state.busyMessage?.let { msg ->
                        BusyOverlay(message = msg)
                    }
                }
            }
        }
    }
}
