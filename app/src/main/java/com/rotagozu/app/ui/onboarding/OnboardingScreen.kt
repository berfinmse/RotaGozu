package com.rotagozu.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotagozu.app.R
import com.rotagozu.app.domain.model.AccessibilityProfile
import com.rotagozu.app.ui.appViewModel
import com.rotagozu.app.ui.components.PrimaryButton
import com.rotagozu.app.ui.recordingPermissions
import kotlinx.coroutines.launch

private const val PAGE_COUNT = 3

/** İlk açılıştaki üç sayfa: tanıtım, izinler, erişilebilirlik profili. */
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = appViewModel { OnboardingViewModel(it.settingsRepository) },
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == PAGE_COUNT - 1

    BackHandler(enabled = pagerState.currentPage > 0) {
        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
    }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        HorizontalPager(pagerState, Modifier.weight(1f)) { page ->
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (page) {
                    0 -> IntroPage()
                    1 -> PermissionsPage()
                    2 -> ProfilePage(profile, viewModel::selectProfile)
                }
            }
        }
        Text(
            "${pagerState.currentPage + 1} / $PAGE_COUNT",
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PrimaryButton(
            text = if (isLastPage) "Başla" else "Devam",
            onClick = {
                if (isLastPage) viewModel.complete(onFinished)
                else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
            },
        )
    }
}

@Composable
private fun PageHeader(@DrawableRes icon: Int, title: String, message: String) {
    Icon(painterResource(icon), null, Modifier.size(80.dp), MaterialTheme.colorScheme.primary)
    Text(
        title,
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
    )
    Text(
        message,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun IntroPage() = PageHeader(
    icon = R.drawable.ic_location,
    title = "Yolun gözü sende",
    message = "RotaGözü, yürürken veya araçtayken bozuk zeminleri telefonunun sensörleriyle " +
        "algılar. Amacı, herkesin kendine uygun ve güvenli rotayı bulmasıdır.",
)

@Composable
private fun PermissionsPage() {
    var requested by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { requested = true }

    PageHeader(
        icon = R.drawable.ic_warning,
        title = "Hangi izinler, neden?",
        message = "İzinleri şimdi verebilir ya da ilgili özelliği kullanırken seçebilirsin.",
    )
    PermissionRow("Konum", "Algılanan engelin yerini belirlemek ve mesafeyi ölçmek için")
    PermissionRow("Fiziksel aktivite", "Araçtan inip yürümeye başladığını anlamak için")
    PermissionRow("Bildirim", "Kayıt sürerken durumu göstermek ve durdurabilmen için")
    PermissionRow("Kamera", "Yalnızca fotoğraflı bildirim eklerken, o anda sorulur")
    OutlinedButton(
        onClick = { launcher.launch(recordingPermissions) },
        modifier = Modifier.heightIn(min = 48.dp),
        enabled = !requested,
    ) {
        Text(if (requested) "Seçimin kaydedildi" else "İzinleri ver")
    }
}

@Composable
private fun PermissionRow(name: String, reason: String) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(name, style = MaterialTheme.typography.titleMedium)
        Text(reason, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProfilePage(selected: AccessibilityProfile, onSelect: (AccessibilityProfile) -> Unit) {
    PageHeader(
        icon = R.drawable.ic_person,
        title = "Nasıl yol alıyorsun?",
        message = "Rota önerileri seçtiğin profile göre hazırlanacak.",
    )
    Column(Modifier.selectableGroup()) {
        AccessibilityProfile.entries.forEach { profile ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .selectable(profile == selected, role = Role.RadioButton) { onSelect(profile) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadioButton(selected = profile == selected, onClick = null)
                Column {
                    Text(profile.label, style = MaterialTheme.typography.titleMedium)
                    Text(profile.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
