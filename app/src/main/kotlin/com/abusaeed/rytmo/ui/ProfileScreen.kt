package com.abusaeed.rytmo.ui

import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.R
import com.abusaeed.rytmo.domain.HeightUnit
import com.abusaeed.rytmo.domain.Units
import com.abusaeed.rytmo.domain.WeightUnit
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

private val BORN = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

private enum class Ask { NONE, NAME, BORN, HEIGHT, WEIGHT, STEPS }

private fun String.decimalNumber() = replace(',', '.').trim().toDoubleOrNull()

private fun String.wholeNumber() = trim().toIntOrNull()

@Composable
fun ProfileScreen(profile: Profile, notes: Notes, viewModel: HomeViewModel, onBack: () -> Unit) {
    val prefs = LocalPrefs.current
    val context = LocalContext.current
    var ask by rememberSaveable { mutableStateOf(Ask.NONE) }
    val weight = notes.logs.filter { it.type == "weight" }.maxByOrNull { it.time }?.value
    val notSet = tr("Not set", "দেওয়া হয়নি")

    BackHandler(onBack = onBack)
    TextButton(onClick = onBack) { Text(tr("‹ Back", "‹ ফিরে যান")) }

    Account(profile, viewModel)

    Section(tr("About you", "আপনার তথ্য")) {
        SettingRow(tr("Name", "নাম"), profile.name.ifEmpty { notSet }, onClick = { ask = Ask.NAME })
        Divide()
        SettingRow(
            tr("Date of birth", "জন্ম তারিখ"),
            profile.birthDate?.let { BORN.format(it) } ?: notSet,
            sub = if (profile.age == 0) {
                tr("Needed for heart rate zones", "হার্ট রেট জোনের জন্য লাগে")
            } else {
                tr("${profile.age} years", "${profile.age} বছর")
            },
            onClick = { ask = Ask.BORN },
        )
        Divide()
        SettingRow(
            tr("Height", "উচ্চতা"),
            if (profile.heightCm > 0) heightText(profile.heightCm, prefs.heightUnit) else notSet,
            onClick = { ask = Ask.HEIGHT },
        )
        Divide()
        SettingRow(tr("Weight", "ওজন"), weight?.let { weightText(it, prefs.weightUnit) } ?: notSet, onClick = { ask = Ask.WEIGHT })
    }

    Section(tr("Goals", "লক্ষ্য")) {
        SettingRow(tr("Steps a day", "দিনে পদক্ষেপ"), number(profile.stepGoal.toLong()), onClick = { ask = Ask.STEPS })
        Divide()
        ChoiceRow(
            tr("Sleep need", "ঘুমের দরকার"),
            (360..600 step 15).map { it to hm(it) },
            profile.sleepNeedMin,
        ) { viewModel.saveProfile(profile.copy(sleepNeedMin = it)) }
        Divide()
        SettingRow(
            tr("Wake up at", "ঘুম থেকে উঠবেন"),
            clock(profile.wakeAt),
            onClick = {
                TimePickerDialog(
                    context,
                    { _, hour, minute -> viewModel.saveProfile(profile.copy(wakeAt = hour * 60 + minute)) },
                    profile.wakeAt / 60,
                    profile.wakeAt % 60,
                    false,
                ).show()
            },
        )
    }

    Section(tr("Tracking", "হিসাব রাখা")) {
        SwitchRow(tr("Menstrual cycle", "মাসিক চক্র"), profile.trackCycle, { viewModel.saveProfile(profile.copy(trackCycle = it)) })
    }

    val close = { ask = Ask.NONE }
    when (ask) {
        Ask.NONE -> Unit
        Ask.NAME -> FieldsDialog(
            tr("Name", "নাম"),
            listOf(Field(tr("Your name", "আপনার নাম"), profile.name, number = false)),
            read = { it[0].trim() },
            save = { viewModel.saveProfile(profile.copy(name = it)) },
            dismiss = close,
        )
        Ask.BORN -> FieldsDialog(
            tr("Date of birth", "জন্ম তারিখ"),
            listOf(
                Field(tr("Day", "দিন"), profile.birthDate?.dayOfMonth?.toString().orEmpty()),
                Field(tr("Month (1–12)", "মাস (১–১২)"), profile.birthDate?.monthValue?.toString().orEmpty()),
                Field(tr("Year, for example 1995", "সাল, যেমন 1995"), profile.birthDate?.year?.toString().orEmpty()),
            ),
            read = { (day, month, year) ->
                runCatching { LocalDate.of(year.wholeNumber()!!, month.wholeNumber()!!, day.wholeNumber()!!) }
                    .getOrNull()
                    ?.takeIf { Units.age(it, LocalDate.now()) in 10..100 }
            },
            save = { viewModel.saveProfile(profile.copy(birthDate = it)) },
            dismiss = close,
        )
        Ask.HEIGHT -> if (prefs.heightUnit == HeightUnit.CM) {
            FieldsDialog(
                tr("Height", "উচ্চতা"),
                listOf(Field("cm", if (profile.heightCm > 0) decimal(profile.heightCm.toDouble()) else "")),
                read = { it[0].decimalNumber()?.takeIf { cm -> cm in 90.0..250.0 }?.toFloat() },
                save = { viewModel.saveProfile(profile.copy(heightCm = it)) },
                dismiss = close,
            )
        } else {
            val current = if (profile.heightCm > 0) Units.feetInches(profile.heightCm.toDouble()) else null
            FieldsDialog(
                tr("Height", "উচ্চতা"),
                listOf(
                    Field(tr("Feet", "ফুট"), current?.first?.toString().orEmpty()),
                    Field(tr("Inches", "ইঞ্চি"), current?.second?.toString().orEmpty()),
                ),
                read = { (feet, inches) ->
                    val f = feet.wholeNumber()
                    val i = if (inches.isBlank()) 0 else inches.wholeNumber()
                    if (f != null && i != null && f in 3..8 && i in 0..11) Units.centimetres(f, i).toFloat() else null
                },
                save = { viewModel.saveProfile(profile.copy(heightCm = it)) },
                dismiss = close,
            )
        }
        Ask.WEIGHT -> FieldsDialog(
            tr("Weight", "ওজন"),
            listOf(Field(if (prefs.weightUnit == WeightUnit.KG) "kg" else "lb", "")),
            read = {
                it[0].decimalNumber()?.let { value -> Units.kilograms(value, prefs.weightUnit) }?.takeIf { kg -> kg in 20.0..300.0 }
            },
            save = { viewModel.addLog("weight", it) },
            dismiss = close,
            note = tr("Each entry is kept, so changes show over time.", "প্রতিবারের ওজন জমা থাকে, তাই বদল দেখা যাবে।"),
        )
        Ask.STEPS -> FieldsDialog(
            tr("Steps a day", "দিনে পদক্ষেপ"),
            listOf(Field(tr("Steps", "পদক্ষেপ"), profile.stepGoal.toString())),
            read = { it[0].wholeNumber()?.takeIf { steps -> steps in 1000..50000 } },
            save = { viewModel.saveProfile(profile.copy(stepGoal = it)) },
            dismiss = close,
        )
    }
}

@Composable
private fun Account(profile: Profile, viewModel: HomeViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clientId = stringResource(R.string.google_web_client_id)
    var busy by rememberSaveable { mutableStateOf(false) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    val hasPhoto = LocalPhoto.current != null
    val photoFailed by viewModel.photoFailed.collectAsStateWithLifecycle()
    // Android's own picker: the app sees only the one picture that is chosen.
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (it != null) viewModel.setPhoto(it)
    }
    val choose = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Avatar(profile.name, 104, Modifier.clip(CircleShape).clickable(onClick = choose))
        Row {
            TextButton(onClick = choose) {
                Text(if (hasPhoto) tr("Change photo", "ছবি বদলান") else tr("Add your photo", "নিজের ছবি দিন"))
            }
            if (hasPhoto) {
                TextButton(onClick = viewModel::removePhoto) { Text(tr("Remove", "সরান"), color = Palette.Coral) }
            }
        }
        if (photoFailed) Text(tr("Could not use that picture.", "ছবিটা নেওয়া গেল না।"), color = Palette.Amber, fontSize = 13.sp)
        Text(profile.name.ifEmpty { tr("Your profile", "আপনার প্রোফাইল") }, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        if (profile.googleEmail.isNotEmpty()) {
            Muted(profile.googleEmail)
            TextButton(onClick = viewModel::signOut) { Text(tr("Sign out", "Sign out করুন")) }
        } else {
            Button(
                onClick = {
                    busy = true
                    problem = null
                    scope.launch {
                        when (val result = googleSignIn(context, clientId)) {
                            is SignIn.Done -> viewModel.signedIn(result.name, result.email)
                            is SignIn.Failed -> problem = result.reason
                        }
                        busy = false
                    }
                },
                enabled = clientId.isNotEmpty() && !busy,
            ) { Text(tr("Sign in with Google", "Google দিয়ে login করুন")) }
            if (clientId.isEmpty()) Muted(tr("Google sign-in is not set up yet.", "Google login এখনো চালু করা হয়নি।"))
        }
        problem?.let { Text(tr("Sign-in did not finish: $it", "Login হয়নি: $it"), color = Palette.Amber, fontSize = 13.sp) }
    }
    Muted(
        tr(
            "Signing in only shows your name and email here. Health data is not sent anywhere. Backup is separate, in Settings.",
            "Login করলে শুধু আপনার নাম আর email এখানে দেখায়। স্বাস্থ্য ডেটা কোথাও পাঠানো হয় না। Backup আলাদা, Settings-এ আছে।",
        ),
    )
}
