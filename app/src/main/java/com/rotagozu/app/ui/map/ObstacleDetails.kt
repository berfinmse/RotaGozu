package com.rotagozu.app.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rotagozu.app.domain.model.AppUser
import com.rotagozu.app.domain.model.Obstacle
import com.rotagozu.app.domain.model.ObstacleReport
import com.rotagozu.app.domain.obstacle.VerificationStatus
import com.rotagozu.app.domain.obstacle.isVerified
import com.rotagozu.app.domain.obstacle.verificationStatusFor
import com.rotagozu.app.ui.components.StoredPhoto
import com.rotagozu.app.ui.components.formatDateTime
import com.rotagozu.app.ui.components.formatPercent

/** Pine dokununca alttan açılan panelin içeriği. */
@Composable
fun ObstacleDetails(
    obstacle: Obstacle,
    user: AppUser?,
    onVerify: (stillThere: Boolean) -> Unit,
    onSignInClick: () -> Unit,
) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            obstacle.category.label,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        obstacle.reports.find { it.hasPhoto }?.let {
            StoredPhoto(
                it.photoName, it.photoUrl, "${obstacle.category.label} fotoğrafı",
                Modifier.fillMaxWidth().height(220.dp),
            )
        }
        Text(
            "Güven skoru: ${formatPercent(obstacle.confidence)}" + if (obstacle.isVerified) " · Doğrulanmış" else "",
            style = MaterialTheme.typography.titleMedium,
        )
        // Skor yukarıda yazıyla verildiği için çubuk TalkBack'te okunmaz.
        LinearProgressIndicator(
            progress = { obstacle.confidence.toFloat() },
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        )
        VerificationSection(obstacle, user, onVerify, onSignInClick)
        HorizontalDivider()
        obstacle.reports.forEach { ReportLine(it) }
    }
}

@Composable
private fun VerificationSection(
    obstacle: Obstacle,
    user: AppUser?,
    onVerify: (Boolean) -> Unit,
    onSignInClick: () -> Unit,
) {
    val confirmations = obstacle.verifications.count { it.stillThere }
    Text("Hâlâ var mı?", style = MaterialTheme.typography.titleMedium)
    Text("$confirmations kişi \"var\", ${obstacle.verifications.size - confirmations} kişi \"artık yok\" dedi.")

    val buttonModifier = Modifier.heightIn(min = 56.dp)
    when (user?.let { obstacle.verificationStatusFor(it.uid) }) {
        null -> OutlinedButton(onSignInClick, buttonModifier.fillMaxWidth()) { Text("Yanıtlamak için giriş yap") }
        VerificationStatus.ALREADY_ANSWERED -> Text("Bu noktayı zaten yanıtladın, teşekkürler!")
        VerificationStatus.OWN_REPORT -> Text("Bu noktayı sen bildirdin; doğrulamayı diğer kullanıcılar yapar.")
        VerificationStatus.ALLOWED -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onVerify(true) }, modifier = buttonModifier.weight(1f)) { Text("Hâlâ var") }
            OutlinedButton(onClick = { onVerify(false) }, modifier = buttonModifier.weight(1f)) { Text("Artık yok") }
        }
    }
}

@Composable
private fun ReportLine(report: ObstacleReport) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text("${report.source.label} · ${report.userName}", style = MaterialTheme.typography.titleSmall)
        if (report.note.isNotEmpty()) Text(report.note)
        Text(
            formatDateTime(report.createdAt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
