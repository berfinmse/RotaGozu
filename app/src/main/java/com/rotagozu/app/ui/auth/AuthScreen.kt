package com.rotagozu.app.ui.auth

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotagozu.app.ui.appViewModel
import com.rotagozu.app.ui.components.PrimaryButton

/** Giriş ve kayıt formu. Kullanıcı giriş yapmadan da devam edebilir. */
@Composable
fun AuthScreen(
    onFinished: () -> Unit,
    viewModel: AuthViewModel = appViewModel { AuthViewModel(it.authRepository) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current

    LaunchedEffect(state.isSignedIn) {
        if (state.isSignedIn) onFinished()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(
            if (state.isRegister) "Hesap oluştur" else "Giriş yap",
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            if (viewModel.isLocalDemo) "Demo modu: hesaplar yalnızca bu cihazda saklanır."
            else "Bildirim eklemek ve doğrulamak için hesabın gerekir.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.isRegister) {
            AuthField(
                label = "Ad", value = state.name, error = state.nameError,
                onValueChange = viewModel::onNameChange,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next,
                ),
            )
        }
        AuthField(
            label = "E-posta", value = state.email, error = state.emailError,
            onValueChange = viewModel::onEmailChange,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        )
        AuthField(
            label = "Şifre", value = state.password, error = state.passwordError,
            onValueChange = viewModel::onPasswordChange,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { viewModel.submit() }),
            visualTransformation = PasswordVisualTransformation(),
        )
        state.message?.let {
            Text(
                it,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (state.isLoading) {
            LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = "İşleniyor" })
        }
        PrimaryButton(
            text = if (state.isRegister) "Kayıt ol" else "Giriş yap",
            onClick = viewModel::submit,
            enabled = !state.isLoading,
        )
        OutlinedButton(
            onClick = { activity?.let(viewModel::signInWithGoogle) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            enabled = !state.isLoading,
        ) {
            Text(if (viewModel.isLocalDemo) "Google ile devam et (demo)" else "Google ile devam et")
        }
        TextButton(viewModel::toggleRegister, Modifier.fillMaxWidth(), enabled = !state.isLoading) {
            Text(if (state.isRegister) "Zaten hesabım var" else "Hesabım yok, kayıt ol")
        }
        TextButton(onFinished, Modifier.fillMaxWidth(), enabled = !state.isLoading) {
            Text("Giriş yapmadan devam et")
        }
    }
}

@Composable
private fun AuthField(
    label: String,
    value: String,
    error: String?,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
    )
}
