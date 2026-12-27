package com.example.data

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "lobby_cache")
data class LobbyCacheEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val updatedAt: Long,
    val jsonPayload: String
)

@Dao
interface LobbyCacheDao {
    @Query("SELECT * FROM lobby_cache ORDER BY dateIso DESC, updatedAt DESC")
    fun observeAll(): Flow<List<LobbyCacheEntity>>

    @Query("SELECT * FROM lobby_cache ORDER BY dateIso DESC, updatedAt DESC")
    suspend fun getAll(): List<LobbyCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LobbyCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<LobbyCacheEntity>)

    @Query("DELETE FROM lobby_cache WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM lobby_cache")
    suspend fun clearAll()
}

@Database(entities = [LobbyCacheEntity::class], version = 1, exportSchema = false)
abstract class ScrimVaultDatabase : RoomDatabase() {
    abstract fun lobbyCacheDao(): LobbyCacheDao

    companion object {
        @Volatile
        private var INSTANCE: ScrimVaultDatabase? = null

        fun getInstance(context: Context): ScrimVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ScrimVaultDatabase::class.java,
                    "scrimvault_cache.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
