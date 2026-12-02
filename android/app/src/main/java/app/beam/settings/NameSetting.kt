package app.beam.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.core.app.PhoneNames
import app.beam.ui.components.BeamButton
import app.beam.ui.components.BeamTextButton
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/**
 * The name this phone goes by ([name]), which the person can change; [onRename] saves a new
 * one, or null to go back to Android's own name for the phone ([systemName]).
 */
@Composable
internal fun NameSetting(
    name: String,
    systemName: String,
    chosen: Boolean,
    onRename: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BeamTheme.colors
    val focus = LocalFocusManager.current
    var draft by rememberSaveable(name) { mutableStateOf(name) }
    val label = stringResource(R.string.settings_name_label)
    val save = {
        focus.clearFocus()
        onRename(draft)
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Eyebrow(label)
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it.take(PhoneNames.MAX_CHARS) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { if (canSave(draft, name)) save() }),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = colors.control,
                focusedBorderColor = colors.ink,
                unfocusedContainerColor = colors.sunken,
                focusedContainerColor = colors.paper,
                cursorColor = colors.ink
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                .semantics { contentDescription = label }
        )
        Text(
            stringResource(R.string.settings_name_hint),
            style = MaterialTheme.typography.labelSmall,
            color = colors.muted
        )
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BeamButton(
                text = stringResource(R.string.settings_name_save),
                onClick = save,
                enabled = canSave(draft, name)
            )
            if (chosen) {
                BeamTextButton(
                    text = stringResource(R.string.settings_name_reset, systemName),
                    onClick = {
                        focus.clearFocus()
                        onRename(null)
                    },
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
    }
}

/** Whether [draft] is a name worth saving instead of [current]: not blank, and different. */
internal fun canSave(draft: String, current: String): Boolean {
    val clean = PhoneNames.clean(draft) ?: return false
    return clean != current
}
