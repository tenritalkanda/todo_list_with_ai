package com.tenri.daftarbelanja.nlu

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AiDebugExchange(
    val requestJson: String,
    val responseJson: String? = null,
    val errorMessage: String? = null,
)

class AiDebugStore {
    private val _lastExchange = MutableStateFlow<AiDebugExchange?>(null)
    val lastExchange: StateFlow<AiDebugExchange?> = _lastExchange.asStateFlow()

    fun recordRequest(requestJson: String) {
        _lastExchange.value = AiDebugExchange(requestJson = requestJson)
    }

    fun recordResponse(responseJson: String) {
        _lastExchange.update { current ->
            current?.copy(responseJson = responseJson, errorMessage = null)
                ?: AiDebugExchange(requestJson = "", responseJson = responseJson)
        }
    }

    fun recordError(errorMessage: String) {
        _lastExchange.update { current ->
            current?.copy(errorMessage = errorMessage)
                ?: AiDebugExchange(requestJson = "", errorMessage = errorMessage)
        }
    }
}
