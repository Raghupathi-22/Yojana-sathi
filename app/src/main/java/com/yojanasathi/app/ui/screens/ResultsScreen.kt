package com.yojanasathi.app.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yojanasathi.app.R
import com.yojanasathi.app.data.EligibilityResponse
import com.yojanasathi.app.data.SchemeMatch
import com.yojanasathi.app.ui.SchemeCard
import com.yojanasathi.app.ui.SummaryCards

@Composable
fun ResultsScreen(result: EligibilityResponse?, onOpen: (SchemeMatch) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        if (result == null || result.summary.schemeCount == 0) {
            item { Text(stringResource(R.string.none)) }
            return@LazyColumn
        }
        item { SummaryCards(result) }
        items(result.matches.orEmpty(), key = { it.scheme.id }) { match -> SchemeCard(match) { onOpen(match) } }
    }
}
