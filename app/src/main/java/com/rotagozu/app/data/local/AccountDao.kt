package com.rotagozu.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {

    @Query("SELECT * FROM profiles WHERE userId = :userId")
    fun observeProfile(userId: String): Flow<ProfileEntity?>

    @Query("SELECT * FROM profiles WHERE userId = :userId")
    suspend fun findProfile(userId: String): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProfileIfMissing(profile: ProfileEntity)

    @Update
    suspend fun updateProfile(profile: ProfileEntity)

    @Query("UPDATE profiles SET walkedMeters = walkedMeters + :meters, pending = 1 WHERE userId = :userId")
    suspend fun addWalkedMeters(userId: String, meters: Double)

    @Query("UPDATE profiles SET pending = 1 WHERE userId = :userId")
    suspend fun markProfilePending(userId: String)

    @Query("SELECT * FROM earned_badges WHERE userId = :userId ORDER BY earnedAt")
    fun observeBadges(userId: String): Flow<List<EarnedBadgeEntity>>

    /** Rozet zaten kazanılmışsa -1 döndürür. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBadge(badge: EarnedBadgeEntity): Long

    @Insert
    suspend fun insertSession(session: SessionEntity)

    @Query("SELECT * FROM sessions WHERE userId = :userId AND startedAt >= :since")
    fun observeSessions(userId: String, since: Long): Flow<List<SessionEntity>>
}
