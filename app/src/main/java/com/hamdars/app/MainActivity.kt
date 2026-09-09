package com.hamdars.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.hamdars.app.ui.HamdarsNavApp
import com.hamdars.app.ui.theme.HamdarsTheme
import dagger.hilt.android.AndroidEntryPoint

/** Single-activity Compose app. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HamdarsTheme {
                HamdarsNavApp()
            }
        }
    }
}
