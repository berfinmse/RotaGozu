package com.rotagozu.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.obstacle.ObstacleRepository
import com.rotagozu.app.data.profile.ProfileRepository
import com.rotagozu.app.data.profile.ProfileSummary
import com.rotagozu.app.data.session.SessionRepository
import com.rotagozu.app.domain.model.AppUser
import com.rotagozu.app.domain.model.GuestUser
import com.rotagozu.app.domain.model.ObstacleReport
import com.rotagozu.app.domain.report.WeeklyReport
import com.rotagozu.app.domain.report.WeeklyReportCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class ProfileUiState(
    /** Oturum açılmamışsa null; o zaman misafir kayıtları gösterilir. */
    val user: AppUser?,
    val summary: ProfileSummary,
    /** En yeniden eskiye. */
    val reports: List<ObstacleReport>,
    val weeklyReport: WeeklyReport,
)

class ProfileViewModel(
    authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val obstacleRepository: ObstacleRepository,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    /** Veriler yüklenene kadar null. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ProfileUiState?> = authRepository.currentUser
        .flatMapLatest { observe(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun observe(user: AppUser?) = (user ?: GuestUser).let { owner ->
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val weekStart = today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
        combine(
            profileRepository.observe(owner),
            obstacleRepository.obstacles,
            sessionRepository.sessionsSince(owner.uid, weekStart),
        ) { summary, obstacles, sessions ->
            val reports = obstacles.flatMap { it.reports }
                .filter { it.userId == owner.uid }
                .sortedByDescending { it.createdAt }
            ProfileUiState(
                user = user,
                summary = summary,
                reports = reports,
                weeklyReport = WeeklyReportCalculator.calculate(sessions, reports, today, zone),
            )
        }
    }

    fun deleteReport(report: ObstacleReport) {
        viewModelScope.launch { obstacleRepository.deleteReport(report.id, report.userId) }
    }
}
