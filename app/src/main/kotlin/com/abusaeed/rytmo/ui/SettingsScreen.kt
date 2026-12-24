package com.abusaeed.rytmo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.input.KeyboardType
import com.abusaeed.rytmo.domain.Load

@Composable
fun SettingsScreen(
    profile: Profile,
    privacy: Privacy,
    viewModel: HomeViewModel,
    saveProfile: (Profile) -> Unit,
    onDataCheck: () -> Unit,
    onHealthConnect: () -> Unit,
    onToggleLanguage: () -> Unit,
    onBack: () -> Unit,
) {
    var age by rememberSaveable { mutableStateOf(if (profile.age == 0) "" else profile.age.toString()) }
    BackHandler(onBack = onBack)
    TextButton(onClick = onBack) { Text(tr("‹ Back", "‹ ফিরে যান")) }
    Title(tr("Settings", "সেটিংস"))

    Panel {
        Heading(tr("About you", "আপনার তথ্য"))
        OutlinedTextField(
            value = age,
            onValueChange = { text ->
                age = text.filter { it in '0'..'9' }.take(3)
                val years = age.toIntOrNull() ?: 0
                // Saved only once it is a believable age, so typing "3" of "35" does nothing.
                if (age.isEmpty() || Load.maxHeartRate(years) != null) saveProfile(profile.copy(age = years))
            },
            label = { Text(tr("Age in years", "বয়স (বছর)")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Muted(tr("Used only for heart rate zones.", "শুধু হার্ট রেট জোনের জন্য।"))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Sleep need", "ঘুমের দরকার"), Modifier.weight(1f))
            OutlinedButton(onClick = { saveProfile(profile.copy(sleepNeedMin = (profile.sleepNeedMin - 15).coerceAtLeast(360))) }) { Text("−") }
            Text("  ${hm(profile.sleepNeedMin)}  ")
            OutlinedButton(onClick = { saveProfile(profile.copy(sleepNeedMin = (profile.sleepNeedMin + 15).coerceAtMost(600))) }) { Text("+") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Track menstrual cycle", "মাসিক চক্র হিসাব রাখা"), Modifier.weight(1f))
            Switch(checked = profile.trackCycle, onCheckedChange = { saveProfile(profile.copy(trackCycle = it)) })
        }
    }

    PrivacyAndBackup(privacy, viewModel)

    Panel {
        Heading(tr("App", "অ্যাপ"))
        OutlinedButton(onClick = onToggleLanguage, Modifier.fillMaxWidth()) { Text(tr("বাংলা", "English")) }
        OutlinedButton(onClick = onDataCheck, Modifier.fillMaxWidth()) { Text(tr("Data check", "ডেটা যাচাই")) }
        OutlinedButton(onClick = onHealthConnect, Modifier.fillMaxWidth()) { Text(tr("Health Connect access", "Health Connect অনুমতি")) }
    }
}
