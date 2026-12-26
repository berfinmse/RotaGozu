package com.rotagozu.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotagozu.app.R
import com.rotagozu.app.domain.reward.RewardCalculator
import com.rotagozu.app.ui.appViewModel
import com.rotagozu.app.ui.components.LoadingScreen
import com.rotagozu.app.ui.components.StoredPhoto

private enum class ProfileTab(val label: String) {
    REPORTS("Bildirimlerim"),
    BADGES("Rozetler"),
    WEEKLY("Haftalık Rapor"),
}

/** Üstte hesap özeti; altta bildirimler, rozetler ve haftalık rapor sekmeleri. */
@Composable
fun ProfileScreen(
    onSignInClick: () -> Unit,
    onEditProfile: () -> Unit,
    onSettings: () -> Unit,
    onShowOnMap: (pointId: String) -> Unit,
    onEditReport: (reportId: String) -> Unit,
    viewModel: ProfileViewModel = appViewModel {
        ProfileViewModel(it.authRepository, it.profileRepository, it.obstacleRepository, it.sessionRepository)
    },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(ProfileTab.REPORTS) }
    val state = uiState ?: return LoadingScreen()

    Column(Modifier.fillMaxSize()) {
        ProfileHeader(state, onSignInClick, onEditProfile, onSettings)
        PrimaryTabRow(tab.ordinal) {
            ProfileTab.entries.forEach {
                Tab(
                    selected = it == tab,
                    onClick = { tab = it },
                    modifier = Modifier.heightIn(min = 48.dp),
                    text = { Text(it.label, maxLines = 2) },
                )
            }
        }
        when (tab) {
            ProfileTab.REPORTS -> MyReportsTab(state.reports, onShowOnMap, onEditReport, viewModel::deleteReport)
            ProfileTab.BADGES -> BadgesTab(state.summary, isSignedIn = state.user != null, onSignInClick)
            ProfileTab.WEEKLY -> WeeklyReportTab(state.weeklyReport)
        }
    }
}

@Composable
private fun ProfileHeader(
    state: ProfileUiState,
    onSignInClick: () -> Unit,
    onEditProfile: () -> Unit,
    onSettings: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(state.summary.avatarName, state.summary.avatarUrl, Modifier.size(72.dp))
        Column(Modifier.weight(1f)) {
            Text(
                state.user?.displayName ?: "Misafir",
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            if (state.user != null) {
                LevelBar(state.summary.points)
            } else {
                Text("Puan ve rozet kazanmak için giriş yap.")
                TextButton(onSignInClick) { Text("Giriş yap veya kayıt ol") }
            }
        }
        if (state.user != null) {
            IconButton(onEditProfile) { Icon(painterResource(R.drawable.ic_edit), "Profili düzenle") }
        }
        IconButton(onSettings) { Icon(painterResource(R.drawable.ic_settings), "Ayarlar") }
    }
}

@Composable
private fun LevelBar(points: Int) {
    val level = RewardCalculator.level(points)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$points puan · Seviye ${level.number}", style = MaterialTheme.typography.titleMedium)
        LinearProgressIndicator(progress = { level.progress }, modifier = Modifier.fillMaxWidth())
        Text(
            "Sonraki seviyeye ${level.pointsToNext} puan",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Yuvarlak profil fotoğrafı; fotoğraf yoksa kişi simgesi. Ad yanında yazdığı için ayrıca okunmaz. */
@Composable
fun Avatar(photoName: String?, photoUrl: String?, modifier: Modifier = Modifier) {
    if (photoName != null || photoUrl != null) {
        StoredPhoto(photoName, photoUrl, description = null, modifier.clip(CircleShape))
    } else {
        Icon(painterResource(R.drawable.ic_person), null, modifier, MaterialTheme.colorScheme.primary)
    }
}
