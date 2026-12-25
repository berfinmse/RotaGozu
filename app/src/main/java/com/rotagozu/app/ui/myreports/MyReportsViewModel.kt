package com.rotagozu.app.ui.myreports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.obstacle.ObstacleRepository
import com.rotagozu.app.domain.model.GuestUser
import com.rotagozu.app.domain.model.ObstacleReport
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Kullanıcının bildirimleri ve sensör tespitleri; oturum yoksa misafir kayıtları. */
class MyReportsViewModel(
    private val obstacleRepository: ObstacleRepository,
    authRepository: AuthRepository,
) : ViewModel() {

    /** En yeniden eskiye; yüklenene kadar null. */
    val reports: StateFlow<List<ObstacleReport>?> =
        combine(obstacleRepository.obstacles, authRepository.currentUser) { obstacles, user ->
            val userId = (user ?: GuestUser).uid
            obstacles.flatMap { it.reports }
                .filter { it.userId == userId }
                .sortedByDescending { it.createdAt }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(report: ObstacleReport) {
        viewModelScope.launch { obstacleRepository.deleteReport(report.id, report.userId) }
    }
}
