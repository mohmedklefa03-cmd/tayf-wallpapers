package app.tayf.wallpapers.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import app.tayf.wallpapers.data.FeedJson
import app.tayf.wallpapers.data.Wallpaper
import kotlinx.coroutines.flow.Flow

/** A locally saved (hearted) wallpaper. The full metadata is kept so favorites work offline. */
@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val id: String,
    val json: String,
    val savedAt: Long,
) {
    fun toWallpaper(): Wallpaper = FeedJson.decodeFromString(Wallpaper.serializer(), json)

    companion object {
        fun from(w: Wallpaper) = FavoriteEntity(
            id = w.id,
            json = FeedJson.encodeToString(Wallpaper.serializer(), w),
            savedAt = System.currentTimeMillis(),
        )
    }
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites ORDER BY savedAt DESC")
    suspend fun getAll(): List<FavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE id = :id")
    suspend fun delete(id: String)
}

@Database(entities = [FavoriteEntity::class], version = 1, exportSchema = true)
abstract class TayfDatabase : RoomDatabase() {
    abstract fun favorites(): FavoriteDao

    companion object {
        @Volatile private var instance: TayfDatabase? = null

        fun get(context: Context): TayfDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, TayfDatabase::class.java, "tayf.db")
                .build()
                .also { instance = it }
        }
    }
}
