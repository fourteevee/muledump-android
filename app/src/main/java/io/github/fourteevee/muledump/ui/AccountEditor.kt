package io.github.fourteevee.muledump.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

/** Add or edit an account. A blank password when editing keeps the saved one. */
@Composable
fun AccountEditor(
    account: AccountUi?,
    onSave: (email: String, password: String?, label: String, enabled: Boolean) -> Unit,
    onDelete: () -> Unit,
    onMove: (Int) -> Unit,
    onCancel: () -> Unit,
) {
    val key = account?.saved?.id ?: "new"
    var email by rememberSaveable(key) { mutableStateOf(account?.saved?.email.orEmpty()) }
    var password by rememberSaveable(key) { mutableStateOf("") }
    var label by rememberSaveable(key) { mutableStateOf(account?.saved?.label.orEmpty()) }
    var enabled by rememberSaveable(key) { mutableStateOf(account?.saved?.enabled ?: true) }
    var confirmDelete by rememberSaveable(key) { mutableStateOf(false) }
    val isNew = account == null
    val canSave = email.isNotBlank() && (!isNew || password.isNotEmpty())

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (isNew) "Add account" else "Edit account", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email (or Steam/Kongregate GUID)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(if (isNew) "Password" else "New password (blank keeps the saved one)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text("Nickname (optional)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Include in reloads and totals")
            }
            Switch(checked = enabled, onCheckedChange = { enabled = it })
        }
        Text(
            "The password is encrypted with a key in this device's Android Keystore and is only sent to " +
                "realmofthemadgod.com.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!isNew) {
                if (confirmDelete) {
                    TextButton(onClick = onDelete) { Text("Delete for good", color = MaterialTheme.colorScheme.error) }
                } else {
                    TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
                IconButton(onClick = { onMove(-1) }) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up") }
                IconButton(onClick = { onMove(1) }) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down") }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onCancel) { Text("Cancel") }
            Button(onClick = { onSave(email, password.ifEmpty { null }, label, enabled) }, enabled = canSave) {
                Text("Save")
            }
        }
    }
}
