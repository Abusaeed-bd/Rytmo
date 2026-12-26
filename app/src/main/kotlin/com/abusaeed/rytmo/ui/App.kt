package com.abusaeed.rytmo.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abusaeed.rytmo.R

enum class Tab(val icon: Int, val en: String, val bn: String) {
    TODAY(R.drawable.ic_tab_today, "Today", "আজ"),
    SLEEP(R.drawable.ic_tab_sleep, "Sleep", "ঘুম"),
    BODY(R.drawable.ic_tab_body, "Body", "শরীর"),
    ACTIVITY(R.drawable.ic_tab_activity, "Activity", "অ্যাক্টিভিটি"),
    INSIGHTS(R.drawable.ic_tab_insights, "Insights", "বিশ্লেষণ"),
}

private enum class Page { TABS, SETTINGS, PROFILE, CHECK, BAND, TRIPS, COACH }

@Composable
fun RytmoApp(
    viewModel: HomeViewModel,
    onPrivacyChanged: () -> Unit,
    onAppearanceChanged: () -> Unit,
    onToggleLanguage: () -> Unit,
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val photo by viewModel.photo.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalPrefs provides prefs, LocalPhoto provides photo) {
        Box(Modifier.fillMaxSize()) {
            Backdrop()
            CompositionLocalProvider(LocalContentColor provides Palette.Ink) {
                Screens(viewModel, onPrivacyChanged, onAppearanceChanged, onToggleLanguage)
            }
        }
    }
}

@Composable
private fun Screens(
    viewModel: HomeViewModel,
    onPrivacyChanged: () -> Unit,
    onAppearanceChanged: () -> Unit,
    onToggleLanguage: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val privacy by viewModel.privacy.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var page by rememberSaveable { mutableStateOf(Page.TABS) }
    var trip by rememberSaveable { mutableLongStateOf(NONE) }
    val context = LocalContext.current
    val permissions = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { viewModel.refresh() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.reloadPrivacy()
        viewModel.refresh()
        viewModel.band.automatic()
        viewModel.weather.refresh()
    }
    LaunchedEffect(privacy.appLock, privacy.hideScreen) { onPrivacyChanged() }

    val openHealthConnect: () -> Unit = {
        runCatching { context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) }
    }

    if (page == Page.CHECK) {
        DataCheckScreen(viewModel) { page = Page.SETTINGS }
        return
    }
    if (page == Page.COACH) {
        // It scrolls by itself and keeps the box for typing at the bottom.
        CoachScreen(viewModel.coach, state, profile, notes) { page = Page.TABS }
        return
    }
    BackHandler(enabled = page == Page.TABS && tab != Tab.TODAY) { tab = Tab.TODAY }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = Palette.Ink,
        bottomBar = { if (page == Page.TABS) FloatingBar(tab) { tab = it } },
    ) { padding ->
        // A new scroll position for every screen.
        key(page, tab, trip) {
            Column(
                Modifier
                    .fillMaxSize()
                    // On the tabs the page stops above the floating bar. A long screenshot then takes
                    // only the page, not the bar again on every screenful.
                    .padding(
                        top = padding.calculateTopPadding(),
                        bottom = if (page == Page.TABS) padding.calculateBottomPadding() else 0.dp,
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (page == Page.TABS && tab == Tab.TODAY) {
                    Greeting(profile.name) { page = Page.SETTINGS }
                } else if (page == Page.TABS) {
                    ScreenHeader(tab, profile.name) { page = Page.SETTINGS }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_mark), null, Modifier.size(28.dp), tint = Palette.Brand)
                        Spacer(Modifier.width(10.dp))
                        Text("ABEAT INSIGHT", fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp)
                    }
                }

                if (page == Page.PROFILE) {
                    ProfileScreen(profile, notes, viewModel) { page = Page.SETTINGS }
                } else if (page == Page.TRIPS) {
                    TripsScreen(viewModel, trip, { trip = it }) { page = Page.TABS }
                } else if (page == Page.BAND) {
                    BandScreen(viewModel) { page = Page.SETTINGS }
                } else if (page == Page.SETTINGS) {
                    SettingsScreen(
                        profile = profile,
                        privacy = privacy,
                        viewModel = viewModel,
                        onProfile = { page = Page.PROFILE },
                        onDataCheck = { page = Page.CHECK },
                        onBand = { page = Page.BAND },
                        onHealthConnect = openHealthConnect,
                        onToggleLanguage = onToggleLanguage,
                        onAppearanceChanged = onAppearanceChanged,
                        onBack = { page = Page.TABS },
                    )
                } else {
                    when (state.phase) {
                        Phase.LOADING -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        Phase.UNAVAILABLE -> Panel {
                            Text(tr("Health Connect is not available on this phone, or it needs an update.", "এই ফোনে Health Connect নেই, অথবা আপডেট দরকার।"))
                        }
                        Phase.NEEDS_PERMISSION -> Panel {
                            Text(tr("Allow Health Connect", "Health Connect অনুমতি দিন"), fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                            Muted(
                                tr(
                                    "Abeat Insight only reads your health data, and it stays on this phone.",
                                    "Abeat Insight শুধু আপনার স্বাস্থ্য ডেটা পড়ে, আর ডেটা এই ফোনেই থাকে।",
                                ),
                            )
                            Button(onClick = { permissions.launch(viewModel.requestedPermissions) }) {
                                Text(tr("Allow access", "অনুমতি দিন"))
                            }
                            TextButton(onClick = openHealthConnect) { Text(tr("Open Health Connect", "Health Connect খুলুন")) }
                        }
                        Phase.READY -> {
                            if (state.syncing) LinearProgressIndicator(Modifier.fillMaxWidth())
                            else state.syncedAt?.let { Muted(tr("Updated ${clock(it)}", "আপডেট ${clock(it)}")) }
                            if (state.failed) Panel { Text(tr("Could not read the data. Showing what is saved.", "ডেটা পড়া যায়নি। জমানো ডেটা দেখাচ্ছে।"), color = Palette.Warn) }
                            if (state.partialPermission) {
                                Panel {
                                    Muted(tr("Some data types are not allowed, so they show as missing.", "কিছু ডেটার অনুমতি নেই, তাই সেগুলো দেখাচ্ছে না।"))
                                    TextButton(onClick = { permissions.launch(viewModel.requestedPermissions) }) {
                                        Text(tr("Allow", "অনুমতি দিন"))
                                    }
                                }
                            }
                            when (tab) {
                                Tab.TODAY -> TodayScreen(state, profile, notes, privacy, viewModel, { tab = it }, { page = Page.BAND })
                                Tab.SLEEP -> SleepScreen(state, profile, viewModel::saveProfile)
                                Tab.BODY -> BodyScreen(state, profile, notes, viewModel)
                                Tab.ACTIVITY -> ActivityScreen(state, profile, viewModel, { page = Page.PROFILE }) {
                                    trip = it
                                    page = Page.TRIPS
                                }
                                Tab.INSIGHTS -> InsightsScreen(state, profile, notes, viewModel) { page = Page.COACH }
                            }
                        }
                    }
                }
                if (page != Page.TABS) Spacer(Modifier.height(padding.calculateBottomPadding()))
            }
        }
    }
}
