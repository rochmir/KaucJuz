package pl.kaucjuz.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dagger.hilt.android.AndroidEntryPoint
import pl.kaucjuz.app.ui.MainViewModel
import pl.kaucjuz.app.ui.components.StartupGate
import pl.kaucjuz.app.ui.navigation.AppNavHost
import pl.kaucjuz.app.ui.theme.KaucJuzTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Link z intentu obslugujemy tylko przy swiezym starcie (po obrocie stan trzyma ViewModel).
        if (savedInstanceState == null && !launchedFromHistory(intent)) mainViewModel.onLink(intent?.data)
        setContent {
            KaucJuzTheme {
                StartupGate {
                    AppNavHost(mainViewModel = mainViewModel)
                }
            }
        }
    }

    private fun launchedFromHistory(intent: Intent?): Boolean =
        intent != null && (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        mainViewModel.onLink(intent.data)
    }
}
