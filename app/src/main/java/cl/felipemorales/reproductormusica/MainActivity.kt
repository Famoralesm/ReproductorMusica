package cl.felipemorales.reproductormusica

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import cl.felipemorales.reproductormusica.feature.library.LibraryScreen
import cl.felipemorales.reproductormusica.ui.theme.ReproductorMusicaAndroidTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ReproductorMusicaAndroidTheme {
                LibraryScreen()
            }
        }
    }
}
