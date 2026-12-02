package io.github.tobinstultiens.setsmith

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay

/** The only activity; every screen is a Navigation 3 entry hosted by [SetsmithNavDisplay]. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SetsmithNavDisplay()
        }
    }
}
