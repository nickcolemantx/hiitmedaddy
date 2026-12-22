package com.hiitmedaddy.data

import com.hiitmedaddy.core.model.DefaultPresets
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.data.db.PresetDao
import com.hiitmedaddy.data.db.toEntity
import com.hiitmedaddy.data.db.toModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PresetRepository @Inject constructor(
    private val dao: PresetDao,
) {
    val presets: Flow<List<Preset>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    fun observe(id: Long): Flow<Preset?> = dao.observe(id).map { it?.toModel() }

    suspend fun get(id: Long): Preset? = dao.get(id)?.toModel()

    suspend fun getAll(): List<Preset> = dao.getAll().map { it.toModel() }

    /** Inserts when [Preset.id] is 0, updates otherwise. Returns the id. */
    suspend fun save(preset: Preset, now: Long = System.currentTimeMillis()): Long =
        if (preset.id == 0L) {
            dao.insert(preset.copy(createdMs = now).toEntity())
        } else {
            val existing = dao.get(preset.id)
            dao.update(preset.copy(createdMs = existing?.createdMs ?: now, lastUsedMs = existing?.lastUsedMs ?: 0).toEntity())
            preset.id
        }

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun duplicate(id: Long, now: Long = System.currentTimeMillis()): Long? {
        val p = get(id) ?: return null
        return dao.insert(p.copy(id = 0, title = "${p.title} copy", createdMs = now, lastUsedMs = 0).toEntity())
    }

    suspend fun markUsed(id: Long, now: Long = System.currentTimeMillis()) = dao.markUsed(id, now)

    /** Adds the example workouts on first launch. */
    suspend fun seedIfEmpty(now: Long = System.currentTimeMillis()) {
        if (dao.count() > 0) return
        DefaultPresets.all.forEachIndexed { i, p -> dao.insert(p.copy(createdMs = now + i).toEntity()) }
    }
}
