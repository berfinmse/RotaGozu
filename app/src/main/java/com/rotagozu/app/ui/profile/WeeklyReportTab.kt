package com.rotagozu.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rotagozu.app.R
import com.rotagozu.app.domain.report.DailyDistance
import com.rotagozu.app.domain.report.WeeklyReport
import com.rotagozu.app.ui.components.EmptyState
import com.rotagozu.app.ui.components.StatCard
import com.rotagozu.app.ui.components.TurkishLocale
import com.rotagozu.app.ui.components.formatDistance
import java.time.format.DateTimeFormatter

private val SHORT_DAY = DateTimeFormatter.ofPattern("EEE", TurkishLocale)
private val LONG_DAY = DateTimeFormatter.ofPattern("d MMMM EEEE", TurkishLocale)

/** Son yedi günün istatistik kartları ve günlük mesafe grafiği. */
@Composable
fun WeeklyReportTab(report: WeeklyReport) {
    if (report.totalMeters == 0.0 && report.detectionCount == 0 && report.topCategory == null) {
        EmptyState(
            icon = R.drawable.ic_record,
            title = "Bu hafta kayıt yok",
            message = "Kayıt sekmesinden yolunu ölçtüğünde haftalık raporun burada oluşur.",
        )
        return
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatRow(
            "Toplam mesafe" to formatDistance(report.totalMeters),
            "Tespit" to report.detectionCount.toString(),
        )
        StatRow(
            "Yürüyüş" to formatDistance(report.walkedMeters),
            "Araç" to formatDistance(report.drivenMeters),
        )
        DistanceChart(report.days)
        StatCard("En sık engel türün", report.topCategory?.label ?: "Türü belirtilmiş kayıt yok", Modifier.fillMaxWidth())
        DrivingCard(report)
    }
}

@Composable
private fun StatRow(first: Pair<String, String>, second: Pair<String, String>) {
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(first, second).forEach { (label, value) ->
            StatCard(label, value, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** Günlük mesafe çubukları. Dokunulan günün tam değeri başlığın altında yazar. */
@Composable
private fun DistanceChart(days: List<DailyDistance>) {
    var selectedIndex by rememberSaveable { mutableIntStateOf(days.lastIndex) }
    val selected = days[selectedIndex]
    val longest = days.maxOf { it.meters }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Günlük mesafe", style = MaterialTheme.typography.labelLarge)
            Text(
                "${LONG_DAY.format(selected.date)}: ${formatDistance(selected.meters)}",
                Modifier.padding(bottom = 12.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(Modifier.fillMaxWidth().height(140.dp)) {
                days.forEachIndexed { index, day ->
                    DayBar(
                        day = day,
                        ratio = if (longest > 0) (day.meters / longest).toFloat() else 0f,
                        isSelected = index == selectedIndex,
                        onClick = { selectedIndex = index },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            HorizontalDivider()
            Row {
                days.forEachIndexed { index, day ->
                    Text(
                        SHORT_DAY.format(day.date),
                        // Günün adı çubuğun açıklamasında zaten okunur.
                        Modifier.weight(1f).padding(top = 4.dp).clearAndSetSemantics {},
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (index == selectedIndex) FontWeight.Bold else null,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun DayBar(
    day: DailyDistance,
    ratio: Float,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Dokunma alanı çubuktan büyüktür: sütunun tamamı seçilebilir.
    Box(
        modifier
            .fillMaxHeight()
            .selectable(isSelected, onClick = onClick)
            .semantics { contentDescription = "${LONG_DAY.format(day.date)}, ${formatDistance(day.meters)}" },
        contentAlignment = Alignment.BottomCenter,
    ) {
        val color = MaterialTheme.colorScheme.primary
        Box(
            Modifier
                .width(20.dp)
                .fillMaxHeight(ratio)
                .background(
                    if (isSelected) color else color.copy(alpha = 0.55f),
                    RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                ),
        )
    }
}

@Composable
private fun DrivingCard(report: WeeklyReport) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Sürüş skoru", style = MaterialTheme.typography.labelLarge)
            val score = report.drivingScore
            if (score == null) {
                Text("Bu hafta araçla kayıt yapmadın.")
            } else {
                Text("$score / 100", style = MaterialTheme.typography.headlineSmall)
                LinearProgressIndicator(progress = { score / 100f }, modifier = Modifier.fillMaxWidth())
                Text("Sert fren: ${report.harshBrakes} · Sert viraj: ${report.harshTurns}")
            }
        }
    }
}
