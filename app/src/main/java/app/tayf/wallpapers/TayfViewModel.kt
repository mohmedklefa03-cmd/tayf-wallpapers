package app.tayf.wallpapers

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tayf.wallpapers.data.AutoChangePicker
import app.tayf.wallpapers.data.AutoChangeSettings
import app.tayf.wallpapers.data.DEFAULT_CATEGORIES
import app.tayf.wallpapers.data.Feed
import app.tayf.wallpapers.data.FeedParser
import app.tayf.wallpapers.data.FeedRepository
import app.tayf.wallpapers.data.SettingsStore
import app.tayf.wallpapers.data.Wallpaper
import app.tayf.wallpapers.data.db.FavoriteEntity
import app.tayf.wallpapers.data.db.TayfDatabase
import app.tayf.wallpapers.wallpaper.ApplyTarget
import app.tayf.wallpapers.wallpaper.HomeTweaks
import app.tayf.wallpapers.wallpaper.WallpaperApplier
import app.tayf.wallpapers.work.AutoChangeWorker
import coil.imageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

data class UiState(
    val feed: Feed = Feed(categories = DEFAULT_CATEGORIES),
    val featured: Wallpaper? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val favoriteIds: Set<String> = emptySet(),
    val favorites: List<Wallpaper> = emptyList(),
    val settings: AutoChangeSettings = AutoChangeSettings(),
    val selectedCategoryId: String? = null,
    val selectedWallpaper: Wallpaper? = null,
    val amoledOnly: Boolean = false,
    val busyMessage: String? = null,
    val snackbarMessage: String? = null,
    val cacheBytes: Long = 0L,
)

class TayfViewModel(app: Application) : AndroidViewModel(app) {

    private val feedRepo = FeedRepository(app)
    private val favoriteDao = TayfDatabase.get(app).favorites()
    private val settingsStore = SettingsStore(app)
    private val applier = WallpaperApplier(app)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val local = withContext(Dispatchers.IO) { feedRepo.loadLocal() }
            val featured = FeedParser.featured(local, LocalDate.now().toEpochDay())
            _state.update { it.copy(feed = local, featured = featured, isLoading = false) }
            recalculateCacheSize()
            refresh(silent = true)
        }
        viewModelScope.launch {
            favoriteDao.observeAll().collect { entities ->
                val list = entities.mapNotNull { runCatching { it.toWallpaper() }.getOrNull() }
                _state.update { it.copy(favorites = list, favoriteIds = list.mapTo(HashSet()) { w -> w.id }) }
            }
        }
        viewModelScope.launch {
            settingsStore.autoChange.collect { settings ->
                _state.update { it.copy(settings = settings) }
            }
        }
    }

    fun refresh(silent: Boolean = false) {
        if (_state.value.isRefreshing) return
        viewModelScope.launch {
            _state.update { it.copy(isRefreshing = !silent) }
            val result = feedRepo.load(forceNetwork = true)
            val featured = FeedParser.featured(result.feed, LocalDate.now().toEpochDay())
            _state.update { cur ->
                cur.copy(
                    feed = if (result.feed.wallpapers.isNotEmpty()) result.feed else cur.feed,
                    featured = featured ?: cur.featured,
                    isRefreshing = false,
                    isOffline = !result.fromNetwork,
                    snackbarMessage = if (!silent && !result.fromNetwork) {
                        "لا يوجد اتصال بالإنترنت — تم عرض النسخة المحفوظة"
                    } else if (!silent && result.fromNetwork) {
                        "تم تحديث القائمة (${result.feed.wallpapers.size} خلفية)"
                    } else {
                        cur.snackbarMessage
                    },
                )
            }
        }
    }

    fun toggleFavorite(w: Wallpaper) {
        viewModelScope.launch(Dispatchers.IO) {
            if (w.id in _state.value.favoriteIds) {
                favoriteDao.delete(w.id)
                _state.update { it.copy(snackbarMessage = "أُزيلت من المحفوظات") }
            } else {
                favoriteDao.insert(FavoriteEntity.from(w))
                _state.update { it.copy(snackbarMessage = "أُضيفت إلى المحفوظات") }
            }
        }
    }

    fun toggleAmoledOnly() {
        _state.update { it.copy(amoledOnly = !it.amoledOnly) }
    }

    fun openCategory(id: String?) {
        _state.update { it.copy(selectedCategoryId = id) }
    }

    fun openWallpaper(w: Wallpaper?) {
        _state.update { it.copy(selectedWallpaper = w) }
    }

    fun applyWallpaper(w: Wallpaper, target: ApplyTarget, tweaks: HomeTweaks) {
        if (_state.value.busyMessage != null) return
        viewModelScope.launch {
            _state.update { it.copy(busyMessage = "جارٍ تحميل الدقة الكاملة وتطبيق الخلفية...") }
            try {
                applier.apply(w, target, tweaks)
                recalculateCacheSize()
                _state.update {
                    it.copy(
                        busyMessage = null,
                        snackbarMessage = "تم تعيين الخلفية على ${target.label} بنجاح",
                    )
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        busyMessage = null,
                        snackbarMessage = "تعذّر تعيين الخلفية — تحقّق من الاتصال وحاول مجدداً",
                    )
                }
            }
        }
    }

    fun saveToGallery(w: Wallpaper) {
        if (_state.value.busyMessage != null) return
        viewModelScope.launch {
            _state.update { it.copy(busyMessage = "جارٍ حفظ الصورة بالدقة الكاملة...") }
            try {
                applier.saveToGallery(w)
                recalculateCacheSize()
                _state.update {
                    it.copy(
                        busyMessage = null,
                        snackbarMessage = "تم حفظ الخلفية بالدقة الكاملة في المعرض",
                    )
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        busyMessage = null,
                        snackbarMessage = "تعذّر حفظ الخلفية — تحقّق من الصلاحيات أو الاتصال",
                    )
                }
            }
        }
    }

    fun updateAutoChange(transform: (AutoChangeSettings) -> AutoChangeSettings) {
        viewModelScope.launch {
            settingsStore.update(transform)
            val updated = settingsStore.current()
            AutoChangeWorker.schedule(getApplication(), updated)
        }
    }

    fun rotateNow() {
        val cur = _state.value
        val candidates = AutoChangePicker.candidates(cur.settings, cur.feed.wallpapers, cur.favorites)
        if (candidates.isEmpty()) {
            _state.update {
                it.copy(snackbarMessage = "أضف خلفيات إلى المحفوظات أولاً أو اختر فئة من القائمة")
            }
            return
        }
        val prefs = getApplication<Application>().getSharedPreferences("auto_change", android.content.Context.MODE_PRIVATE)
        val pick = AutoChangePicker.pick(candidates, prefs.getString("last_id", null), Random(System.nanoTime()))
            ?: return
        prefs.edit().putString("last_id", pick.id).apply()
        applyWallpaper(pick, ApplyTarget.BOTH, HomeTweaks())
    }

    fun clearImageCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                app.imageLoader.memoryCache?.clear()
                File(app.cacheDir, "images").deleteRecursively()
                File(app.cacheDir, "originals").deleteRecursively()
                File(app.cacheDir, "originals").mkdirs()
            }
            recalculateCacheSize()
            _state.update { it.copy(snackbarMessage = "تم مسح ذاكرة الصور المؤقتة") }
        }
    }

    fun consumeSnackbar() {
        _state.update { it.copy(snackbarMessage = null) }
    }

    private suspend fun recalculateCacheSize() {
        val bytes = withContext(Dispatchers.IO) {
            val cache = getApplication<Application>().cacheDir
            dirSize(File(cache, "images")) + dirSize(File(cache, "originals"))
        }
        _state.update { it.copy(cacheBytes = bytes) }
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
