package com.rotagozu.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rotagozu.app.R
import com.rotagozu.app.config.RewardConfig
import com.rotagozu.app.data.profile.ProfileSummary
import com.rotagozu.app.domain.reward.Badge
import com.rotagozu.app.ui.components.EmptyState
import com.rotagozu.app.ui.components.formatDistance

/** Rozet vitrini, katkı özeti ve puan kuralları. */
@Composable
fun BadgesTab(summary: ProfileSummary, isSignedIn: Boolean, onSignInClick: () -> Unit) {
    if (!isSignedIn) {
        EmptyState(
            icon = R.drawable.ic_badge,
            title = "Rozetler seni bekliyor",
            message = "Katkılarınla puan ve rozet kazanmak için giriş yap.",
            actionLabel = "Giriş yap",
            onAction = onSignInClick,
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(Badge.entries) { BadgeRow(it, isEarned = it in summary.badges) }
        item { ContributionCard(summary) }
    }
}

@Composable
private fun BadgeRow(badge: Badge, isEarned: Boolean) {
    Card(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ic_badge),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = if (isEarned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            )
            Column(Modifier.weight(1f)) {
                Text(badge.label, style = MaterialTheme.typography.titleMedium)
                Text(badge.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // Durum yalnızca renkle değil, yazıyla da belirtilir.
            Text(if (isEarned) "Kazanıldı" else "Kilitli", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ContributionCard(summary: ProfileSummary) {
    val stats = summary.stats
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Puanların nereden geldi?", style = MaterialTheme.typography.titleMedium)
            Text("Fotoğraflı bildirim: ${stats.photoReports} × ${RewardConfig.PHOTO_REPORT_POINTS} puan")
            Text("Fotoğrafsız bildirim: ${stats.plainReports} × ${RewardConfig.PLAIN_REPORT_POINTS} puan")
            Text("Doğrulama: ${stats.verifications} × ${RewardConfig.VERIFICATION_POINTS} puan")
            Text("Yürüyüş: ${formatDistance(stats.walkedMeters)} (her km ${RewardConfig.WALKED_KM_POINTS} puan)")
        }
    }
}
