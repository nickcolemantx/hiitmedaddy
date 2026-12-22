package com.hiitmedaddy.data

import com.hiitmedaddy.core.model.HrSample
import com.hiitmedaddy.core.model.PhaseSegment
import com.hiitmedaddy.core.model.StepSample
import com.hiitmedaddy.core.model.Workout
import com.hiitmedaddy.core.model.WorkoutDetail
import com.hiitmedaddy.core.model.hrSummary
import com.hiitmedaddy.core.sync.WorkoutUpload
import com.hiitmedaddy.data.db.DiscardedSessionEntity
import com.hiitmedaddy.data.db.WorkoutDao
import com.hiitmedaddy.data.db.toEntity
import com.hiitmedaddy.data.db.toModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkoutRepository @Inject constructor(
    private val dao: WorkoutDao,
) {
    /** Phone finish and watch upload can arrive at the same moment; merge them one at a time. */
    private val mergeLock = Mutex()

    val workouts: Flow<List<Workout>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    val latest: Flow<Workout?> = dao.observeLatest().map { it?.toModel() }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeDetail(id: Long): Flow<WorkoutDetail?> = dao.observe(id).flatMapLatest { w ->
        if (w == null) flowOf(null)
        else combine(dao.observeSegments(id), dao.observeHr(id), dao.observeSteps(id)) { seg, hr, steps ->
            WorkoutDetail(
                workout = w.toModel(),
                segments = seg.map { it.toModel() },
                hrSamples = hr.map { it.toModel() },
                stepSamples = steps.map { it.toModel() },
            )
        }
    }

    suspend fun getDetail(id: Long): WorkoutDetail? {
        val w = dao.get(id) ?: return null
        return WorkoutDetail(
            workout = w.toModel(),
            segments = dao.getSegments(id).map { it.toModel() },
            hrSamples = dao.getHr(id).map { it.toModel() },
            stepSamples = dao.getSteps(id).map { it.toModel() },
        )
    }

    suspend fun findBySession(sessionId: String): Workout? = dao.getBySession(sessionId)?.toModel()

    /**
     * Saves a workout the phone ran. If the watch upload already arrived for this session, the
     * watch's sensor data is kept and whichever device recorded more of the timeline keeps its
     * segments (the phone wins ties: it is the primary record).
     */
    suspend fun saveFromPhone(
        workout: Workout,
        segments: List<PhaseSegment>,
        hr: List<HrSample> = emptyList(),
        steps: List<StepSample> = emptyList(),
    ): Long? = mergeLock.withLock {
        if (dao.isDiscarded(workout.sessionId)) return@withLock null
        val existing = dao.getBySession(workout.sessionId)
        if (existing == null) {
            val summary = hr.hrSummary()
            val entity = workout.copy(
                avgHr = workout.avgHr ?: summary.avg,
                maxHr = workout.maxHr ?: summary.max,
            ).toEntity().copy(id = 0)
            dao.insertFull(entity, segments.map { it.toEntity() }, hr.map { it.toEntity() }, steps.map { it.toEntity() })
        } else {
            dao.update(
                existing.copy(
                    startMs = minOf(existing.startMs, workout.startMs),
                    endMs = maxOf(existing.endMs, workout.endMs),
                    activeMs = workout.activeMs,
                    completed = workout.completed,
                ),
            )
            val current = dao.getSegments(existing.id).map { it.toModel() }
            if (segments.isNotEmpty() && segments.coverage() >= current.coverage()) {
                dao.replaceSegments(existing.id, segments.map { it.toEntity() })
            }
            existing.id
        }
    }

    /**
     * Stores what the watch recorded. Attaches it to the phone's copy of the session when there is
     * one, otherwise creates the workout from the upload (a watch-only workout).
     * Returns the workout id, or null when the user had discarded this session.
     */
    suspend fun mergeUpload(upload: WorkoutUpload): Long? = mergeLock.withLock {
        if (dao.isDiscarded(upload.sessionId)) return@withLock null
        val summary = upload.hrSamples.hrSummary()
        val existing = dao.getBySession(upload.sessionId)
        if (existing == null) {
            val workout = Workout(
                sessionId = upload.sessionId,
                presetSnapshot = upload.preset,
                startMs = upload.startWallMs,
                endMs = upload.endWallMs,
                activeMs = upload.activeMs,
                distanceMeters = upload.distanceMeters,
                steps = upload.steps,
                avgHr = summary.avg,
                maxHr = summary.max,
                calories = upload.calories,
                completed = upload.completed,
            )
            dao.insertFull(
                workout.toEntity().copy(id = 0),
                upload.segments.map { it.toEntity() },
                upload.hrSamples.map { it.toEntity() },
                upload.stepSamples.map { it.toEntity() },
            )
        } else {
            dao.replaceSamples(
                existing.copy(
                    distanceMeters = upload.distanceMeters ?: existing.distanceMeters,
                    steps = upload.steps ?: existing.steps,
                    avgHr = summary.avg ?: existing.avgHr,
                    maxHr = summary.max ?: existing.maxHr,
                    calories = upload.calories ?: existing.calories,
                ),
                upload.hrSamples.map { it.toEntity() },
                upload.stepSamples.map { it.toEntity() },
            )
            // A phone that joined late has a shorter record than the watch that started the workout.
            val current = dao.getSegments(existing.id).map { it.toModel() }
            if (upload.segments.coverage() > current.coverage()) {
                dao.replaceSegments(existing.id, upload.segments.map { it.toEntity() })
            }
            existing.id
        }
    }

    /** How much of the workout a segment list covers. */
    private fun List<PhaseSegment>.coverage(): Long = sumOf { it.durationMs }

    /** Deletes a workout and remembers its session so a late watch upload is ignored. */
    suspend fun discard(id: Long, now: Long = System.currentTimeMillis()) {
        val w = dao.get(id) ?: return
        dao.markDiscarded(DiscardedSessionEntity(w.sessionId, now))
        dao.delete(id)
    }

    suspend fun discardSession(sessionId: String, now: Long = System.currentTimeMillis()) {
        dao.markDiscarded(DiscardedSessionEntity(sessionId, now))
        dao.getBySession(sessionId)?.let { dao.delete(it.id) }
    }
}
