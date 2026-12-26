package com.abusaeed.rytmo.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.domain.Biokoop
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.DistanceUnit
import com.abusaeed.rytmo.domain.EnergyUnit
import com.abusaeed.rytmo.domain.HeightUnit
import com.abusaeed.rytmo.domain.Sources
import com.abusaeed.rytmo.domain.Units
import com.abusaeed.rytmo.domain.WeightUnit
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** English and Bangla side by side, so one can never be added without the other. */
@Composable
fun tr(en: String, bn: String): String =
    if (LocalConfiguration.current.locales[0].language == "bn") bn else en

@Composable
fun Title(text: String, sub: String? = null) {
    Column {
        Text(text, fontFamily = HeadingFont, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        if (sub != null) Muted(sub)
    }
}

@Composable
fun Heading(text: String, trailing: String? = null, color: Color = Palette.Muted) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), fontFamily = HeadingFont, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        if (trailing != null) Tag(trailing, color)
    }
}

@Composable
fun Tag(text: String, color: Color = Palette.Muted) {
    val shape = RoundedCornerShape(50)
    Text(
        text,
        Modifier.border(1.dp, if (color == Palette.Muted) Palette.Line else color, shape).padding(horizontal = 9.dp, vertical = 2.dp),
        color = color,
        fontSize = 11.sp,
    )
}

@Composable
fun Line(label: String, value: String, sub: String? = null, color: Color = Palette.Ink, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 14.sp)
            if (sub != null) Muted(sub)
        }
        Text(value, color = color, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun hm(minutes: Int): String =
    if (minutes in 0..59) tr("${minutes}m", "${minutes}মি")
    else tr("${minutes / 60}h ${minutes % 60}m", "${minutes / 60}ঘ ${minutes % 60}মি")

private val CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

fun clock(time: Instant): String = CLOCK.format(time.atZone(ZoneId.systemDefault()))

fun clock(minuteOfDay: Int): String {
    val m = ((minuteOfDay % 1440) + 1440) % 1440
    return CLOCK.format(java.time.LocalTime.of(m / 60, m % 60))
}

fun minuteOfDay(time: Instant): Int = time.atZone(ZoneId.systemDefault()).toLocalTime().toSecondOfDay() / 60

fun appName(source: String): String = when (source) {
    Sources.KSTYLE -> "Kstyle OS"
    Biokoop.SOURCE -> "BioKoop band"
    Sources.GOOGLE_FIT -> "Google Fit"
    "android" -> "Phone"
    else -> if (source.startsWith("com.android.healthconnect.phone")) "Phone" else source
}

fun List<DaySummary>.on(date: java.time.LocalDate): DaySummary? = firstOrNull { it.date == date }

fun number(value: Long): String = String.format(Locale.ENGLISH, "%,d", value)

fun decimal(value: Double): String = String.format(Locale.ENGLISH, "%.1f", value)

/** Units the user chose, available to every screen. */
val LocalPrefs = staticCompositionLocalOf { Prefs() }

/** The user's own picture, if they have added one. */
val LocalPhoto = staticCompositionLocalOf<ImageBitmap?> { null }

fun energyText(kcal: Double, unit: EnergyUnit): String =
    "${Units.energy(kcal, unit).roundToInt()} ${if (unit == EnergyUnit.KCAL) "kcal" else "kJ"}"

fun distanceText(metres: Double, unit: DistanceUnit): String =
    "${decimal(Units.distance(metres, unit))} ${if (unit == DistanceUnit.KM) "km" else "mi"}"

fun weightText(kg: Double, unit: WeightUnit): String =
    "${decimal(Units.weight(kg, unit))} ${if (unit == WeightUnit.KG) "kg" else "lb"}"

fun heightText(cm: Float, unit: HeightUnit): String =
    if (unit == HeightUnit.CM) {
        "${cm.roundToInt()} cm"
    } else {
        val (feet, inches) = Units.feetInches(cm.toDouble())
        "$feet′ $inches″"
    }
