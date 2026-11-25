package com.zhelearn.csustplanet.data.physics

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.zhelearn.csustkit.ConnectionMode
import com.zhelearn.csustkit.CsustSession
import com.zhelearn.csustkit.PhysicsExperimentHelper
import com.zhelearn.csustkit.PhysicsExperimentHelperInterface
import com.zhelearn.csustplanet.data.auth.AccountCredentials
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.auth.EncryptedSessionStore
import com.zhelearn.csustplanet.data.auth.SavedSession
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
internal data class PhysicsCourse(val id: Long, val name: String, val batch: String, val teacher: String,
    val location: String, val start: Long, val end: Long, val hours: Long, val week: Long, val day: Int)
@Serializable
internal data class CachedPhysicsSchedule(val value: List<PhysicsCourse>, val cachedAt: Long)
internal data class PhysicsGrade(val item: String, val preview: Long?, val operation: Long?, val report: Long?, val total: Long)
internal class PhysicsNotLoggedIn : Exception("未登录大物实验")

internal class PhysicsRepository(context: Context, private val mode: ConnectionMode, private val auth: AuthRepository,
    private val session: Lazy<CsustSession>) {
    private val credentials = EncryptedSessionStore(context, "physics_session.preferences_pb", "csustplanet.physics.session")
    private val cache = PreferenceDataStoreFactory.create(corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(context.noBackupFilesDir, "physics_schedule.preferences_pb") })
    private val key = stringPreferencesKey("schedule")
    private var helper: PhysicsExperimentHelperInterface? = null
    private val loginClosedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val loginClosed = loginClosedEvents.asSharedFlow()
    fun loginClosed() { loginClosedEvents.tryEmit(Unit) }
    val cachedSchedule = cache.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map {
        try { it[key]?.let { raw -> Json.decodeFromString<CachedPhysicsSchedule>(raw) } }
        catch (_: SerializationException) { null }
    }
    suspend fun savedCredentials() = withContext(Dispatchers.IO) { credentials.read()?.credentials }
    suspend fun login(username: String, password: String) {
        if (helper == null) {
            auth.exportCookies()
            val chosenMode = if (mode == ConnectionMode.WEB_VPN && auth.state.value.account != null) mode else ConnectionMode.DIRECT
            helper = PhysicsExperimentHelper(chosenMode, session.value)
        }
        helper!!.login(username, password)
        withContext(Dispatchers.IO) { credentials.write(SavedSession(AccountCredentials(username, password), emptyList())) }
    }
    suspend fun refreshSchedule(): CachedPhysicsSchedule {
        val data = (helper ?: throw PhysicsNotLoggedIn()).getCourses().map {
            PhysicsCourse(it.id, it.name, it.batch, it.teacher, it.location, it.startTime.toEpochMilli(),
                it.endTime.toEpochMilli(), it.classHours, it.week, it.dayOfWeek.value.toInt())
        }
        val result = CachedPhysicsSchedule(data, System.currentTimeMillis())
        try { cache.edit { it[key] = Json.encodeToString(result) } } catch (_: IOException) { }
        return result
    }
    suspend fun grades(): List<PhysicsGrade> = (helper ?: throw PhysicsNotLoggedIn()).getCourseGrades().map {
        PhysicsGrade(it.itemName, it.previewGrade, it.operationGrade, it.reportGrade, it.totalGrade)
    }
}
