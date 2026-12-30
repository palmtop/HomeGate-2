package com.example.data.local

import com.example.data.model.LastRoute
import com.example.data.model.WebAppProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class WebAppRepository(private val dao: WebAppDao) {
    val apps: Flow<List<WebAppProfile>> = dao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun getById(id: Long): WebAppProfile? = dao.getById(id)?.toDomain()

    suspend fun save(profile: WebAppProfile): Long {
        val id = if (profile.id == 0L) {
            dao.insert(profile.toEntity())
        } else {
            dao.update(profile.toEntity())
            profile.id
        }
        if (profile.isDefault) {
            dao.setDefaultApp(id)
        }
        return id
    }

    suspend fun delete(id: Long) {
        dao.deleteById(id)
    }

    suspend fun toggleDefault(app: WebAppProfile) {
        if (app.isDefault) {
            dao.clearDefaultApp(app.id)
        } else {
            dao.setDefaultApp(app.id)
        }
    }

    suspend fun recordRoute(id: Long, route: LastRoute, latencyMs: Long?) {
        dao.updateRouteTelemetry(
            id = id,
            timestamp = System.currentTimeMillis(),
            route = route.name,
            latencyMs = latencyMs
        )
    }
}
