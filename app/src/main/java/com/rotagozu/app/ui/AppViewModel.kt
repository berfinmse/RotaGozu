package com.rotagozu.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rotagozu.app.RotaGozuApp
import com.rotagozu.app.di.AppContainer

/** Bağımlılıklarını [AppContainer]'dan alan bir ViewModel oluşturur ya da var olanı döndürür. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline create: (AppContainer) -> VM): VM {
    val container = (LocalContext.current.applicationContext as RotaGozuApp).container
    return viewModel { create(container) }
}
