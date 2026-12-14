package moe.shizuku.manager.dhizuku

import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.rosan.dhizuku.api.Dhizuku
import com.rosan.dhizuku.api.DhizukuRequestPermissionListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.ui.compose.ShizukuLazyScaffold
import kotlin.coroutines.resume

@Composable
internal fun DhizukuScreen() {
    val context = LocalContext.current
    val freezer = remember(context) { AppFreezer(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<FreezeState?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    var confirmApp by remember { mutableStateOf<FreezableApp?>(null) }

    fun update(
        @StringRes failure: Int = R.string.dhizuku_load_failed,
        action: suspend () -> Boolean = { true }
    ) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try {
                val result = try {
                    action()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("DhizukuScreen", "Dhizuku action failed", e)
                    false
                }
                withContext(Dispatchers.IO) { freezer.load() }.also { state = it }
                if (!result) message = failure
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("DhizukuScreen", "Could not update app freezing status", e)
                state = null
                message = failure
            } finally {
                busy = false
            }
        }
    }

    fun setFrozen(app: FreezableApp, frozen: Boolean) {
        update(R.string.dhizuku_change_failed) {
            withContext(Dispatchers.IO) { freezer.setFrozen(app.packageName, frozen) }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { update() }

    val access = state?.access
    val canFreeze = access == FreezeAccess.DHIZUKU || access == FreezeAccess.DEVICE_OWNER ||
        access == FreezeAccess.PROFILE_OWNER
    val accessStatus = when (access) {
        null -> if (message == null) R.string.dhizuku_checking else R.string.dhizuku_load_failed
        FreezeAccess.UNAVAILABLE -> R.string.dhizuku_unavailable
        FreezeAccess.REQUEST_PERMISSION -> R.string.dhizuku_needs_permission
        FreezeAccess.DHIZUKU -> R.string.dhizuku_connected
        FreezeAccess.DEVICE_OWNER -> R.string.dhizuku_device_owner
        FreezeAccess.PROFILE_OWNER -> R.string.dhizuku_profile_owner
    }
    val search = query.trim()
    val apps = state?.apps.orEmpty().filter {
        it.label.contains(search, ignoreCase = true) || it.packageName.contains(search, ignoreCase = true)
    }

    ShizukuLazyScaffold(
        title = stringResource(R.string.dhizuku_tab),
        modifier = Modifier.imePadding(),
        bottomInset = 80.dp,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        actions = {
            IconButton(onClick = { update() }, enabled = !busy) {
                Icon(Icons.Rounded.Refresh, stringResource(R.string.dhizuku_refresh))
            }
        }
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                if (canFreeze) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(accessStatus),
                            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(onClick = { showSetup = true }) {
                            Text(stringResource(R.string.dhizuku_setup_title))
                        }
                    }
                } else {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.dhizuku_access_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(stringResource(accessStatus))
                        if (access == FreezeAccess.REQUEST_PERMISSION) {
                            Button(
                                onClick = {
                                    update(R.string.dhizuku_permission_failed) { requestDhizukuPermission() }
                                },
                                enabled = !busy
                            ) { Text(stringResource(R.string.dhizuku_authorize)) }
                        }
                        TextButton(onClick = { showSetup = true }) {
                            Text(stringResource(R.string.dhizuku_setup_title))
                        }
                    }
                }
            }
        }
        if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        message?.takeIf { state != null }?.let { error ->
            item { Text(stringResource(error), color = MaterialTheme.colorScheme.error) }
        }
        if (canFreeze) {
            item {
                Text(stringResource(R.string.dhizuku_apps_title), style = MaterialTheme.typography.titleLarge)
            }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.dhizuku_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (apps.isEmpty()) item { Text(stringResource(R.string.dhizuku_empty)) }
            items(apps, key = { it.packageName }) { app ->
                FreezeAppRow(app = app, enabled = !busy) {
                    if (app.frozen) setFrozen(app, false) else confirmApp = app
                }
            }
        }
    }

    if (showSetup) {
        FreezeSetupDialog(freezer = freezer, onDismiss = { showSetup = false })
    }
    confirmApp?.let { app ->
        AlertDialog(
            onDismissRequest = { confirmApp = null },
            title = { Text(stringResource(R.string.dhizuku_freeze)) },
            text = { Text(stringResource(R.string.dhizuku_confirm, app.label)) },
            confirmButton = {
                Button(onClick = {
                    confirmApp = null
                    setFrozen(app, true)
                }) { Text(stringResource(R.string.dhizuku_freeze)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmApp = null }) { Text(stringResource(android.R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun FreezeAppRow(app: FreezableApp, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (app.frozen) colors.tertiaryContainer else colors.surfaceContainerLow,
        contentColor = if (app.frozen) colors.onTertiaryContainer else colors.onSurface
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = app.label,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (app.isSystemApp) {
                        VerticalDivider(
                            modifier = Modifier.height(10.dp),
                            color = colors.outlineVariant
                        )
                        Text(
                            text = stringResource(R.string.dhizuku_system_app),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(onClick = onClick, enabled = enabled) {
                Text(stringResource(if (app.frozen) R.string.dhizuku_thaw else R.string.dhizuku_freeze))
            }
        }
    }
}

private suspend fun requestDhizukuPermission(): Boolean = suspendCancellableCoroutine { continuation ->
    Dhizuku.requestPermission(object : DhizukuRequestPermissionListener() {
        override fun onRequestPermission(grantResult: Int) {
            continuation.resume(grantResult == PackageManager.PERMISSION_GRANTED)
        }
    })
}

@Composable
private fun FreezeSetupDialog(freezer: AppFreezer, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dhizuku_setup_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.dhizuku_setup_external))
                Text(stringResource(R.string.dhizuku_setup_local))
                for (asProfileOwner in listOf(false, true)) {
                    val command = freezer.setupCommand(asProfileOwner)
                    Text(
                        stringResource(
                            if (asProfileOwner) R.string.dhizuku_profile_command
                            else R.string.dhizuku_device_command
                        ),
                        style = MaterialTheme.typography.titleSmall
                    )
                    SelectionContainer {
                        Text(command, fontFamily = FontFamily.Monospace)
                    }
                    TextButton(onClick = {
                        context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText("ADB", command))
                    }) { Text(stringResource(R.string.home_adb_dialog_view_command_copy_button)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) }
        }
    )
}
