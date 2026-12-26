package com.abusaeed.rytmo.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.abusaeed.rytmo.data.FoodPhoto
import com.abusaeed.rytmo.data.FoodResult
import com.abusaeed.rytmo.data.Settings
import kotlinx.coroutines.launch

private enum class PhotoStep { NONE, AGREE, KEY, SOURCE }

/** Food from a photo. Says what is sent before the first one, and saves only what the person accepts. */
@Composable
fun FoodFromPhoto(age: Int, save: (kcal: Double, name: String) -> Unit) {
    // Google's terms keep this service to adults.
    if (age in 1..17) return
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    val scope = rememberCoroutineScope()
    val bangla = tr("en", "bn") == "bn"
    var step by rememberSaveable { mutableStateOf(PhotoStep.NONE) }
    var looking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<FoodResult?>(null) }

    fun look(photo: Uri) {
        looking = true
        result = null
        scope.launch {
            result = FoodPhoto.look(context, photo, bangla)
            looking = false
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) look(Uri.fromFile(FoodPhoto.cameraFile(context)))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(::look) }

    fun start() {
        step = when {
            !settings.foodPhotoAgreed -> PhotoStep.AGREE
            FoodPhoto.key(context).isEmpty() -> PhotoStep.KEY
            else -> PhotoStep.SOURCE
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = ::start, enabled = !looking) { Text(tr("📷 From a photo", "📷 ছবি থেকে")) }
        if (settings.foodPhotoAgreed) TextButton(onClick = { step = PhotoStep.KEY }) { Text(tr("Key", "Key")) }
    }
    if (looking) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Muted(tr("Looking at the photo…", "ছবি দেখা হচ্ছে…"))
    }

    val close = { step = PhotoStep.NONE }
    when (step) {
        PhotoStep.NONE -> Unit
        PhotoStep.AGREE -> AlertDialog(
            onDismissRequest = close,
            title = { Text(tr("Before the first photo", "প্রথম ছবির আগে")) },
            text = {
                Text(
                    tr(
                        "The photo goes to Google's Gemini AI to estimate calories.\n\n" +
                            "• Only the photo and a short instruction are sent. Not your name, your health data or where the photo was taken.\n" +
                            "• With a free key, Google may use it to improve its services and people may look at it. Keep faces, papers and anything private out of the picture.\n" +
                            "• The answer is only an estimate.",
                        "আনুমানিক ক্যালরি বের করতে ছবিটা Google-এর Gemini AI-তে যাবে।\n\n" +
                            "• যায় শুধু ছবি আর একটা ছোট নির্দেশ। আপনার নাম, স্বাস্থ্য ডেটা বা ছবি কোথায় তোলা, কিছুই যায় না।\n" +
                            "• ফ্রি key হলে Google ছবিটা তাদের সেবা উন্নত করতে ব্যবহার করতে পারে, মানুষও দেখতে পারে। তাই ছবিতে মুখ, কাগজপত্র বা ব্যক্তিগত কিছু রাখবেন না।\n" +
                            "• উত্তরটা শুধু অনুমান।",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    settings.foodPhotoAgreed = true
                    start()
                }) { Text(tr("I agree", "রাজি")) }
            },
            dismissButton = { TextButton(onClick = close) { Text(tr("Not now", "এখন না")) } },
        )
        PhotoStep.KEY -> KeyDialog(close) { key ->
            FoodPhoto.saveKey(context, key)
            step = if (key.isBlank()) PhotoStep.NONE else PhotoStep.SOURCE
        }
        PhotoStep.SOURCE -> AlertDialog(
            onDismissRequest = close,
            title = { Text(tr("Photo of the food", "খাবারের ছবি")) },
            text = { Text(tr("Take one now, or pick one you have.", "এখন তুলুন, অথবা আগের ছবি বেছে নিন।")) },
            confirmButton = {
                TextButton(onClick = {
                    step = PhotoStep.NONE
                    val file = FoodPhoto.cameraFile(context)
                    val address = FileProvider.getUriForFile(context, "${context.packageName}.photos", file)
                    runCatching { camera.launch(address) }
                }) { Text(tr("Camera", "ক্যামেরা")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    step = PhotoStep.NONE
                    gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text(tr("Gallery", "গ্যালারি")) }
            },
        )
    }

    when (val got = result) {
        null -> Unit
        is FoodResult.Found -> FoundDialog(got, { result = null }) { kcal, name ->
            save(kcal, name)
            result = null
        }
        is FoodResult.Failed -> AlertDialog(
            onDismissRequest = { result = null },
            title = { Text(tr("No estimate", "অনুমান করা গেল না")) },
            text = {
                Text(
                    when (got) {
                        FoodResult.Failed.NOT_FOOD -> tr("No food was found in the photo.", "ছবিতে কোনো খাবার পাওয়া যায়নি।")
                        FoodResult.Failed.KEY -> tr("The key was refused. Check it with the Key button.", "Key টা গ্রহণ হয়নি। Key বোতাম থেকে দেখে নিন।")
                        FoodResult.Failed.LIMIT -> tr("The free limit is used up for now. Try again later.", "ফ্রি সীমা আপাতত শেষ। পরে আবার চেষ্টা করুন।")
                        FoodResult.Failed.NETWORK -> tr("Could not reach the service. Check the internet.", "সংযোগ হলো না। internet দেখুন।")
                        FoodResult.Failed.OTHER -> tr("The service could not answer. Try again later.", "উত্তর পাওয়া যায়নি। পরে চেষ্টা করুন।")
                    },
                )
            },
            confirmButton = { TextButton(onClick = { result = null }) { Text(tr("OK", "ঠিক আছে")) } },
        )
    }
}

@Composable
private fun KeyDialog(dismiss: () -> Unit, save: (String) -> Unit) {
    val context = LocalContext.current
    var key by remember { mutableStateOf("") }
    val saved = remember { FoodPhoto.key(context).isNotEmpty() }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(tr("Your Gemini key", "আপনার Gemini key")) },
        text = {
            Column {
                Text(
                    tr(
                        "Make a free key in Google AI Studio and paste it here. It stays on this phone. Do not share it.",
                        "Google AI Studio থেকে একটা ফ্রি key বানিয়ে এখানে paste করুন। Key শুধু এই ফোনে থাকে। কাউকে দেবেন না।",
                    ),
                    fontSize = 14.sp,
                )
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))) }
                }) { Text(tr("Get a key ›", "Key নিন ›")) }
                OutlinedTextField(
                    key,
                    { key = it.trim().take(200) },
                    Modifier.fillMaxWidth(),
                    label = { Text(if (saved) tr("New key", "নতুন key") else "API key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (saved) TextButton(onClick = { save("") }) { Text(tr("Remove the saved key", "জমানো key মুছুন"), color = Palette.Warn) }
            }
        },
        confirmButton = { TextButton(onClick = { save(key) }, enabled = key.isNotBlank()) { Text(tr("Save", "সেভ")) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(tr("Cancel", "বাতিল")) } },
    )
}

@Composable
private fun FoundDialog(found: FoodResult.Found, dismiss: () -> Unit, save: (Double, String) -> Unit) {
    val name = found.items.joinToString(", ") { it.name }.take(80)
    var total by remember(found) { mutableStateOf(found.items.sumOf { it.kcal }.toString()) }
    val kcal = total.toDoubleOrNull()?.takeIf { it in 0.0..5000.0 }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(tr("Estimate", "অনুমান")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                found.items.forEach { Line(it.name, "${it.kcal} kcal", it.portion.ifBlank { null }) }
                OutlinedTextField(
                    total,
                    { total = it.take(5) },
                    Modifier.fillMaxWidth(),
                    label = { Text(tr("Total kcal (change if wrong)", "মোট kcal (ভুল হলে বদলান)")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Muted(tr("A guess from a photo. Portions are hard to judge.", "ছবি দেখে আন্দাজ। পরিমাণ বোঝা কঠিন।"))
            }
        },
        confirmButton = { TextButton(onClick = { save(kcal!!, name) }, enabled = kcal != null) { Text(tr("Save", "সেভ")) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(tr("Discard", "বাদ দিন")) } },
    )
}
