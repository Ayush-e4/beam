package app.beam.pair.verify

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.ui.components.BeamButton
import app.beam.ui.components.BeamButtonKind
import app.beam.ui.components.BeamIcons
import app.beam.ui.components.BeamTextButton
import app.beam.ui.components.BeamTopBar
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/**
 * Step 2 of pairing: the person compares [code] with the one on [computer]'s screen (another
 * [phone], or a computer), names it, and pairs (opening the beam to a computer), or says the
 * codes don't match. [trusting] while the yes is saved.
 */
@Composable
fun VerifyScreen(
    computer: String,
    code: String,
    phone: Boolean,
    trusting: Boolean,
    onTrust: (name: String) -> Unit,
    onMismatch: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by rememberSaveable(computer) { mutableStateOf(computer) }
    Column(modifier.fillMaxSize().background(BeamTheme.colors.paper).imePadding()) {
        BeamTopBar(
            title = stringResource(R.string.pair_title),
            navIcon = BeamIcons.Close,
            navLabel = stringResource(R.string.verify_cancel),
            onNav = onCancel,
            step = stringResource(R.string.pair_step, 2, 2)
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            LockedBeam(
                label = stringResource(R.string.verify_beam, computer),
                modifier = Modifier.padding(top = 4.dp)
            )
            Column(
                Modifier.padding(start = 4.dp, end = 4.dp, top = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Eyebrow(stringResource(R.string.verify_eyebrow), color = BeamTheme.colors.laserText)
                Text(
                    stringResource(R.string.verify_headline),
                    style = MaterialTheme.typography.displayLarge
                )
                Text(
                    stringResource(R.string.verify_body, computer),
                    style = MaterialTheme.typography.bodyLarge,
                    color = BeamTheme.colors.text2
                )
            }
            CodeCard(code, Modifier.padding(top = 20.dp))
            NameField(
                name = name,
                onName = { name = it },
                onDone = { onTrust(name) },
                enabled = !trusting,
                phone = phone,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 20.dp)
            )
        }
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BeamButton(
                text = stringResource(
                    when {
                        trusting -> R.string.verify_opening
                        phone -> R.string.verify_pair_phone
                        else -> R.string.verify_open
                    }
                ),
                onClick = { onTrust(name) },
                kind = BeamButtonKind.Laser,
                enabled = !trusting,
                arrow = !trusting,
                modifier = Modifier.fillMaxWidth()
            )
            BeamTextButton(
                text = stringResource(R.string.verify_mismatch),
                onClick = onMismatch,
                danger = true,
                enabled = !trusting,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun NameField(
    name: String,
    onName: (String) -> Unit,
    onDone: () -> Unit,
    enabled: Boolean,
    phone: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = BeamTheme.colors
    val label = stringResource(
        if (phone) R.string.verify_name_phone_label else R.string.verify_name_label
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Eyebrow(label)
        OutlinedTextField(
            value = name,
            onValueChange = { onName(it.take(NAME_LIMIT)) },
            enabled = enabled,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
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
            stringResource(R.string.verify_name_hint),
            style = MaterialTheme.typography.labelSmall,
            color = colors.muted
        )
        Spacer(Modifier.padding(bottom = 8.dp))
    }
}

/** Names longer than this are cut; they have to fit a row in the device list. */
private const val NAME_LIMIT = 60
