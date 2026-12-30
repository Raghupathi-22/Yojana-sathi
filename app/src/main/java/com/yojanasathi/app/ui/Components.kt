package com.yojanasathi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yojanasathi.app.R
import com.yojanasathi.app.data.EligibilityResponse
import com.yojanasathi.app.data.ErrorKind
import com.yojanasathi.app.data.SchemeMatch
import com.yojanasathi.app.data.UiError
import com.yojanasathi.app.data.rupees
import com.yojanasathi.app.ui.theme.Green
import com.yojanasathi.app.ui.theme.TealDark

/** A dropdown that shows [label] for each option value. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Dropdown(
    title: String,
    value: String,
    options: List<String>,
    label: (String) -> String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = if (value.isBlank()) stringResource(R.string.select) else label(value),
            onValueChange = {},
            readOnly = true,
            label = { Text(title) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(label(option)) }, onClick = { onSelect(option); expanded = false })
            }
        }
    }
}

@Composable
fun SummaryCards(result: EligibilityResponse) {
    val s = result.summary
    val stats = listOfNotNull(
        s.yearlyCash.takeIf { it > 0 }?.let { stringResource(R.string.yearly_cash) to rupees(it) },
        s.oneTimeCash.takeIf { it > 0 }?.let { stringResource(R.string.one_time) to rupees(it) },
        s.insuranceCover.takeIf { it > 0 }?.let { stringResource(R.string.cover) to rupees(it) },
        s.maxLoan.takeIf { it > 0 }?.let { stringResource(R.string.loan) to rupees(it) },
        s.pensionSchemes.takeIf { it > 0 }?.let { stringResource(R.string.pensions) to it.toString() },
    )
    Text(stringResource(R.string.found, s.schemeCount), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    stats.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            row.forEach { (label, value) ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDFA)),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(value, fontWeight = FontWeight.Bold, color = TealDark, style = MaterialTheme.typography.titleMedium)
                        Text(label, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (row.size == 1) Column(Modifier.weight(1f)) {}
        }
    }
}

@Composable
fun SchemeCard(match: SchemeMatch, onClick: () -> Unit) {
    val scheme = match.scheme
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            val level = if (scheme.level == "STATE") "${scheme.stateCode} • " else ""
            Text(level + (scheme.category ?: "").replace('_', ' '), style = MaterialTheme.typography.labelSmall)
            Text(scheme.name.orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(scheme.benefitText.orEmpty(), color = Green, fontWeight = FontWeight.Bold)
            Text(scheme.shortDescription.orEmpty(), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun ErrorText(message: String?) {
    if (message != null) {
        Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
    }
}

/** Error message for a failed operation, with a retry button when retrying makes sense. */
@Composable
fun ErrorPanel(error: UiError?, onRetry: (() -> Unit)?, modifier: Modifier = Modifier) {
    if (error == null) return
    val text = error.detail?.takeIf { error.kind == ErrorKind.BAD_REQUEST } ?: stringResource(error.kind.messageRes)
    Column(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text, color = MaterialTheme.colorScheme.error)
        if (onRetry != null && error.kind.retryable) {
            OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
    }
}

@Composable
fun EmptyState(message: String, modifier: Modifier = Modifier) {
    Text(
        message,
        style = MaterialTheme.typography.bodyLarge,
        color = Color(0xFF6B7280),
        modifier = modifier.fillMaxWidth().padding(24.dp),
    )
}

/** Grey placeholder cards shown while a list loads (static, to avoid distracting animation). */
@Composable
fun SkeletonList(count: Int = 4, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(count) {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBar(0.35f, 10)
                    SkeletonBar(0.8f, 16)
                    SkeletonBar(0.55f, 14)
                    SkeletonBar(1f, 10)
                }
            }
        }
    }
}

@Composable
private fun SkeletonBar(fraction: Float, height: Int) {
    Box(
        Modifier
            .fillMaxWidth(fraction)
            .height(height.dp)
            .background(Color(0xFFE5E7EB), RoundedCornerShape(4.dp)),
    )
}

