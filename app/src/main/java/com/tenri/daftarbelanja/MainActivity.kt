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
    // Widget pakai counter, bukan boolean: Compose hanya trigger ulang saat
    // nilai berubah, jadi tiap tap menaikkan counter supaya dianggap event baru.
    private val voiceShoppingSignal = mutableIntStateOf(0)
    private val openMapsSignal = mutableIntStateOf(0)
    private val askAnythingSignal = mutableIntStateOf(0)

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
            backupStore = app.backupStore,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleWidgetIntent(intent)
        enableEdgeToEdge()
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            DaftarBelanjaTheme(themeMode = themeMode) {
                ShoppingListScreen(
                    viewModel = viewModel,
                    voiceShoppingSignal = voiceShoppingSignal.intValue,
                    openMapsSignal = openMapsSignal.intValue,
                    askAnythingSignal = askAnythingSignal.intValue,
                    onWidgetSignalConsumed = {
                        voiceShoppingSignal.intValue = 0
                        openMapsSignal.intValue = 0
                        askAnythingSignal.intValue = 0
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        when (intent?.action) {
            QuickMicWidgetProvider.ACTION_VOICE_SHOPPING -> voiceShoppingSignal.intValue += 1
            QuickMicWidgetProvider.ACTION_SEARCH_MAP -> openMapsSignal.intValue += 1
            QuickMicWidgetProvider.ACTION_ASK_ANYTHING -> askAnythingSignal.intValue += 1
        }
    }
}
