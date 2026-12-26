package com.abusaeed.rytmo.ui

import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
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

/** Roughly what Android’s automatic backup would carry: everything the app keeps but the AI model. */
private fun backupBytes(context: Context): Long {
    fun size(folder: File?): Long =
        folder?.walkTopDown()?.onEnter { it.name != "ai" }?.filter { it.isFile }?.sumOf { it.length() } ?: 0
    return size(context.filesDir) + size(context.getDatabasePath("rytmo.db").parentFile) +
        size(File(context.dataDir, "shared_prefs")) + size(context.getExternalFilesDir(null))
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

    Section(tr("Backup", "Backup")) {
        SwitchRow(
            tr("Back up to my Google account", "আমার Google account-এ backup"),
            privacy.cloudBackup,
            viewModel::setCloudBackup,
            sub = if (privacy.lastBackup == 0L) {
                tr("No automatic backup taken yet", "এখনো কোনো স্বয়ংক্রিয় backup হয়নি")
            } else {
                val at = Instant.ofEpochMilli(privacy.lastBackup)
                val date = at.atZone(ZoneId.systemDefault()).toLocalDate()
                tr("Last: $date ${clock(at)}", "শেষ: $date ${clock(at)}")
            },
            icon = Glyph.CLOUD, tint = Palette.Brand,
        )
        if (privacy.cloudBackup) {
            val size = remember { backupBytes(context) }
            val megabytes = decimal(size / 1_048_576.0)
            val near = privacy.backupTooBig || size > 20L * 1_048_576
            Text(
                when {
                    privacy.backupTooBig -> tr(
                        "Android refused the last backup: it takes 25 MB at most. Save a backup file below; that has no limit.",
                        "শেষ backup Android নেয়নি: সর্বোচ্চ ২৫ MB নেয়। নিচের backup ফাইল সেভ করুন, তার সীমা নেই।",
                    )
                    near -> tr(
                        "About $megabytes MB of the 25 MB Android takes. Save a backup file below as well.",
                        "Android ২৫ MB পর্যন্ত নেয়, এখন প্রায় $megabytes MB। নিচের backup ফাইলও সেভ করে রাখুন।",
                    )
                    else -> tr("About $megabytes MB of the 25 MB Android takes.", "Android ২৫ MB পর্যন্ত নেয়, এখন প্রায় $megabytes MB।")
                },
                Modifier.padding(start = TEXT_START, end = 16.dp, bottom = 8.dp),
                color = if (near) Palette.Warn else Palette.Muted, fontSize = 12.sp, lineHeight = 17.sp,
            )
        }
        Muted(
            tr(
                "Android does this about once a day when the phone is charging on Wi-Fi, if Google backup is on in the phone’s settings. Switching it off stops new copies only.",
                "ফোন Wi-Fi-তে চার্জে থাকলে Android দিনে একবারের মতো এটা করে, যদি ফোনের সেটিংসে Google backup চালু থাকে। বন্ধ করলে শুধু নতুন কপি যাওয়া থামে।",
            ),
            Modifier.padding(start = TEXT_START, end = 16.dp, bottom = 10.dp),
        )
        Divide()
        SettingRow(
            tr("Save a backup file", "Backup ফাইল সেভ করুন"),
            sub = tr("To Drive or the phone", "Drive বা ফোনে"),
            onClick = { save.launch("abeat-backup-${LocalDate.now()}.gz") },
            icon = Glyph.SAVE, tint = Palette.Oxygen,
        )
        Divide()
        SettingRow(tr("Restore from a file", "ফাইল থেকে ফিরিয়ে আনুন"), onClick = { restore.launch(arrayOf("*/*")) }, icon = Glyph.RESTORE, tint = Palette.Hrv)
        result?.let {
            Text(
                when (it) {
                    FileResult.SAVED -> tr("Saved. The file holds your health data, so share it with care.", "সেভ হয়েছে। ফাইলে আপনার স্বাস্থ্য ডেটা আছে, সাবধানে রাখুন।")
                    FileResult.RESTORED -> tr("Restored.", "ফিরিয়ে আনা হয়েছে।")
                    FileResult.FAILED -> tr("That did not work. Check the file and try again.", "হয়নি। ফাইলটা দেখে আবার চেষ্টা করুন।")
                },
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                color = if (it == FileResult.FAILED) Palette.Warn else Palette.Brand,
            )
        }
    }

    Section(tr("Privacy", "গোপনীয়তা")) {
        SwitchRow(
            tr("Lock the app", "অ্যাপ লক"), privacy.appLock && secure, viewModel::setAppLock,
            sub = if (secure) null else tr("Set a screen lock on the phone first", "আগে ফোনে screen lock দিন"),
            enabled = secure,
            icon = Glyph.LOCK, tint = Palette.Sleep,
        )
        Divide()
        SwitchRow(
            tr("Block screenshots and previews", "screenshot ও preview আটকান"), privacy.hideScreen, viewModel::setHideScreen,
            icon = Glyph.EYEOFF, tint = Palette.Energy,
        )
        Divide()
        SettingRow(tr("Delete all app data", "অ্যাপের সব ডেটা মুছুন"), color = Palette.Bad, onClick = { deleting = true }, icon = Glyph.TRASH, tint = Palette.Bad)
    }

    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(tr("Delete everything?", "সব মুছবেন?")) },
            text = {
                Column {
                    Text(
                        tr(
                            "Saved history, journal, logs and settings are removed and cannot be brought back without a backup file. Health Connect and Kstyle keep their data, and Abeat Insight can read it again if you keep access on.",
                            "জমানো ইতিহাস, জার্নাল, লগ আর সেটিংস মুছে যাবে। backup ফাইল ছাড়া ফেরানো যাবে না। Health Connect আর Kstyle-এর ডেটা থাকবে, অনুমতি চালু থাকলে Abeat Insight আবার পড়তে পারবে।",
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    viewModel.deleteEverything()
                }) { Text(tr("Delete", "মুছুন"), color = Palette.Bad) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(tr("Cancel", "বাতিল")) } },
        )
    }
}
