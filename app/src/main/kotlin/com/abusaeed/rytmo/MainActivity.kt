package com.abusaeed.rytmo

import android.app.KeyguardManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.graphics.toArgb
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.abusaeed.rytmo.background.Background
import com.abusaeed.rytmo.background.TripRecorder
import com.abusaeed.rytmo.data.Settings
import com.abusaeed.rytmo.data.ThemeChoice
import com.abusaeed.rytmo.ui.Palette
import com.abusaeed.rytmo.ui.HomeViewModel
import com.abusaeed.rytmo.ui.RytmoApp
import com.abusaeed.rytmo.ui.RytmoTheme
import com.abusaeed.rytmo.ui.tr

class MainActivity : ComponentActivity() {
    private val viewModel: HomeViewModel by viewModels()
    private var locked by mutableStateOf(false)

    private val confirm = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) {
            unlocked = true
            leftAt = 0
            locked = false
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Language.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Background.schedule(this)
        TripRecorder.sync(this)
        TripRecorder.recover(this)
        Palette.accent = Settings(this).accent
        Palette.dark = when (Settings(this).theme) {
            ThemeChoice.DARK -> true
            ThemeChoice.LIGHT -> false
            ThemeChoice.SYSTEM ->
                resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        }
        val bars = if (Palette.dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        window.setBackgroundDrawable(ColorDrawable(Palette.Bg.toArgb()))
        setContent {
            RytmoTheme {
                Surface(Modifier.fillMaxSize()) {
                    // The lock is drawn over the app, so a file picker's answer is not lost behind it.
                    Box {
                        RytmoApp(
                            viewModel,
                            onPrivacyChanged = ::applyPrivacy,
                            onAppearanceChanged = { recreate() },
                        ) {
                            Language.toggle(this@MainActivity)
                            recreate()
                        }
                        if (locked) {
                            LaunchedEffect(Unit) { askToUnlock() }
                            Surface(Modifier.fillMaxSize()) {
                                Column(
                                    Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text("ABEAT INSIGHT")
                                    Button(onClick = ::askToUnlock) { Text(tr("Unlock", "খুলুন")) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val away = leftAt != 0L && SystemClock.elapsedRealtime() - leftAt > GRACE_MS
        if (lockWanted()) {
            if (away) unlocked = false
            locked = !unlocked
        } else {
            locked = false
        }
        applyPrivacy()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) leftAt = SystemClock.elapsedRealtime()
    }

    private fun lockWanted() =
        Settings(this).appLock && getSystemService(KeyguardManager::class.java).isDeviceSecure

    private fun askToUnlock() {
        @Suppress("DEPRECATION")
        val intent = getSystemService(KeyguardManager::class.java).createConfirmDeviceCredentialIntent("Abeat Insight", null)
        if (intent == null) locked = false else confirm.launch(intent)
    }

    private fun applyPrivacy() {
        val settings = Settings(this)
        // Switching the lock on should not lock the person who is using the app right now.
        if (settings.appLock && !locked) unlocked = true
        if (settings.hideScreen) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private companion object {
        // Kept for as long as the app's process lives.
        var unlocked = false
        var leftAt = 0L
        const val GRACE_MS = 30_000L
    }
}
