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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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

    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Palette.Card)
            .border(1.dp, Palette.Line, shape)
            .clickable(onClick = onProfile)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(profile.name, 52)
        Column(Modifier.weight(1f)) {
            Text(profile.name.ifEmpty { tr("Your profile", "আপনার প্রোফাইল") }, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Muted(profile.googleEmail.ifEmpty { tr("Date of birth, height, goals, Google sign-in", "জন্ম তারিখ, উচ্চতা, লক্ষ্য, Google login") })
        }
        Text("›", color = Palette.Muted, fontSize = 22.sp)
    }

    Section(tr("Units", "একক")) {
        ChoiceRow(
            tr("Height", "উচ্চতা"),
            listOf(HeightUnit.FEET to tr("Feet and inches", "ফুট ও ইঞ্চি"), HeightUnit.CM to tr("Centimetres", "সেন্টিমিটার")),
            prefs.heightUnit,
        ) { viewModel.savePrefs(prefs.copy(heightUnit = it)) }
        Divide()
        ChoiceRow(
            tr("Weight", "ওজন"),
            listOf(WeightUnit.KG to tr("Kilograms", "কিলোগ্রাম"), WeightUnit.LB to tr("Pounds", "পাউন্ড")),
            prefs.weightUnit,
        ) { viewModel.savePrefs(prefs.copy(weightUnit = it)) }
        Divide()
        ChoiceRow(
            tr("Distance", "দূরত্ব"),
            listOf(DistanceUnit.KM to tr("Kilometres", "কিলোমিটার"), DistanceUnit.MILES to tr("Miles", "মাইল")),
            prefs.distanceUnit,
        ) { viewModel.savePrefs(prefs.copy(distanceUnit = it)) }
        Divide()
        ChoiceRow(
            tr("Energy", "শক্তি"),
            listOf(EnergyUnit.KCAL to tr("Calories (kcal)", "ক্যালরি (kcal)"), EnergyUnit.KJ to tr("Kilojoules (kJ)", "কিলোজুল (kJ)")),
            prefs.energyUnit,
        ) { viewModel.savePrefs(prefs.copy(energyUnit = it)) }
    }

    Section(tr("Display", "দেখতে কেমন")) {
        ChoiceRow(
            tr("Theme", "থিম"),
            listOf(
                ThemeChoice.DARK to tr("Dark", "গাঢ়"),
                ThemeChoice.LIGHT to tr("Light", "উজ্জ্বল"),
                ThemeChoice.SYSTEM to tr("Same as phone", "ফোনের মতো"),
            ),
            prefs.theme,
        ) {
            viewModel.savePrefs(prefs.copy(theme = it))
            onAppearanceChanged()
        }
        Divide()
        val bangla = LocalConfiguration.current.locales[0].language == "bn"
        ChoiceRow(tr("Language", "ভাষা"), listOf(false to "English", true to "বাংলা"), bangla) { onToggleLanguage() }
        Divide()
        ChoiceRow(
            tr("Start of the week", "সপ্তাহের শুরু"),
            listOf(
                DayOfWeek.SATURDAY to tr("Saturday", "শনিবার"),
                DayOfWeek.SUNDAY to tr("Sunday", "রবিবার"),
                DayOfWeek.MONDAY to tr("Monday", "সোমবার"),
            ),
            prefs.weekStart,
        ) { viewModel.savePrefs(prefs.copy(weekStart = it)) }
    }

    Section(tr("Health data", "স্বাস্থ্য ডেটা")) {
        SettingRow(
            tr("BioKoop band (direct)", "BioKoop ব্যান্ড (সরাসরি)"),
            sub = tr("Experimental: read from the band itself", "পরীক্ষামূলক: ব্যান্ড থেকেই পড়া"),
            onClick = onBand,
        )
        Divide()
        SettingRow(tr("Health Connect access", "Health Connect অনুমতি"), onClick = onHealthConnect)
        Divide()
        SettingRow(tr("Data check", "ডেটা যাচাই"), sub = tr("See what arrives from each app", "কোন অ্যাপ থেকে কী আসছে"), onClick = onDataCheck)
    }

    AutomaticSection(onChooseBand = onBand)

    PrivacyAndBackup(privacy, viewModel)

    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    Muted("Abeat Insight $version", Modifier.padding(start = 6.dp))
}
