package com.zhelearn.csustplanet.data.electricity

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import kotlinx.coroutines.flow.Flow
import kotlin.math.abs

@Entity(tableName = "dorms", indices = [Index(value = ["campus", "building", "room"], unique = true)])
internal data class Dorm(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val campus: String, val building: String, val room: String,
    val favorite: Boolean = false, val updatedAt: Long? = null, val electricity: Double? = null,
)
@Entity(tableName = "readings", foreignKeys = [ForeignKey(entity = Dorm::class, parentColumns = ["id"], childColumns = ["dormId"], onDelete = ForeignKey.CASCADE)], indices = [Index("dormId")])
internal data class Reading(@PrimaryKey(autoGenerate = true) val id: Long = 0, val dormId: Long, val time: Long, val electricity: Double)

@Dao
internal abstract class ElectricityDao {
    @Query("SELECT * FROM dorms ORDER BY id DESC") abstract fun observeDorms(): Flow<List<Dorm>>
    @Query("SELECT * FROM readings WHERE time >= :since ORDER BY time ASC, id ASC") abstract fun observeRecent(since: Long): Flow<List<Reading>>
    @Query("SELECT * FROM dorms WHERE id = :id") abstract suspend fun dorm(id: Long): Dorm?
    @Insert(onConflict = OnConflictStrategy.IGNORE) abstract suspend fun insertDorm(dorm: Dorm): Long
    @Insert abstract suspend fun insertReading(reading: Reading)
    @Query("DELETE FROM dorms WHERE id = :id") abstract suspend fun deleteDorm(id: Long)
    @Query("UPDATE dorms SET favorite = 0") abstract suspend fun clearFavorites()
    @Query("UPDATE dorms SET favorite = :favorite WHERE id = :id") abstract suspend fun setFavorite(id: Long, favorite: Boolean)
    @Query("UPDATE dorms SET updatedAt = :time, electricity = :value WHERE id = :id") abstract suspend fun updateLast(id: Long, time: Long?, value: Double?)
    @Query("DELETE FROM readings WHERE id = :recordId AND dormId = :dormId") abstract suspend fun deleteReading(recordId: Long, dormId: Long): Int
    @Query("DELETE FROM readings WHERE dormId = :id") abstract suspend fun deleteReadings(id: Long)
    @Query("SELECT COUNT(*) FROM readings WHERE dormId = :id") abstract suspend fun countReadings(id: Long): Int
    @Transaction open suspend fun toggleFavorite(id: Long) {
        val dorm = dorm(id) ?: return
        if (!dorm.favorite) clearFavorites()
        setFavorite(id, !dorm.favorite)
    }
    @Transaction open suspend fun saveReading(id: Long, value: Double, time: Long) {
        val dorm = dorm(id) ?: return
        if (dorm.electricity == null || abs(dorm.electricity - value) >= 0.001) insertReading(Reading(dormId = id, time = time, electricity = value))
        updateLast(id, time, if (dorm.electricity != null && abs(dorm.electricity - value) < 0.001) dorm.electricity else value)
    }
    @Transaction open suspend fun removeReading(dormId: Long, recordId: Long) {
        if (deleteReading(recordId, dormId) > 0 && countReadings(dormId) == 0) updateLast(dormId, null, null)
    }
    @Transaction open suspend fun clearHistory(id: Long) { deleteReadings(id); updateLast(id, null, null) }
}
@Database(entities = [Dorm::class, Reading::class], version = 1, exportSchema = true)
internal abstract class ElectricityDatabase : RoomDatabase() {
    abstract fun electricityDao(): ElectricityDao

    companion object {
        val MIGRATIONS: Array<Migration> = emptyArray()

        fun build(context: Context): ElectricityDatabase =
            Room.databaseBuilder(context, ElectricityDatabase::class.java, "electricity.db")
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
