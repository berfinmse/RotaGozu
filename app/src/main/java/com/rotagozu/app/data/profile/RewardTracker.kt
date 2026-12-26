package com.rotagozu.app.data.profile

import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.domain.reward.Badge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

/** Kullanıcıya kutlanacak kazanım. */
sealed interface Reward {
    data class Points(val amount: Int) : Reward
    data class NewBadge(val badge: Badge) : Reward
}

/** Oturum sahibinin katkılarını izler; puan arttığında veya rozet kazanıldığında haber verir. */
class RewardTracker(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
) {
    private val _rewards = MutableSharedFlow<Reward>(extraBufferCapacity = 10)
    val rewards: Flow<Reward> = _rewards.asSharedFlow()

    fun start(scope: CoroutineScope) {
        scope.launch {
            authRepository.currentUser.distinctUntilChangedBy { it?.uid }.collectLatest { user ->
                if (user == null) return@collectLatest
                // İlk değer mevcut durumdur, kazanım değildir.
                var lastPoints: Int? = null
                profileRepository.observe(user).distinctUntilChangedBy { it.stats }.collect { summary ->
                    val previous = lastPoints
                    lastPoints = summary.points
                    val newBadges = profileRepository.awardBadges(user.uid, summary.stats)
                    if (previous != null && summary.points > previous) {
                        _rewards.emit(Reward.Points(summary.points - previous))
                    }
                    newBadges.forEach { _rewards.emit(Reward.NewBadge(it)) }
                    if (newBadges.isNotEmpty() || (previous != null && previous != summary.points)) {
                        profileRepository.markChanged(user.uid)
                    }
                }
            }
        }
    }
}
