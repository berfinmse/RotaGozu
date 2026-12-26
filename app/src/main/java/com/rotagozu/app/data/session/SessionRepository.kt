package com.rotagozu.app.data.session

import com.rotagozu.app.data.local.AppDatabase
import com.rotagozu.app.data.local.SessionEntity
import com.rotagozu.app.domain.model.RideSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Haftalık rapor için kayıt özetleri. Yalnızca bu cihazda tutulur. */
class SessionRepository(database: AppDatabase) {

    private val dao = database.accountDao()

    fun sessionsSince(userId: String, since: Long): Flow<List<RideSession>> =
        dao.observeSessions(userId, since).map { rows ->
            rows.map {
                RideSession(
                    startedAt = it.startedAt,
                    durationMillis = it.durationMillis,
                    walkedMeters = it.walkedMeters,
                    drivenMeters = it.drivenMeters,
                    detectionCount = it.detectionCount,
                    harshBrakes = it.harshBrakes,
                    harshTurns = it.harshTurns,
                )
            }
        }

    suspend fun save(userId: String, session: RideSession) = dao.insertSession(
        SessionEntity(
            userId = userId,
            startedAt = session.startedAt,
            durationMillis = session.durationMillis,
            walkedMeters = session.walkedMeters,
            drivenMeters = session.drivenMeters,
            detectionCount = session.detectionCount,
            harshBrakes = session.harshBrakes,
            harshTurns = session.harshTurns,
        ),
    )
}
