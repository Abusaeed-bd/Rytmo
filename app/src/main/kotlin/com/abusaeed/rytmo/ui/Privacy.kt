package com.abusaeed.rytmo.ui

import android.app.KeyguardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun BackupQuestion(viewModel: HomeViewModel) {
    Panel {
        Heading(tr("Turn on backup?", "Backup চালু করবেন?"))
        Muted(
            tr(
                "Without it your history is lost if the phone is lost or the app is removed. It goes to your own Google account.",
                "Backup না থাকলে ফোন হারালে বা অ্যাপ মুছলে পুরনো ইতিহাস হারিয়ে যাবে। এটা আপনার নিজের Google account-এ যায়।",
            ),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { viewModel.setCloudBackup(true) }) { Text(tr("Turn on", "চালু করুন")) }
            TextButton(onClick = viewModel::notNowBackup) { Text(tr("Not now", "এখন না")) }
        }
    }
}

@Composable
fun PrivacyAndBackup(privacy: Privacy, viewModel: HomeViewModel) {
    val context = LocalContext.current
    val secure = context.getSystemService(KeyguardManager::class.java).isDeviceSecure
    val result by viewModel.fileResult.collectAsStateWithLifecycle()
    var deleting by rememberSaveable { mutableStateOf(false) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gzip")) {
        if (it != null) viewModel.exportTo(it)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) viewModel.importFrom(it)
    }

    Panel {
        Heading(tr("Backup", "Backup"))
        Toggle(tr("Back up to my Google account", "আমার Google account-এ backup"), privacy.cloudBackup, viewModel::setCloudBackup)
        Muted(
            tr(
                "Android does this about once a day when the phone is charging on Wi-Fi, if Google backup is on in the phone’s settings. Switching it off stops new copies only.",
                "ফোন Wi-Fi-তে চার্জে থাকলে Android দিনে একবারের মতো এটা করে, যদি ফোনের সেটিংসে Google backup চালু থাকে। বন্ধ করলে শুধু নতুন কপি যাওয়া থামে।",
            ),
        )
        Muted(
            if (privacy.lastBackup == 0L) {
                tr("No automatic backup taken yet.", "এখনো কোনো স্বয়ংক্রিয় backup হয়নি।")
            } else {
                val at = Instant.ofEpochMilli(privacy.lastBackup)
                val date = at.atZone(ZoneId.systemDefault()).toLocalDate()
                tr("Last automatic backup: $date ${clock(at)}", "শেষ স্বয়ংক্রিয় backup: $date ${clock(at)}")
            },
        )
        OutlinedButton(onClick = { save.launch("rytmo-backup-${LocalDate.now()}.gz") }, Modifier.fillMaxWidth()) {
            Text(tr("Save a backup file (Drive or phone)", "Backup ফাইল সেভ করুন (Drive বা ফোনে)"))
        }
        OutlinedButton(onClick = { restore.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth()) {
            Text(tr("Restore from a file", "ফাইল থেকে ফিরিয়ে আনুন"))
        }
        result?.let {
            Text(
                when (it) {
                    FileResult.SAVED -> tr("Saved. The file holds your health data, so share it with care.", "সেভ হয়েছে। ফাইলে আপনার স্বাস্থ্য ডেটা আছে, সাবধানে রাখুন।")
                    FileResult.RESTORED -> tr("Restored.", "ফিরিয়ে আনা হয়েছে।")
                    FileResult.FAILED -> tr("That did not work. Check the file and try again.", "হয়নি। ফাইলটা দেখে আবার চেষ্টা করুন।")
                },
                color = if (it == FileResult.FAILED) Palette.Amber else Palette.Mint,
            )
        }
    }

    Panel {
        Heading(tr("Privacy", "গোপনীয়তা"))
        Toggle(tr("Lock the app", "অ্যাপ লক"), privacy.appLock && secure, viewModel::setAppLock, enabled = secure)
        if (!secure) Muted(tr("Set a screen lock on the phone first.", "আগে ফোনে screen lock দিন।"))
        Toggle(tr("Block screenshots and previews", "screenshot ও preview আটকান"), privacy.hideScreen, viewModel::setHideScreen)
        OutlinedButton(onClick = { deleting = true }, Modifier.fillMaxWidth()) {
            Text(tr("Delete all Rytmo data", "Rytmo-র সব ডেটা মুছুন"), color = Palette.Coral)
        }
    }

    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(tr("Delete everything?", "সব মুছবেন?")) },
            text = {
                Column {
                    Text(
                        tr(
                            "Saved history, journal, logs and settings are removed and cannot be brought back without a backup file. Health Connect and Kstyle keep their data, and Rytmo can read it again if you keep access on.",
                            "জমানো ইতিহাস, জার্নাল, লগ আর সেটিংস মুছে যাবে। backup ফাইল ছাড়া ফেরানো যাবে না। Health Connect আর Kstyle-এর ডেটা থাকবে, অনুমতি চালু থাকলে Rytmo আবার পড়তে পারবে।",
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    viewModel.deleteEverything()
                }) { Text(tr("Delete", "মুছুন"), color = Palette.Coral) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(tr("Cancel", "বাতিল")) } },
        )
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit, enabled: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = change, enabled = enabled)
    }
}
