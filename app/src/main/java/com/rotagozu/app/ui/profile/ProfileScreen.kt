package com.rotagozu.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotagozu.app.R
import com.rotagozu.app.ui.appViewModel
import com.rotagozu.app.ui.components.LoadingScreen
import com.rotagozu.app.ui.components.PrimaryButton

/** Hesap özeti ve oturum işlemleri. Puan, rozet ve rapor sekmeleri 3. aşamada eklenecek. */
@Composable
fun ProfileScreen(
    onSignInClick: () -> Unit,
    onMyReportsClick: () -> Unit,
    viewModel: ProfileViewModel = appViewModel { ProfileViewModel(it.authRepository, it.settingsRepository) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val state = uiState ?: return LoadingScreen()
    val user = state.user

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(R.drawable.ic_person), null, Modifier.size(96.dp), MaterialTheme.colorScheme.primary)
        Text(user?.displayName ?: "Misafir", style = MaterialTheme.typography.headlineSmall)
        Text(
            user?.email ?: "Bildirim eklemek ve doğrulamak için giriş yapmalısın.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Erişilebilirlik profili", style = MaterialTheme.typography.labelLarge)
                Text(state.profile.label, style = MaterialTheme.typography.titleLarge)
                Text(state.profile.description)
            }
        }
        OutlinedButton(onMyReportsClick, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text("Bildirimlerim")
        }
        if (user == null) {
            PrimaryButton("Giriş yap veya kayıt ol", onSignInClick)
        } else {
            OutlinedButton(viewModel::signOut, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Çıkış yap")
            }
        }
    }
}
