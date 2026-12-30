package com.yojanasathi.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yojanasathi.app.R
import com.yojanasathi.app.ui.AppViewModel
import com.yojanasathi.app.ui.Dropdown
import com.yojanasathi.app.ui.ErrorPanel
import com.yojanasathi.app.ui.ErrorText
import com.yojanasathi.app.ui.SkeletonList

@Composable
fun CheckScreen(vm: AppViewModel, onResults: () -> Unit) {
    val meta = vm.meta
    val form = vm.form
    val context = LocalContext.current
    var showMissing by remember { mutableStateOf(false) }
    val occupationLabel: (String) -> String = { code ->
        val id = context.resources.getIdentifier("occ_$code", "string", context.packageName)
        if (id != 0) context.getString(id) else code
    }
    val genderLabel: (String) -> String = {
        when (it) { "MALE" -> context.getString(R.string.male); "FEMALE" -> context.getString(R.string.female); else -> context.getString(R.string.other) }
    }
    val areaLabel: (String) -> String = { if (it == "RURAL") context.getString(R.string.rural) else context.getString(R.string.urban) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (meta == null) {
            if (vm.metaState.loading) SkeletonList(count = 3) else ErrorPanel(vm.metaState.error, onRetry = { vm.loadMeta() })
            return@Column
        }
        if (vm.metaStale) Text(stringResource(R.string.showing_saved_data), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(
            value = form.age, onValueChange = { vm.form = form.copy(age = it.filter(Char::isDigit).take(3)) },
            label = { Text(stringResource(R.string.age)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
        Dropdown(stringResource(R.string.gender), form.gender, meta.genders.orEmpty().filter { it != "ANY" }, genderLabel,
            { vm.form = form.copy(gender = it) })
        val states = meta.states.orEmpty()
        Dropdown(stringResource(R.string.state), form.stateCode, states.map { it.code },
            { code -> states.firstOrNull { it.code == code }?.name ?: code }, { vm.form = form.copy(stateCode = it) })
        OutlinedTextField(
            value = form.income, onValueChange = { vm.form = form.copy(income = it.filter(Char::isDigit).take(9)) },
            label = { Text(stringResource(R.string.income)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
        Dropdown(stringResource(R.string.occupation), form.occupation, meta.occupations.orEmpty(), occupationLabel,
            { vm.form = form.copy(occupation = it) })
        Dropdown(stringResource(R.string.category), form.socialCategory, meta.socialCategories.orEmpty(), { it },
            { vm.form = form.copy(socialCategory = it) })
        Dropdown(stringResource(R.string.area), form.areaType, meta.areaTypes.orEmpty().filter { it != "ANY" }, areaLabel,
            { vm.form = form.copy(areaType = it) })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.disability), modifier = Modifier.weight(1f))
            Switch(checked = form.hasDisability, onCheckedChange = { vm.form = form.copy(hasDisability = it) })
        }
        if (showMissing && form.toProfile() == null) ErrorText(stringResource(R.string.fill_all))
        ErrorPanel(vm.eligibilityState.error, onRetry = null)
        Button(
            onClick = {
                showMissing = true
                if (form.toProfile() != null) vm.checkEligibility(onResults)
            },
            enabled = !vm.eligibilityState.loading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (vm.eligibilityState.loading) CircularProgressIndicator(Modifier.padding(4.dp)) else Text(
                stringResource(if (vm.eligibilityState.error != null) R.string.try_again else R.string.show_schemes),
            )
        }
    }
}
