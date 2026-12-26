package com.rotagozu.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.rotagozu.app.domain.model.AccessibilityProfile

/** Erişilebilirlik profili seçenekleri; tanıtım, ayarlar ve rota ekranlarında ortaktır. */
@Composable
fun ProfilePicker(
    selected: AccessibilityProfile,
    onSelect: (AccessibilityProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.selectableGroup()) {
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
