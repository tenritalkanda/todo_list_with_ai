package com.tenri.daftarbelanja

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.tenri.daftarbelanja.nlu.OpenAiClient
import com.tenri.daftarbelanja.ui.DaftarBelanjaTheme
import com.tenri.daftarbelanja.ui.ShoppingListScreen
import com.tenri.daftarbelanja.ui.ShoppingListViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: ShoppingListViewModel by viewModels {
        val app = application as ShoppingApplication
        val openAiClient = OpenAiClient(apiKeyProvider = { app.apiKeyStore.readKey() })
        ShoppingListViewModel.factory(
            repository = app.repository,
            apiKeyStore = app.apiKeyStore,
            nluEngine = openAiClient,
            audioTranscriptionEngine = openAiClient,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DaftarBelanjaTheme {
                ShoppingListScreen(viewModel)
            }
        }
    }
}
