package com.zhelearn.csustplanet.data.schedule

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "custom_schedule_events")
internal data class CustomScheduleEventEntity(
    @PrimaryKey val id: String,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val location: String?,
    val notes: String?,
)

@Dao
internal interface CustomScheduleEventDao {
    @Query("SELECT * FROM custom_schedule_events")
    fun observeAll(): Flow<List<CustomScheduleEventEntity>>

    @Query("SELECT * FROM custom_schedule_events WHERE id = :id")
    suspend fun findById(id: String): CustomScheduleEventEntity?

    @Insert
    suspend fun insert(event: CustomScheduleEventEntity)

    @Query("""
        UPDATE custom_schedule_events
        SET title = :title, startMillis = :startMillis, endMillis = :endMillis, location = :location, notes = :notes
        WHERE id = :id
    """)
    suspend fun update(
        id: String,
        title: String,
        startMillis: Long,
        endMillis: Long,
        location: String?,
        notes: String?,
    ): Int

    @Query("DELETE FROM custom_schedule_events WHERE id = :id")
    suspend fun delete(id: String): Int
}

@Database(entities = [CustomScheduleEventEntity::class], version = 1, exportSchema = true)
internal abstract class CustomScheduleEventDatabase : RoomDatabase() {
    abstract fun customScheduleEvents(): CustomScheduleEventDao

    companion object {
        val MIGRATIONS: Array<Migration> = emptyArray()

        fun build(context: Context): CustomScheduleEventDatabase =
            Room.databaseBuilder(context, CustomScheduleEventDatabase::class.java, "custom_schedule_events.db")
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
