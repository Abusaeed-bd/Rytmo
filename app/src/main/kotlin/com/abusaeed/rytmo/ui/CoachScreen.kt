package com.abusaeed.rytmo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abusaeed.rytmo.ai.CoachModel
import com.abusaeed.rytmo.domain.CoachBrief
import java.time.LocalDate
import java.util.Locale

/** The card on Insights that leads to the coach. */
@Composable
fun CoachDoor(open: () -> Unit) {
    TintCard(Palette.Brand) {
        CardHead(tr("AI coach", "AI কোচ"), Glyph.COACH, Palette.Brand)
        Muted(tr("Talk about your sleep, recovery and activity. It runs on this phone.", "ঘুম, রিকভারি আর চলাফেরা নিয়ে কথা বলুন। চলে এই ফোনেই।"))
        Button(onClick = open, Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(tr("Open the coach", "কোচ খুলুন")) }
    }
}

@Composable
fun CoachScreen(coach: CoachController, state: HomeState, profile: Profile, notes: Notes, onBack: () -> Unit) {
    val talk by coach.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    fun leave() {
        coach.leave()
        onBack()
    }
    BackHandler { leave() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { coach.look() }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { leave() }) { Text(tr("‹ Back", "‹ পেছনে")) }
            Text(tr("AI coach", "AI কোচ"), Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            if (talk.lines.isNotEmpty()) {
                TextButton(onClick = coach::newChat, enabled = !talk.answering) { Text(tr("New chat", "নতুন")) }
            }
        }
        talk.problem?.let { Text(problemText(it), Modifier.padding(vertical = 4.dp), color = Palette.Warn, fontSize = 13.sp) }
        when {
            !CoachModel.phoneCanRun() -> Muted(tr("This phone's processor cannot run the AI coach.", "এই ফোনের processor-এ AI coach চলবে না।"))
            talk.stage == ModelStage.READY -> {
                val brief = {
                    CoachBrief.build(state.days, LocalDate.now(), profile.sleepNeedMin, profile.stepGoal, profile.age, notes.journal, notes.feelings())
                }
                Chat(talk, Modifier.weight(1f), { coach.ask(brief(), it) }, coach::stop)
            }
            else -> Setup(talk, coach)
        }
    }
}

@Composable
private fun problemText(problem: CoachProblem) = when (problem) {
    CoachProblem.NO_ROOM -> tr("Not enough free space. About 3.1 GB is needed.", "ফোনে যথেষ্ট জায়গা নেই। প্রায় ৩.১ GB লাগবে।")
    CoachProblem.DOWNLOAD -> tr("The download did not finish. Check the internet and try again.", "Download শেষ হয়নি। ইন্টারনেট দেখে আবার চেষ্টা করুন।")
    CoachProblem.DAMAGED -> tr("The file that arrived was not right, so it was removed. Try again.", "যে ফাইল এসেছে সেটা ঠিক না, তাই মুছে ফেলা হয়েছে। আবার চেষ্টা করুন।")
    CoachProblem.ANSWER -> tr("The coach could not answer. Start a new chat and try again.", "কোচ উত্তর দিতে পারেনি। নতুন chat খুলে আবার চেষ্টা করুন।")
}

@Composable
private fun Setup(talk: CoachState, coach: CoachController) {
    var mobileData by rememberSaveable { mutableStateOf(false) }
    val title = tr("Abeat AI coach", "Abeat AI কোচ")
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel {
            Text(tr("An AI that stays on your phone", "যে AI আপনার ফোনেই থাকে"), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Muted(
                tr(
                    "Your questions, its answers and your health figures are not sent anywhere. It works without internet once the model is on the phone, and costs nothing.",
                    "আপনার প্রশ্ন, তার উত্তর আর স্বাস্থ্যের ডেটা কোথাও যায় না। মডেল ফোনে নেমে গেলে ইন্টারনেট ছাড়াই চলে, কোনো টাকা লাগে না।",
                ),
            )
            Muted(
                tr(
                    "It needs one download of about 2.6 GB (Google's Gemma 4, from Hugging Face). It is smaller than online AI, so it can be wrong, and it uses more battery while answering.",
                    "একবার প্রায় ২.৬ GB download লাগবে (Google-এর Gemma 4, Hugging Face থেকে)। অনলাইন AI-এর চেয়ে ছোট, তাই ভুল করতে পারে; উত্তর দেওয়ার সময় ব্যাটারি বেশি খরচ হয়।",
                ),
            )
        }
        when (talk.stage) {
            ModelStage.DOWNLOADING -> Panel {
                val part = (talk.bytes.toFloat() / CoachModel.BYTES).coerceIn(0f, 1f)
                Text(
                    when {
                        talk.waitingForWifi -> tr("Waiting for Wi-Fi…", "Wi-Fi-এর অপেক্ষায়…")
                        talk.paused -> tr("Paused, waiting for internet…", "থেমে আছে, ইন্টারনেটের অপেক্ষায়…")
                        else -> tr("Downloading… you can leave this screen.", "নামছে… এই স্ক্রিন থেকে বেরিয়ে গেলেও চলবে।")
                    },
                    fontSize = 14.sp,
                )
                LinearProgressIndicator({ part }, Modifier.fillMaxWidth().padding(vertical = 8.dp))
                Muted(String.format(Locale.ENGLISH, "%.2f / %.2f GB", talk.bytes / 1e9, CoachModel.BYTES / 1e9))
                TextButton(onClick = coach::cancelDownload) { Text(tr("Cancel", "বাতিল")) }
            }
            ModelStage.CHECKING -> Panel {
                Text(tr("Checking the file…", "ফাইল যাচাই হচ্ছে…"), fontSize = 14.sp)
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            else -> Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Use mobile data too", "Mobile data দিয়েও নামাও"), Modifier.weight(1f), fontSize = 14.sp)
                    Switch(mobileData, { mobileData = it })
                }
                if (!mobileData) Muted(tr("Otherwise it waits for Wi-Fi.", "না হলে Wi-Fi-এর জন্য অপেক্ষা করবে।"))
                Button(onClick = { coach.download(mobileData, title) }, Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(tr("Download the model (2.6 GB)", "মডেল নামান (২.৬ GB)"))
                }
            }
        }
    }
}

@Composable
private fun Chat(talk: CoachState, modifier: Modifier, ask: (String) -> Unit, stop: () -> Unit) {
    var typed by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    // Follows the answer as it grows.
    LaunchedEffect(talk.lines.size, talk.lines.lastOrNull()?.text?.length) {
        if (talk.lines.isNotEmpty()) list.scrollToItem(talk.lines.size - 1, 100_000)
    }
    fun send(text: String) {
        if (text.isBlank() || talk.answering) return
        ask(text.trim())
        typed = ""
    }

    if (talk.lines.isEmpty()) {
        Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Muted(
                tr(
                    "Ask in English or Bangla. The first answer takes longer while the model loads.",
                    "বাংলা বা English-এ জিজ্ঞেস করুন। প্রথম উত্তরে একটু বেশি সময় লাগবে, মডেল তখন চালু হয়।",
                ),
            )
            listOf(
                tr("How was my sleep this week?", "এই সপ্তাহে আমার ঘুম কেমন ছিল?"),
                tr("How hard should I push today?", "আজ কতটা পরিশ্রম করা ঠিক হবে?"),
                tr("What would help my recovery?", "রিকভারি ভালো করতে কী করব?"),
            ).forEach { SuggestionChip(onClick = { send(it) }, label = { Text(it) }) }
        }
    } else {
        LazyColumn(modifier.fillMaxWidth(), list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(talk.lines.size) { i ->
                val line = talk.lines[i]
                Box(Modifier.fillMaxWidth(), contentAlignment = if (line.mine) Alignment.CenterEnd else Alignment.CenterStart) {
                    val tint = if (line.mine) Palette.Brand.copy(alpha = 0.22f) else Palette.Ink.copy(alpha = 0.08f)
                    Box(Modifier.widthIn(max = 320.dp).background(tint, RoundedCornerShape(16.dp)).padding(12.dp)) {
                        SelectionContainer { Text(line.text.ifEmpty { "…" }, fontSize = 15.sp) }
                    }
                }
            }
        }
    }

    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            typed,
            { typed = it.take(500) },
            Modifier.weight(1f),
            placeholder = { Text(tr("Ask the coach…", "কোচকে জিজ্ঞেস করুন…"), color = Palette.Muted) },
            maxLines = 4,
        )
        if (talk.answering) {
            TextButton(onClick = stop) { Text(tr("Stop", "থামান")) }
        } else {
            TextButton(onClick = { send(typed) }, enabled = typed.isNotBlank()) { Text(tr("Send", "পাঠান")) }
        }
    }
    Muted(
        tr("AI can be wrong. This is not medical advice.", "AI ভুল করতে পারে। এটা ডাক্তারের পরামর্শ নয়।"),
        Modifier.padding(vertical = 4.dp),
    )
}
