package com.abusaeed.rytmo.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abusaeed.rytmo.domain.AirLevel
import com.abusaeed.rytmo.domain.Sky
import com.abusaeed.rytmo.domain.Weather
import com.abusaeed.rytmo.domain.WeatherTip
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The line of weather at the top of Today. Off until switched on; a tap opens the next hours.
 */
@Composable
fun WeatherRow(controller: WeatherController) {
    val state by controller.state.collectAsStateWithLifecycle()
    var setup by rememberSaveable { mutableStateOf(false) }
    var open by rememberSaveable { mutableStateOf(false) }
    val now = state.now

    Column(
        Modifier
            .fillMaxWidth()
            .glass()
            .animateContentSize()
            .clickable {
                when {
                    !state.on -> setup = true
                    // Without a position, trying again alone does not help; offer a city.
                    now == null && state.problem == WeatherProblem.NO_LOCATION -> setup = true
                    now == null -> controller.refresh(force = true)
                    else -> open = !open
                }
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val forecast = now?.forecast
            WeatherIcon(forecast?.let { Weather.sky(it.code) } ?: Sky.PARTLY, forecast?.isDay ?: true, 38.dp)
            if (forecast != null) Text("${forecast.temp.roundToInt()}°", fontFamily = NumberFont, fontSize = 28.sp)
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        forecast != null -> skyName(Weather.sky(forecast.code))
                        state.loading -> tr("Getting the weather…", "আবহাওয়া আনা হচ্ছে…")
                        !state.on && state.problem == null -> tr("Show the weather here", "এখানে আবহাওয়া দেখান")
                        else -> problemText(state.problem)
                    },
                    fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                )
                val under = when {
                    state.problem != null && forecast != null -> problemText(state.problem)
                    !state.on && state.problem != null -> tr("Tap to try another", "আরেকটা লিখতে চাপুন")
                    !state.on && state.loading -> ""
                    !state.on -> tr("Uses the internet and your rough location", "internet আর আনুমানিক অবস্থান লাগবে")
                    forecast != null -> listOfNotNull(
                        state.city.ifEmpty { null },
                        forecast.from(LocalDateTime.now(), 1).firstOrNull()?.rainChance?.let { tr("Rain $it%", "বৃষ্টি $it%") },
                        now.airIndex?.let { tr("Air: ", "বাতাস: ") + airName(Weather.air(it)) },
                    ).joinToString(" · ")
                    state.problem == WeatherProblem.NO_LOCATION -> tr("Tap to choose a place", "জায়গা বেছে নিতে চাপুন")
                    else -> tr("Tap to try again", "আবার চেষ্টা করতে চাপুন")
                }
                Text(under, color = Palette.Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(if (open && now != null) "⌄" else "›", color = Palette.Muted, fontSize = 20.sp)
        }
        if (open && now != null) WeatherDetail(state, controller) { setup = true }
    }

    if (setup) WeatherSetup(controller) { setup = false }
}

@Composable
private fun WeatherDetail(state: WeatherState, controller: WeatherController, change: () -> Unit) {
    val now = state.now ?: return
    val forecast = now.forecast
    val hours = forecast.from(LocalDateTime.now(), 6)
    val uv = hours.firstOrNull()?.uv
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Fact(tr("Feels like", "অনুভূত"), "${forecast.feels.roundToInt()}°")
        Fact(tr("Humidity", "আর্দ্রতা"), forecast.humidity?.let { "$it%" } ?: "—")
        Fact("UV", uv?.let { "${it.roundToInt()}" } ?: "—")
        Fact(tr("Air index", "বাতাসের সূচক"), now.airIndex?.toString() ?: "—")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        hours.forEach { hour ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(HOUR.format(hour.time), color = Palette.Muted, fontSize = 11.sp)
                WeatherIcon(Weather.sky(hour.code), hour.isDay, 28.dp, moving = false)
                Text("${hour.temp.roundToInt()}°", fontFamily = NumberFont, fontSize = 15.sp)
            }
        }
    }
    Weather.tips(forecast.feels, now.airIndex, uv, hours.firstOrNull()?.rainChance).forEach { tip ->
        Text(tipText(tip), color = Palette.Warn, fontSize = 12.5.sp, lineHeight = 18.sp)
    }
    Muted(
        tr(
            "Updated ${clock(java.time.Instant.ofEpochMilli(now.fetchedAt))}. Weather data by Open-Meteo.com (CC BY 4.0).",
            "${clock(java.time.Instant.ofEpochMilli(now.fetchedAt))}-এ আপডেট। তথ্য: Open-Meteo.com (CC BY 4.0)।",
        ),
    )
    Row {
        TextButton(onClick = { controller.refresh(force = true) }) { Text(tr("Refresh", "নতুন করে")) }
        TextButton(onClick = change) { Text(tr("Change place", "জায়গা বদলান")) }
        TextButton(onClick = controller::turnOff) { Text(tr("Turn off", "বন্ধ করুন")) }
    }
}

/** Says what leaves the phone before anything does. */
@Composable
fun WeatherSetup(controller: WeatherController, dismiss: () -> Unit) {
    var typing by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            controller.useLocation()
            dismiss()
        } else {
            typing = true
        }
    }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(tr("Weather", "আবহাওয়া"), fontFamily = HeadingFont) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    tr(
                        "Abeat Insight asks Open-Meteo.com over the internet. It sends only your area, rounded to about 10 km, or the city you type. Your health data is never sent. As with any website, the service can see your internet address.",
                        "Abeat Insight internet দিয়ে Open-Meteo.com থেকে আবহাওয়া আনে। পাঠায় শুধু আপনার এলাকা (প্রায় ১০ কিমি পর্যন্ত মোটা করে), অথবা আপনার লেখা শহরের নাম। স্বাস্থ্যের কোনো ডেটা কখনো যায় না। যেকোনো website-এর মতো তারা আপনার internet address দেখতে পায়।",
                    ),
                    fontSize = 13.5.sp, lineHeight = 20.sp,
                )
                if (typing) {
                    OutlinedTextField(
                        name, { name = it.take(60) },
                        label = { Text(tr("City (in English)", "শহরের নাম (ইংরেজিতে)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            if (typing) {
                TextButton(
                    onClick = {
                        controller.useCity(name)
                        dismiss()
                    },
                    enabled = name.trim().length >= 2,
                ) { Text(tr("Show", "দেখান")) }
            } else {
                TextButton(onClick = { ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }) {
                    Text(tr("Use my location", "আমার অবস্থান নিন"))
                }
            }
        },
        dismissButton = {
            Row {
                if (!typing) TextButton(onClick = { typing = true }) { Text(tr("Type a city", "শহর লিখব")) }
                TextButton(onClick = dismiss) { Text(tr("Cancel", "বাতিল")) }
            }
        },
    )
}

@Composable
private fun Fact(name: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontFamily = NumberFont, fontSize = 18.sp)
        Text(name, color = Palette.Muted, fontSize = 11.sp)
    }
}

private val HOUR = DateTimeFormatter.ofPattern("h a", Locale.ENGLISH)

@Composable
fun skyName(sky: Sky): String = when (sky) {
    Sky.CLEAR -> tr("Clear", "পরিষ্কার")
    Sky.PARTLY -> tr("Partly cloudy", "আংশিক মেঘলা")
    Sky.CLOUDY -> tr("Cloudy", "মেঘলা")
    Sky.FOG -> tr("Fog", "কুয়াশা")
    Sky.RAIN -> tr("Rain", "বৃষ্টি")
    Sky.STORM -> tr("Thunderstorm", "বজ্রঝড়")
    Sky.SNOW -> tr("Snow", "তুষার")
}

@Composable
private fun airName(level: AirLevel): String = when (level) {
    AirLevel.GOOD -> tr("Good", "ভালো")
    AirLevel.MODERATE -> tr("Moderate", "মাঝারি")
    AirLevel.SENSITIVE -> tr("Poor for some", "কারও কারও জন্য খারাপ")
    AirLevel.UNHEALTHY -> tr("Unhealthy", "অস্বাস্থ্যকর")
    AirLevel.VERY_UNHEALTHY -> tr("Very unhealthy", "খুব অস্বাস্থ্যকর")
    AirLevel.HAZARDOUS -> tr("Hazardous", "বিপজ্জনক")
}

@Composable
private fun tipText(tip: WeatherTip): String = when (tip) {
    WeatherTip.HEAT -> tr("It feels very hot. Drink water and take exercise gently.", "খুব গরম অনুভূত হচ্ছে। পানি খান, ভারী ব্যায়াম কম করুন।")
    WeatherTip.BAD_AIR -> tr("The air is poor. Hard exercise is better indoors today.", "বাতাস খারাপ। আজ ভারী ব্যায়াম ঘরের ভেতরে করাই ভালো।")
    WeatherTip.STRONG_SUN -> tr("The sun is strong. Shade and cover help.", "রোদ কড়া। ছায়ায় থাকুন বা ঢেকে বের হন।")
    WeatherTip.RAIN -> tr("Rain is likely this hour.", "এই ঘণ্টায় বৃষ্টি হতে পারে।")
}

@Composable
fun problemText(problem: WeatherProblem?): String = when (problem) {
    WeatherProblem.NO_LOCATION -> tr("No location. Switch location on, or type a city.", "অবস্থান পাওয়া যায়নি। location চালু করুন, অথবা শহর লিখুন।")
    WeatherProblem.NO_CITY -> tr("That city was not found.", "শহরটা পাওয়া যায়নি।")
    else -> tr("Could not get the weather. Check the internet.", "আবহাওয়া আনা যায়নি। internet দেখুন।")
}

/** Small moving pictures of the sky, drawn on a 40 by 36 grid. */
@Composable
fun WeatherIcon(sky: Sky, isDay: Boolean, size: Dp, moving: Boolean = true) {
    val transition = rememberInfiniteTransition(label = "sky")
    val turn by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(12_000, easing = LinearEasing)), label = "turn")
    val drift by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "drift")
    val fall by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "fall")
    val name = skyName(sky)
    val sun = if (Palette.dark) Color(0xFFF4D06F) else Color(0xFFE8A317)
    val moon = if (Palette.dark) Color(0xFFDCE8CC) else Color(0xFF6D7FA8)
    val cloud = if (Palette.dark) Color(0xFFEEF5E8) else Color(0xFFA9BCC8)
    val grey = if (Palette.dark) Color(0xFF9DB3A6) else Color(0xFF7D93A0)
    val rain = if (Palette.dark) Color(0xFF8FD0F4) else Color(0xFF1E7FB8)
    Canvas(Modifier.size(size, size * 0.9f).semantics { contentDescription = name }) {
        val u = this.size.width / 40f
        val t = if (moving) turn else 0f
        val d = if (moving) drift else 0.5f
        val f = if (moving) fall else 0.35f
        when (sky) {
            Sky.CLEAR -> if (isDay) sun(Offset(20 * u, 18 * u), 8 * u, sun, t * 360f) else moon(Offset(20 * u, 18 * u), 12 * u, moon)
            Sky.PARTLY -> {
                if (isDay) sun(Offset(27 * u, 11 * u), 5.5f * u, sun, t * 360f) else moon(Offset(27 * u, 11 * u), 8 * u, moon)
                translate(left = (d - 0.5f) * 3 * u) { cloud(Offset(3 * u, 14 * u), u, cloud) }
            }
            Sky.CLOUDY -> {
                translate(left = (0.5f - d) * 3 * u) { cloud(Offset(9 * u, 5 * u), u * 0.85f, grey) }
                translate(left = (d - 0.5f) * 3 * u) { cloud(Offset(3 * u, 13 * u), u, cloud) }
            }
            Sky.FOG -> listOf(9f, 18f, 27f).forEachIndexed { i, y ->
                val shift = ((if (i == 1) 1 - d else d) - 0.5f) * 6 * u
                drawLine(grey, Offset(7 * u + shift, y * u), Offset(33 * u + shift, y * u), 3.4f * u, StrokeCap.Round)
            }
            Sky.RAIN, Sky.STORM, Sky.SNOW -> {
                cloud(Offset(3 * u, 4 * u), u, if (sky == Sky.STORM) grey else cloud)
                if (sky == Sky.STORM) {
                    val bolt = Path().apply {
                        moveTo(21 * u, 21 * u); lineTo(15 * u, 29 * u); lineTo(19.5f * u, 29 * u)
                        lineTo(17.5f * u, 36 * u); lineTo(25 * u, 26 * u); lineTo(20.5f * u, 26 * u); lineTo(23.5f * u, 21 * u); close()
                    }
                    drawPath(bolt, sun.copy(alpha = if (f < 0.5f) 1f else 0.35f))
                } else {
                    listOf(11f, 20f, 29f).forEachIndexed { i, x ->
                        val step = (f + i * 0.33f) % 1f
                        val y = (25f + step * 8f) * u
                        if (sky == Sky.RAIN) {
                            drawLine(rain.copy(alpha = 1f - step * 0.7f), Offset(x * u, y), Offset((x - 1.5f) * u, y + 3.5f * u), 2.4f * u, StrokeCap.Round)
                        } else {
                            drawCircle(cloud.copy(alpha = 1f - step * 0.7f), 1.7f * u, Offset(x * u, y + u))
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.sun(centre: Offset, radius: Float, color: Color, degrees: Float) {
    drawCircle(color, radius, centre)
    rotate(degrees, centre) {
        repeat(8) {
            val a = it * PI.toFloat() / 4
            val way = Offset(cos(a), sin(a))
            drawLine(color, centre + way * (radius * 1.45f), centre + way * (radius * 1.9f), radius * 0.28f, StrokeCap.Round)
        }
    }
}

private fun DrawScope.moon(centre: Offset, radius: Float, color: Color) {
    val full = Path().apply { addOval(androidx.compose.ui.geometry.Rect(centre, radius)) }
    val bite = Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(centre + Offset(radius * 0.55f, -radius * 0.35f), radius * 0.85f))
    }
    drawPath(Path.combine(PathOperation.Difference, full, bite), color)
}

/** A cloud about 32 wide and 20 tall from [at], in units of [u]. */
private fun DrawScope.cloud(at: Offset, u: Float, color: Color) {
    drawCircle(color, 7 * u, at + Offset(8 * u, 13 * u))
    drawCircle(color, 9.5f * u, at + Offset(17 * u, 9.5f * u))
    drawCircle(color, 6 * u, at + Offset(26 * u, 14 * u))
    drawRoundRect(color, at + Offset(1 * u, 12 * u), Size(31 * u, 8 * u), CornerRadius(4 * u))
}
