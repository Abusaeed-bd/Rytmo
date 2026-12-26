package com.abusaeed.rytmo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.abusaeed.rytmo.data.Accent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.data.ThemeChoice
import com.abusaeed.rytmo.domain.DistanceUnit
import com.abusaeed.rytmo.domain.EnergyUnit
import com.abusaeed.rytmo.domain.HeightUnit
import com.abusaeed.rytmo.domain.WeightUnit
import java.time.DayOfWeek

@Composable
fun SettingsScreen(
    profile: Profile,
    privacy: Privacy,
    viewModel: HomeViewModel,
    onProfile: () -> Unit,
    onDataCheck: () -> Unit,
    onBand: () -> Unit,
    onHealthConnect: () -> Unit,
    onToggleLanguage: () -> Unit,
    onAppearanceChanged: () -> Unit,
    onBack: () -> Unit,
) {
    val prefs = LocalPrefs.current
    val context = LocalContext.current
    BackHandler(onBack = onBack)
    TextButton(onClick = onBack) { Text(tr("‹ Back", "‹ ফিরে যান")) }
    Title(tr("Settings", "সেটিংস"))

    Rise(0) {
        Row(
            Modifier
                .fillMaxWidth()
                .glass(tint = Palette.Brand, strong = true)
                .clickable(onClick = onProfile)
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(profile.name, 68, Modifier.clip(CircleShape).border(2.dp, Palette.Brand, CircleShape))
            Column(Modifier.weight(1f)) {
                Text(
                    profile.name.ifEmpty { tr("Your profile", "আপনার প্রোফাইল") },
                    fontFamily = HeadingFont, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                )
                Muted(profile.googleEmail.ifEmpty { tr("Date of birth, height, goals, Google sign-in", "জন্ম তারিখ, উচ্চতা, লক্ষ্য, Google login") })
                Pill(tr("Edit profile ›", "প্রোফাইল বদলান ›"), Palette.Brand, Modifier.padding(top = 8.dp))
            }
        }
    }

    Rise(1) {
        Section(tr("Units", "একক")) {
            SegmentRow(
                tr("Height", "উচ্চতা"), Glyph.RULER, Palette.Brand,
                listOf(HeightUnit.FEET to tr("ft·in", "ফুট"), HeightUnit.CM to tr("cm", "সেমি")),
                prefs.heightUnit,
            ) { viewModel.savePrefs(prefs.copy(heightUnit = it)) }
            Divide()
            SegmentRow(
                tr("Weight", "ওজন"), Glyph.WEIGHT, Palette.Hrv,
                listOf(WeightUnit.KG to tr("kg", "কেজি"), WeightUnit.LB to tr("lb", "পাউন্ড")),
                prefs.weightUnit,
            ) { viewModel.savePrefs(prefs.copy(weightUnit = it)) }
            Divide()
            SegmentRow(
                tr("Distance", "দূরত্ব"), Glyph.ROUTE, Palette.Move,
                listOf(DistanceUnit.KM to tr("km", "কিমি"), DistanceUnit.MILES to tr("miles", "মাইল")),
                prefs.distanceUnit,
            ) { viewModel.savePrefs(prefs.copy(distanceUnit = it)) }
            Divide()
            SegmentRow(
                tr("Energy", "শক্তি"), Glyph.CALORIES, Palette.MoveDeep,
                listOf(EnergyUnit.KCAL to "kcal", EnergyUnit.KJ to "kJ"),
                prefs.energyUnit,
            ) { viewModel.savePrefs(prefs.copy(energyUnit = it)) }
        }
    }

    Rise(2) {
        Section(tr("Display", "দেখতে কেমন")) {
            SegmentRow(
                tr("Theme", "থিম"), Glyph.CONTRAST, Palette.Sleep,
                listOf(
                    ThemeChoice.DARK to tr("Dark", "গাঢ়"),
                    ThemeChoice.LIGHT to tr("Light", "উজ্জ্বল"),
                    ThemeChoice.SYSTEM to tr("Auto", "অটো"),
                ),
                prefs.theme,
            ) {
                viewModel.savePrefs(prefs.copy(theme = it))
                onAppearanceChanged()
            }
            Divide()
            ColourRow(prefs.accent) {
                viewModel.savePrefs(prefs.copy(accent = it))
                onAppearanceChanged()
            }
            Divide()
            val bangla = LocalConfiguration.current.locales[0].language == "bn"
            SegmentRow(tr("Language", "ভাষা"), Glyph.GLOBE, Palette.Oxygen, listOf(false to "English", true to "বাংলা"), bangla) { onToggleLanguage() }
            Divide()
            SegmentRow(
                tr("Week starts", "সপ্তাহ শুরু"), Glyph.CALENDAR, Palette.Energy,
                listOf(
                    DayOfWeek.SATURDAY to tr("Sat", "শনি"),
                    DayOfWeek.SUNDAY to tr("Sun", "রবি"),
                    DayOfWeek.MONDAY to tr("Mon", "সোম"),
                ),
                prefs.weekStart,
            ) { viewModel.savePrefs(prefs.copy(weekStart = it)) }
        }
    }

    Rise(3) {
        Section(tr("Health data", "স্বাস্থ্য ডেটা")) {
            SettingRow(
                tr("BioKoop band (direct)", "BioKoop ব্যান্ড (সরাসরি)"),
                sub = tr("Experimental: read from the band itself", "পরীক্ষামূলক: ব্যান্ড থেকেই পড়া"),
                onClick = onBand, icon = Glyph.BAND, tint = Palette.Brand,
            )
            Divide()
            SettingRow(
                tr("Health Connect access", "Health Connect অনুমতি"),
                onClick = onHealthConnect, icon = Glyph.SHIELD, tint = Palette.Oxygen,
            )
            Divide()
            SettingRow(
                tr("Data check", "ডেটা যাচাই"), sub = tr("See what arrives from each app", "কোন অ্যাপ থেকে কী আসছে"),
                onClick = onDataCheck, icon = Glyph.SEARCH, tint = Palette.Hrv,
            )
        }
    }

    val weather by viewModel.weather.state.collectAsStateWithLifecycle()
    var weatherSetup by rememberSaveable { mutableStateOf(false) }
    Section(tr("Weather", "আবহাওয়া")) {
        SettingRow(
            tr("Weather on Today", "Today-তে আবহাওয়া"),
            sub = if (weather.problem != null) problemText(weather.problem) else when (weather.mode) {
                "here" -> tr("On, from your rough location", "চালু, আনুমানিক অবস্থান থেকে")
                "city" -> tr("On, for ${weather.city}", "চালু, ${weather.city}")
                else -> tr("Off. Nothing is sent over the internet", "বন্ধ। internet-এ কিছু যায় না")
            },
            onClick = { weatherSetup = true }, icon = Glyph.CLOUD, tint = Palette.Oxygen,
        )
        if (weather.on) {
            Divide()
            SettingRow(tr("Turn weather off", "আবহাওয়া বন্ধ করুন"), onClick = viewModel.weather::turnOff, icon = Glyph.EYEOFF, tint = Palette.Muted)
        }
    }
    if (weatherSetup) WeatherSetup(viewModel.weather) { weatherSetup = false }

    AutomaticSection(onChooseBand = onBand)

    PrivacyAndBackup(privacy, viewModel)

    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    Muted("Abeat Insight $version", Modifier.fillMaxWidth().wrapContentWidth())
}

/** One round swatch for each colour the app can wear; the chosen one has a ring. */
@Composable
private fun ColourRow(selected: Accent, choose: (Accent) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(Glyph.PALETTE, Palette.Brand)
            Text(tr("Colour", "রং"), Modifier.weight(1f), fontSize = 15.sp)
            val name = selected.label()
            Text(tr(name.first, name.second), color = Palette.Muted, fontSize = 13.sp)
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
            Accent.entries.forEach { accent ->
                val tones = lookOf(accent).night
                val name = accent.label()
                val spoken = tr(name.first, name.second)
                val on = accent == selected
                Box(
                    Modifier
                        .size(44.dp)
                        .border(2.dp, if (on) Palette.Ink else Color.Transparent, CircleShape)
                        .padding(5.dp)
                        .clip(CircleShape)
                        // The backdrop's colour with the accent's own lying across it.
                        .background(Brush.linearGradient(listOf(Color(tones.brand), Color(tones.brand), Color(tones.top), Color(tones.top))))
                        .selectable(selected = on, role = Role.RadioButton) { if (!on) choose(accent) }
                        .semantics { contentDescription = spoken },
                )
            }
        }
    }
}
