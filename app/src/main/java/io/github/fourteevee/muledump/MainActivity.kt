package io.github.fourteevee.muledump

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.fourteevee.muledump.ui.MuledumpApp
import io.github.fourteevee.muledump.ui.MuledumpTheme
import io.github.fourteevee.muledump.ui.MuledumpViewModel

class MainActivity : ComponentActivity() {
    private val vm: MuledumpViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        //  the app is always dark: light status and navigation bar icons
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            MuledumpTheme {
                MuledumpApp(vm)
            }
        }
    }
}
