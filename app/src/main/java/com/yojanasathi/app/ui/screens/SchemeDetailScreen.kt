package com.yojanasathi.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yojanasathi.app.R
import com.yojanasathi.app.data.SchemeMatch
import com.yojanasathi.app.ui.AppViewModel
import com.yojanasathi.app.ui.Dropdown
import com.yojanasathi.app.ui.ErrorPanel
import com.yojanasathi.app.ui.theme.Green
import com.yojanasathi.app.ui.theme.Orange

@Composable
fun SchemeDetailScreen(vm: AppViewModel, match: SchemeMatch) {
    val scheme = match.scheme
    val context = LocalContext.current
    var showApply by remember { mutableStateOf(false) }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(scheme.name.orEmpty(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(scheme.benefitText.orEmpty(), color = Green, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Text(scheme.shortDescription.orEmpty())
        Text(stringResource(R.string.eligibility_disclaimer), style = MaterialTheme.typography.bodySmall, color = Orange)
        scheme.lastVerifiedOn?.let { Text(stringResource(R.string.job_verified) + ": " + it, style = MaterialTheme.typography.bodySmall) }

        if (!match.reasons.isNullOrEmpty()) {
            Text(stringResource(R.string.why), fontWeight = FontWeight.SemiBold)
            match.reasons.forEach { Text("✓ $it", color = Green) }
        }
        if (!match.toVerify.isNullOrEmpty()) {
            Text(stringResource(R.string.verify), fontWeight = FontWeight.SemiBold)
            match.toVerify.forEach { Text("• $it", color = Orange) }
        }
        Text(stringResource(R.string.documents), fontWeight = FontWeight.SemiBold)
        scheme.documents.orEmpty().forEach { Text("• $it") }
        Text(stringResource(R.string.how_to_apply), fontWeight = FontWeight.SemiBold)
        Text(scheme.howToApply.orEmpty())

        val url = scheme.officialUrl
        if (url != null && url.startsWith("https://")) {
            OutlinedButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.official_site))
            }
        }
        Button(
            onClick = { vm.resetApply(); showApply = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary),
        ) { Text(stringResource(R.string.apply_for_me)) }
    }

    if (showApply) ApplyDialog(vm, match) { showApply = false }
}

@Composable
private fun ApplyDialog(vm: AppViewModel, match: SchemeMatch, onClose: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var state by remember { mutableStateOf(vm.knownState()) }
    var district by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    val done = vm.applied
    val states = vm.availableStates()
    val valid = name.isNotBlank() && Regex("[6-9][0-9]{9}").matches(phone) && state.isNotBlank() && district.isNotBlank() && consent

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.apply_for_me)) },
        text = {
            if (done != null) {
                Column {
                    Text(stringResource(R.string.applied))
                    Text(done.trackingCode.orEmpty(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text(stringResource(R.string.applied_next))
                }
            } else {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(match.scheme.name.orEmpty(), fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(name, { name = it.take(120) }, label = { Text(stringResource(R.string.full_name)) }, singleLine = true)
                    OutlinedTextField(phone, { phone = it.filter(Char::isDigit).take(10) }, label = { Text(stringResource(R.string.phone)) },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                    Dropdown(stringResource(R.string.state), state, states.map { it.code },
                        { code -> states.firstOrNull { it.code == code }?.name ?: code }, { state = it })
                    OutlinedTextField(district, { district = it.take(80) }, label = { Text(stringResource(R.string.district)) }, singleLine = true)
                    Row(verticalAlignment = Alignment.Top) {
                        Checkbox(checked = consent, onCheckedChange = { consent = it })
                        Text(stringResource(R.string.consent), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(stringResource(R.string.never_otp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    ErrorPanel(vm.applyState.error, onRetry = null)
                }
            }
        },
        confirmButton = {
            if (done != null) {
                TextButton(onClick = onClose) { Text(stringResource(R.string.ok)) }
            } else {
                TextButton(onClick = { vm.apply(match.scheme.id, name, phone, state, district) }, enabled = valid && !vm.applyState.loading) {
                    Text(stringResource(R.string.submit))
                }
            }
        },
        dismissButton = { if (done == null) TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
}
