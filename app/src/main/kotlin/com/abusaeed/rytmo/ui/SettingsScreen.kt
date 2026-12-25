package com.abusaeed.rytmo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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

    val shape = RoundedCornerShape(24.dp)
    Rise(0) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Palette.Card)
                .background(Brush.linearGradient(listOf(Palette.Brand.copy(alpha = 0.28f), Palette.Sleep.copy(alpha = 0.08f))))
                .border(1.dp, Palette.Brand.copy(alpha = 0.35f), shape)
                .clickable(onClick = onProfile)
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(profile.name, 68, Modifier.clip(CircleShape).border(2.dp, Palette.Brand, CircleShape))
            Column(Modifier.weight(1f)) {
                Text(
                    profile.name.ifEmpty { tr("Your profile", "আপনার প্রোফাইল") },
                    fontFamily = NumberFont, fontSize = 20.sp, fontWeight = FontWeight.Bold,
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
                tr("Energy", "শক্তি"), Glyph.FLAME, Palette.MoveDeep,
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

    AutomaticSection(onChooseBand = onBand)

    PrivacyAndBackup(privacy, viewModel)

    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    Muted("Abeat Insight $version", Modifier.fillMaxWidth().wrapContentWidth())
}
