package com.rotagozu.app.ui.myreports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotagozu.app.R
import com.rotagozu.app.domain.model.ObstacleReport
import com.rotagozu.app.ui.appViewModel
import com.rotagozu.app.ui.components.EmptyState
import com.rotagozu.app.ui.components.LoadingScreen
import com.rotagozu.app.ui.components.ReportPhoto
import com.rotagozu.app.ui.components.ScreenHeader
import com.rotagozu.app.ui.components.formatDateTime

/** Kullanıcının kendi kayıtlarını görüp düzenlediği ve sildiği ekran. */
@Composable
fun MyReportsScreen(
    onBack: () -> Unit,
    onShowOnMap: (pointId: String) -> Unit,
    onEdit: (reportId: String) -> Unit,
    viewModel: MyReportsViewModel = appViewModel { MyReportsViewModel(it.obstacleRepository, it.authRepository) },
) {
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<ObstacleReport?>(null) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Bildirimlerim", onBack)
        val items = reports
        when {
            items == null -> LoadingScreen()
            items.isEmpty() -> EmptyState(
                icon = R.drawable.ic_location,
                title = "Henüz kaydın yok",
                message = "Haritadaki + düğmesiyle engel bildirebilir ya da Kayıt sekmesinden yolunu ölçebilirsin.",
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items, key = { it.id }) { report ->
                    ReportCard(
                        report = report,
                        onShowOnMap = { onShowOnMap(report.pointId) },
                        onEdit = { onEdit(report.id) },
                        onDelete = { toDelete = report },
                    )
                }
            }
        }
    }

    toDelete?.let { report ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Kayıt silinsin mi?") },
            text = { Text("Varsa fotoğrafı da silinir. Bu işlem geri alınamaz.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(report)
                    toDelete = null
                }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun ReportCard(
    report: ObstacleReport,
    onShowOnMap: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                report.photoName?.let { ReportPhoto(it, "${report.category.label} fotoğrafı", Modifier.size(72.dp)) }
                Column {
                    Text(report.category.label, style = MaterialTheme.typography.titleMedium)
                    Text("${report.source.label} · ${formatDateTime(report.createdAt)}")
                    if (report.note.isNotEmpty()) Text(report.note)
                }
            }
            FlowRow {
                TextButton(onShowOnMap) { Text("Haritada göster") }
                TextButton(onEdit) { Text("Düzenle") }
                TextButton(onDelete) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
