package com.example.data.local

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
import androidx.room.Update
import com.example.data.model.LastRoute
import com.example.data.model.WebAppProfile
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "web_apps")
data class WebAppEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val url: String,
    val probeUrl: String? = null,
    val probeTimeoutMs: Int = 2000,
    val autoConnectVpn: Boolean = true,
    val allowSelfSignedTls: Boolean = false,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val lastUsedAt: Long = 0L,
    val lastRoute: String = LastRoute.NONE.name,
    val lastLatencyMs: Long? = null
)

fun WebAppEntity.toDomain(): WebAppProfile = WebAppProfile(
    id = id,
    name = name,
    url = url,
    probeUrl = probeUrl,
    probeTimeoutMs = probeTimeoutMs,
    autoConnectVpn = autoConnectVpn,
    allowSelfSignedTls = allowSelfSignedTls,
    isDefault = isDefault,
    sortOrder = sortOrder,
    lastUsedAt = lastUsedAt,
    lastRoute = runCatching { LastRoute.valueOf(lastRoute) }.getOrDefault(LastRoute.NONE),
    lastLatencyMs = lastLatencyMs
)

fun WebAppProfile.toEntity(): WebAppEntity = WebAppEntity(
    id = id,
    name = name,
    url = url,
    probeUrl = probeUrl,
    probeTimeoutMs = probeTimeoutMs,
    autoConnectVpn = autoConnectVpn,
    allowSelfSignedTls = allowSelfSignedTls,
    isDefault = isDefault,
    sortOrder = sortOrder,
    lastUsedAt = lastUsedAt,
    lastRoute = lastRoute.name,
    lastLatencyMs = lastLatencyMs
)

@Dao
interface WebAppDao {
    @Query("SELECT * FROM web_apps ORDER BY isDefault DESC, sortOrder ASC, lastUsedAt DESC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<WebAppEntity>>

    @Query("SELECT * FROM web_apps WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WebAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WebAppEntity): Long

    @Update
    suspend fun update(entity: WebAppEntity)

    @Query("DELETE FROM web_apps WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE web_apps SET isDefault = CASE WHEN id = :id THEN 1 ELSE 0 END")
    suspend fun setDefaultApp(id: Long)

    @Query("UPDATE web_apps SET isDefault = 0 WHERE id = :id")
    suspend fun clearDefaultApp(id: Long)

    @Query("UPDATE web_apps SET lastUsedAt = :timestamp, lastRoute = :route, lastLatencyMs = :latencyMs WHERE id = :id")
    suspend fun updateRouteTelemetry(id: Long, timestamp: Long, route: String, latencyMs: Long?)
}

@Database(entities = [WebAppEntity::class], version = 1, exportSchema = false)
abstract class HomeGateDatabase : RoomDatabase() {
    abstract fun webAppDao(): WebAppDao

    companion object {
        @Volatile
        private var instance: HomeGateDatabase? = null

        fun getInstance(context: Context): HomeGateDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HomeGateDatabase::class.java,
                    "homegate.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
