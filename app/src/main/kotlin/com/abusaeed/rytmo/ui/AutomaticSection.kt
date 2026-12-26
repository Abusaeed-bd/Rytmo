package com.abusaeed.rytmo.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.health.connect.client.PermissionController
import com.abusaeed.rytmo.background.Background
import com.abusaeed.rytmo.background.Notices
import com.abusaeed.rytmo.data.HealthSource
import com.abusaeed.rytmo.data.Settings

/** Things the app does by itself. All off until switched on. */
@Composable
fun AutomaticSection(onChooseBand: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var band by remember { mutableStateOf(settings.bandBackground) }
    var morning by remember { mutableStateOf(settings.morningNotice) }
    var bed by remember { mutableStateOf(settings.bedNotice) }
    var weigh by remember { mutableStateOf(settings.weighNotice) }
    var asked by rememberSaveable { mutableStateOf("") }
    var refused by rememberSaveable { mutableStateOf(false) }

    val background = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {}

    fun setNotice(name: String, on: Boolean) {
        if (name == "weigh") {
            settings.weighNotice = on
            weigh = on
        } else if (name == "morning") {
            settings.morningNotice = on
            morning = on
            // Lets the morning summary read last night while the app is closed.
            if (on) runCatching { background.launch(setOf(HealthSource.BACKGROUND)) }
        } else {
            settings.bedNotice = on
            bed = on
        }
        Background.schedule(context)
    }

    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refused = !granted
        if (granted) setNotice(asked, true)
    }

    fun change(name: String, on: Boolean) {
        if (on && !Notices.allowed(context) && Build.VERSION.SDK_INT >= 33) {
            asked = name
            notify.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            setNotice(name, on)
        }
    }

    Section(tr("Automatic", "নিজে থেকে")) {
        SwitchRow(
            tr("Read the band in the background", "পেছনে থেকে ব্যান্ড পড়া"),
            band,
            { on ->
                if (on && settings.bandAddress.isEmpty()) {
                    onChooseBand()
                } else {
                    settings.bandBackground = on
                    band = on
                    // So that what is read can be added to the day while the app is closed.
                    if (on) runCatching { background.launch(setOf(HealthSource.BACKGROUND)) }
                    Background.schedule(context)
                }
            },
            sub = tr("About every 30 minutes, while Bluetooth is on", "প্রায় ৩০ মিনিট পরপর, Bluetooth চালু থাকলে"),
            icon = Glyph.SYNC, tint = Palette.Brand,
        )
        Divide()
        SwitchRow(
            tr("Morning summary", "সকালের সারাংশ"),
            morning,
            { change("morning", it) },
            sub = tr("Recovery and sleep, and anything outside your usual", "Recovery ও ঘুম, আর স্বাভাবিকের বাইরে কিছু থাকলে"),
            icon = Glyph.SUN, tint = Palette.Energy,
        )
        Divide()
        SwitchRow(
            tr("Bedtime reminder", "ঘুমাতে যাওয়ার কথা মনে করানো"),
            bed,
            { change("bed", it) },
            sub = tr("From your wake time and sleep need", "আপনার ওঠার সময় ও ঘুমের দরকার থেকে"),
            icon = Glyph.SLEEP, tint = Palette.Sleep,
        )
        Divide()
        SwitchRow(
            tr("Weekly weighing reminder", "সাপ্তাহিক ওজন মনে করানো"),
            weigh,
            { change("weigh", it) },
            sub = tr("A morning, when a week has passed without one", "এক সপ্তাহ ওজন না লিখলে সকালে"),
            icon = Glyph.BODY, tint = Palette.Brand,
        )
    }
    if (refused) Muted(tr("Notifications are off for this app in the phone's settings.", "ফোনের সেটিংসে এই অ্যাপের নোটিফিকেশন বন্ধ আছে।"))
    Muted(tr("The phone's battery saving may delay these.", "ফোনের ব্যাটারি সাশ্রয় এগুলো দেরি করাতে পারে।"))
}
