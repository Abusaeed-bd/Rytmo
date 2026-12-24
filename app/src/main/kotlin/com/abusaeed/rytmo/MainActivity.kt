package com.abusaeed.rytmo

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.abusaeed.rytmo.ui.DataCheckScreen
import com.abusaeed.rytmo.ui.HomeScreen
import com.abusaeed.rytmo.ui.HomeViewModel
import com.abusaeed.rytmo.ui.RytmoTheme

class MainActivity : ComponentActivity() {
    private val viewModel: HomeViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Language.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            RytmoTheme {
                Surface(Modifier.fillMaxSize()) {
                    var checking by rememberSaveable { mutableStateOf(false) }
                    if (checking) {
                        DataCheckScreen(viewModel) { checking = false }
                    } else {
                        HomeScreen(viewModel, onDataCheck = { checking = true }) {
                            Language.toggle(this)
                            recreate()
                        }
                    }
                }
            }
        }
    }
}
