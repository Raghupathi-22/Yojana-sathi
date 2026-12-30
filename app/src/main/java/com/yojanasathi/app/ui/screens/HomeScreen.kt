package com.yojanasathi.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yojanasathi.app.R
import com.yojanasathi.app.ui.theme.Teal
import com.yojanasathi.app.ui.theme.TealDark

@Composable
fun HomeScreen(onCheck: () -> Unit, onChat: () -> Unit, onBrowse: () -> Unit, onTrack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(Teal, Color(0xFF134E4A))))
                .padding(24.dp),
        ) {
            Text(stringResource(R.string.app_name), color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.home_title), color = Color.White, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 12.dp))
            Text(stringResource(R.string.home_sub), color = Color.White, modifier = Modifier.padding(top = 8.dp))
            listOf(R.string.badge_free, R.string.badge_no_otp, R.string.badge_official, R.string.badge_no_money).forEach {
                Text("✓ " + stringResource(it), color = Color(0xFFCCFBF1), modifier = Modifier.padding(top = 4.dp))
            }
        }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onCheck, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(stringResource(R.string.check), style = MaterialTheme.typography.titleMedium)
            }
            Button(
                onClick = onChat,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary),
            ) { Text("💬 " + stringResource(R.string.chat), style = MaterialTheme.typography.titleMedium) }
            OutlinedButton(onClick = onBrowse, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.browse), color = TealDark)
            }
            OutlinedButton(onClick = onTrack, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.track), color = TealDark)
            }
            Text(stringResource(R.string.footer), style = MaterialTheme.typography.bodySmall,
                color = Color.Gray, modifier = Modifier.padding(top = 12.dp))
        }
    }
}
