package app.beam.ui

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.beam.R
import app.beam.core.app.BeamParts
import app.beam.ui.components.BeamIcons
import app.beam.ui.theme.BeamTheme
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A device's menu: Remove, which asks first. */
@Composable
internal fun DeviceMenu(row: DeviceRow, onRemove: (DeviceRow) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                BeamIcons.More,
                contentDescription = stringResource(R.string.devices_more, row.name),
                tint = BeamTheme.colors.muted
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.devices_remove)) },
                onClick = {
                    open = false
                    confirming = true
                }
            )
        }
    }
    if (confirming) {
        RemoveDeviceDialog(
            row,
            onRemove = {
                confirming = false
                onRemove(row)
            },
            onKeep = { confirming = false }
        )
    }
}

@Composable
private fun RemoveDeviceDialog(row: DeviceRow, onRemove: () -> Unit, onKeep: () -> Unit) {
    val body = if (row.phone) R.string.devices_remove_phone else R.string.devices_remove_browser
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.devices_remove_title, row.name)) },
        text = { Text(stringResource(body)) },
        confirmButton = {
            TextButton(onClick = onRemove) { Text(stringResource(R.string.devices_remove)) }
        },
        dismissButton = {
            TextButton(onClick = onKeep) { Text(stringResource(R.string.devices_remove_keep)) }
        }
    )
}

/**
 * Removing a device from the app: returns what to call with a confirmed row. It stops
 * trusting the device ([BeamParts.forget]); if that fails, a toast says so.
 */
@Composable
fun rememberRemoveDevice(parts: BeamParts?): (DeviceRow) -> Unit {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    return { row ->
        scope.launch {
            val removed = withContext(Dispatchers.IO) {
                try {
                    parts?.let { beam ->
                        beam.trusted.all().firstOrNull { it.deviceId == row.id }?.let(beam::forget)
                    }
                    true
                } catch (e: IOException) {
                    Log.e("BeamDevices", "couldn't remove ${row.name}", e)
                    false
                }
            }
            if (!removed) {
                val text = context.getString(R.string.devices_remove_failed, row.name)
                Toast.makeText(context, text, Toast.LENGTH_LONG).show()
            }
        }
    }
}
