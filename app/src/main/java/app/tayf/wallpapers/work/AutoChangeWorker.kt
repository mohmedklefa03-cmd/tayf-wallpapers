package app.tayf.wallpapers.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.tayf.wallpapers.data.AutoChangePicker
import app.tayf.wallpapers.data.AutoChangeSettings
import app.tayf.wallpapers.data.AutoInterval
import app.tayf.wallpapers.data.FeedRepository
import app.tayf.wallpapers.data.SettingsStore
import app.tayf.wallpapers.data.db.TayfDatabase
import app.tayf.wallpapers.wallpaper.ApplyTarget
import app.tayf.wallpapers.wallpaper.WallpaperApplier
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** Rotates the wallpaper (home + lock) from favorites or a chosen category. */
class AutoChangeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val settings = SettingsStore(ctx).current()
        if (settings.interval == AutoInterval.OFF) return Result.success()

        val feed = FeedRepository(ctx).load(forceNetwork = true).feed
        val favorites = TayfDatabase.get(ctx).favorites().getAll().map { it.toWallpaper() }
        val prefs = ctx.getSharedPreferences("auto_change", Context.MODE_PRIVATE)
        val pick = AutoChangePicker.pick(
            AutoChangePicker.candidates(settings, feed.wallpapers, favorites),
            prefs.getString("last_id", null),
            Random(System.nanoTime()),
        ) ?: return Result.success()

        return try {
            WallpaperApplier(ctx).apply(pick, ApplyTarget.BOTH)
            prefs.edit().putString("last_id", pick.id).apply()
            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val UNIQUE = "tayf-auto-change"

        fun schedule(context: Context, s: AutoChangeSettings) {
            val wm = WorkManager.getInstance(context)
            if (s.interval == AutoInterval.OFF) {
                wm.cancelUniqueWork(UNIQUE)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (s.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
            val req = PeriodicWorkRequestBuilder<AutoChangeWorker>(s.interval.hours, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
