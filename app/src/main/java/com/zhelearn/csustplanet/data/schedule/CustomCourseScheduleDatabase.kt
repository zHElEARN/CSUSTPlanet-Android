package com.zhelearn.csustplanet.data.schedule

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json

@Entity(tableName = "custom_course_schedules")
internal data class CustomScheduleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val startDate: String,
    val weekCount: Int,
    val remarks: String,
    val createdAt: Long,
)

@Entity(
    tableName = "custom_courses",
    foreignKeys = [ForeignKey(
        entity = CustomScheduleEntity::class,
        parentColumns = ["id"],
        childColumns = ["scheduleId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("scheduleId")],
)
internal data class CustomCourseEntity(
    @PrimaryKey val id: String,
    val scheduleId: String,
    val name: String,
    val teacher: String?,
    val groupName: String?,
)

@Entity(
    tableName = "custom_sessions",
    foreignKeys = [ForeignKey(
        entity = CustomCourseEntity::class,
        parentColumns = ["id"],
        childColumns = ["courseId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("courseId")],
)
internal data class CustomSessionEntity(
    @PrimaryKey val id: String,
    val courseId: String,
    val day: Int,
    val startSection: Int,
    val endSection: Int,
    val classroom: String?,
    val weeks: SessionWeeks,
)

internal data class SessionWeeks(val values: List<Int>)

internal class SessionWeeksConverter {
    @TypeConverter
    fun encode(weeks: SessionWeeks): String = Json.encodeToString(weeks.values)

    @TypeConverter
    fun decode(weeks: String): SessionWeeks = SessionWeeks(Json.decodeFromString(weeks))
}

internal data class CustomCourseRecord(
    @Embedded val course: CustomCourseEntity,
    @Relation(parentColumn = "id", entityColumn = "courseId") val sessions: List<CustomSessionEntity>,
)

internal data class CustomScheduleRecord(
    @Embedded val schedule: CustomScheduleEntity,
    @Relation(parentColumn = "id", entityColumn = "scheduleId", entity = CustomCourseEntity::class)
    val courses: List<CustomCourseRecord>,
)

@Dao
internal interface CustomCourseScheduleDao {
    @Transaction
    @Query("SELECT * FROM custom_course_schedules")
    fun observeSchedules(): Flow<List<CustomScheduleRecord>>

    @Transaction
    @Query("SELECT * FROM custom_course_schedules WHERE id = :id")
    fun observeSchedule(id: String): Flow<CustomScheduleRecord?>

    @Query("SELECT EXISTS(SELECT 1 FROM custom_course_schedules WHERE id = :id)")
    suspend fun containsSchedule(id: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM custom_courses WHERE id = :courseId AND scheduleId = :scheduleId)")
    suspend fun containsCourse(scheduleId: String, courseId: String): Boolean

    @Query("SELECT * FROM custom_courses WHERE scheduleId = :scheduleId AND name = :name")
    suspend fun findCoursesByName(scheduleId: String, name: String): List<CustomCourseEntity>

    @Query("""
        SELECT * FROM custom_sessions
        WHERE courseId IN (:courseIds) AND day = :day AND startSection = :start AND endSection = :end
    """)
    suspend fun findSessions(courseIds: List<String>, day: Int, start: Int, end: Int): List<CustomSessionEntity>

    @Insert
    suspend fun insertSchedule(schedule: CustomScheduleEntity)

    @Insert
    suspend fun insertCourses(courses: List<CustomCourseEntity>)

    @Insert
    suspend fun insertSessions(sessions: List<CustomSessionEntity>)

    @Query("UPDATE custom_course_schedules SET name = :name, startDate = :startDate, weekCount = :weekCount, remarks = :remarks WHERE id = :id")
    suspend fun updateSchedule(id: String, name: String, startDate: String, weekCount: Int, remarks: String): Int

    @Query("UPDATE custom_courses SET name = :name, teacher = :teacher, groupName = :groupName WHERE id = :courseId AND scheduleId = :scheduleId")
    suspend fun updateCourse(scheduleId: String, courseId: String, name: String, teacher: String?, groupName: String?): Int

    @Query("""
        UPDATE custom_sessions
        SET day = :day, startSection = :start, endSection = :end, classroom = :classroom, weeks = :weeks
        WHERE id = :sessionId AND courseId = :courseId
    """)
    suspend fun updateSession(
        courseId: String,
        sessionId: String,
        day: Int,
        start: Int,
        end: Int,
        classroom: String?,
        weeks: SessionWeeks,
    ): Int

    @Query("DELETE FROM custom_course_schedules WHERE id = :id")
    suspend fun deleteSchedule(id: String)

    @Query("DELETE FROM custom_courses WHERE id = :courseId AND scheduleId = :scheduleId")
    suspend fun deleteCourse(scheduleId: String, courseId: String)

    @Query("DELETE FROM custom_sessions WHERE id = :sessionId AND courseId = :courseId")
    suspend fun deleteSession(courseId: String, sessionId: String)
}

@Database(
    entities = [CustomScheduleEntity::class, CustomCourseEntity::class, CustomSessionEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(SessionWeeksConverter::class)
internal abstract class CustomCourseScheduleDatabase : RoomDatabase() {
    abstract fun schedules(): CustomCourseScheduleDao

    companion object {
        val MIGRATIONS: Array<Migration> = emptyArray()

        fun build(context: Context): CustomCourseScheduleDatabase =
            Room.databaseBuilder(context, CustomCourseScheduleDatabase::class.java, "custom_course_schedules.db")
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
