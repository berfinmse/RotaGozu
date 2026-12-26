package com.rotagozu.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rotagozu.app.R
import com.rotagozu.app.data.profile.Reward
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

private const val VISIBLE_MILLIS = 2_500L
private const val PAUSE_MILLIS = 300L

/** Puan ya da rozet kazanıldığında kısa süre görünen kart. Art arda gelen kazanımlar sırayla gösterilir. */
@Composable
fun RewardCelebration(rewards: Flow<Reward>, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    var current by remember { mutableStateOf<Reward?>(null) }

    LaunchedEffect(rewards) {
        rewards.collect {
            current = it
            visible = true
            delay(VISIBLE_MILLIS)
            visible = false
            delay(PAUSE_MILLIS)
        }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy), initialScale = 0.6f),
        exit = fadeOut(),
    ) {
        current?.let { RewardCard(it) }
    }
}

@Composable
private fun RewardCard(reward: Reward) {
    val (title, message) = when (reward) {
        is Reward.Points -> "+${reward.amount} puan" to "Katkın için teşekkürler!"
        is Reward.NewBadge -> "Yeni rozet: ${reward.badge.label}" to "Tebrikler! Rozetin profiline eklendi."
    }
    Card(
        Modifier.padding(16.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_badge), null, Modifier.size(40.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(message)
            }
        }
    }
}
