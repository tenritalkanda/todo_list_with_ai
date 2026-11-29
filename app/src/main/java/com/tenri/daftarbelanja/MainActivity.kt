package com.tenri.daftarbelanja

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenri.daftarbelanja.nlu.AiDebugStore
import com.tenri.daftarbelanja.nlu.CodingPortalClient
import com.tenri.daftarbelanja.ui.DaftarBelanjaTheme
import com.tenri.daftarbelanja.ui.SharedPreferencesThemeStore
import com.tenri.daftarbelanja.ui.ShoppingListScreen
import com.tenri.daftarbelanja.ui.ShoppingListViewModel
import com.tenri.daftarbelanja.widget.QuickMicWidgetProvider

class MainActivity : ComponentActivity() {
    private val quickVoiceSignal = mutableIntStateOf(0)

    private val viewModel: ShoppingListViewModel by viewModels {
        val app = application as ShoppingApplication
        val aiDebugStore = AiDebugStore()
        val codingPortalClient = CodingPortalClient(
            apiKeyProvider = { app.apiKeyStore.readKey() },
            debugStore = aiDebugStore,
        )
        ShoppingListViewModel.factory(
            repository = app.repository,
            apiKeyStore = app.apiKeyStore,
            nluEngine = codingPortalClient,
            aiDebugStore = aiDebugStore,
            themeStore = SharedPreferencesThemeStore(app),
            receiptRepository = app.receiptRepository,
            receiptScanEngine = codingPortalClient,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleQuickVoiceIntent(intent)
        enableEdgeToEdge()
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            DaftarBelanjaTheme(themeMode = themeMode) {
                ShoppingListScreen(
                    viewModel = viewModel,
                    startVoiceSignal = quickVoiceSignal.intValue,
                    onVoiceStartConsumed = { quickVoiceSignal.intValue = 0 },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleQuickVoiceIntent(intent)
    }

    private fun handleQuickVoiceIntent(intent: Intent?) {
        if (intent?.action == QuickMicWidgetProvider.ACTION_QUICK_VOICE) {
            quickVoiceSignal.intValue += 1
        }
    }
}
