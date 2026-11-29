package com.zhelearn.csustplanet.data.chaoxing

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import com.zhelearn.csustkit.ChaoxingAssignment
import com.zhelearn.csustkit.ChaoxingAssignmentStatus
import com.zhelearn.csustkit.ChaoxingHelperInterface
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.cache.Cached
import com.zhelearn.csustplanet.data.cache.cacheKey
import com.zhelearn.csustplanet.data.cache.observeCached
import com.zhelearn.csustplanet.data.cache.writeCached
import java.io.File
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

internal class ChaoxingAssignmentsRepository(
    context: Context,
    private val auth: AuthRepository,
    chaoxing: Lazy<ChaoxingHelperInterface>,
    private val onAssignmentsSaved: suspend () -> Unit,
) {
    private val chaoxing by chaoxing
    private val refreshMutex = Mutex()
    private val cacheFile = File(context.noBackupFilesDir, "chaoxing_assignments.preferences_pb")
    private val cache = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { cacheFile },
    )
    private val assignmentsKey = cacheKey("assignments")

    val cachedAssignments: Flow<Cached<List<ChaoxingAssignment>>?> =
        cache.observeCached<List<CachedAssignment>>(assignmentsKey).map restore@{ cached ->
            if (cached == null) return@restore null
            val assignments = cached.value.map { it.restoreOrNull() ?: return@restore null }
            Cached(assignments, cached.cachedAt)
        }

    suspend fun refreshAssignments() = withContext(Dispatchers.IO) {
        refreshMutex.withLock {
            val assignments = auth.withChaoxingSession { chaoxing.getAssignments() }
            cache.writeCached(assignmentsKey, assignments.map(::CachedAssignment))
        }
        onAssignmentsSaved()
    }
}

@Serializable
private data class CachedAssignment(
    val title: String,
    val courseName: String,
    val status: CachedStatus,
    val deadline: String?,
    val iconUrl: String,
    val detailUrl: String,
) {
    constructor(assignment: ChaoxingAssignment) : this(
        title = assignment.title,
        courseName = assignment.courseName,
        status = assignment.status.toCachedStatus(),
        deadline = assignment.deadline?.toString(),
        iconUrl = assignment.iconUrl,
        detailUrl = assignment.detailUrl,
    )

    fun restoreOrNull(): ChaoxingAssignment? {
        val parsedDeadline = try {
            deadline?.let(Instant::parse)
        } catch (_: DateTimeParseException) {
            return null
        }
        return ChaoxingAssignment(
            title = title,
            courseName = courseName,
            status = status.toBindingStatus(),
            deadline = parsedDeadline,
            iconUrl = iconUrl,
            detailUrl = detailUrl,
        )
    }
}

@Serializable
private sealed interface CachedStatus {
    @Serializable
    @SerialName("unsubmitted")
    data object Unsubmitted : CachedStatus

    @Serializable
    @SerialName("pendingReview")
    data object PendingReview : CachedStatus

    @Serializable
    @SerialName("completed")
    data object Completed : CachedStatus

    @Serializable
    @SerialName("pendingPeerReview")
    data object PendingPeerReview : CachedStatus

    @Serializable
    @SerialName("peerReviewed")
    data object PeerReviewed : CachedStatus

    @Serializable
    @SerialName("custom")
    data class Custom(val name: String) : CachedStatus
}

private fun ChaoxingAssignmentStatus.toCachedStatus(): CachedStatus = when (this) {
    ChaoxingAssignmentStatus.Unsubmitted -> CachedStatus.Unsubmitted
    ChaoxingAssignmentStatus.PendingReview -> CachedStatus.PendingReview
    ChaoxingAssignmentStatus.Completed -> CachedStatus.Completed
    ChaoxingAssignmentStatus.PendingPeerReview -> CachedStatus.PendingPeerReview
    ChaoxingAssignmentStatus.PeerReviewed -> CachedStatus.PeerReviewed
    is ChaoxingAssignmentStatus.Custom -> CachedStatus.Custom(name)
}

private fun CachedStatus.toBindingStatus(): ChaoxingAssignmentStatus = when (this) {
    CachedStatus.Unsubmitted -> ChaoxingAssignmentStatus.Unsubmitted
    CachedStatus.PendingReview -> ChaoxingAssignmentStatus.PendingReview
    CachedStatus.Completed -> ChaoxingAssignmentStatus.Completed
    CachedStatus.PendingPeerReview -> ChaoxingAssignmentStatus.PendingPeerReview
    CachedStatus.PeerReviewed -> ChaoxingAssignmentStatus.PeerReviewed
    is CachedStatus.Custom -> ChaoxingAssignmentStatus.Custom(name)
}
