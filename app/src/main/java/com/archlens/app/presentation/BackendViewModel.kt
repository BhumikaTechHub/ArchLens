package com.archlens.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.archlens.app.domain.repository.ArchLensRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class BackendState(
    val loading: Boolean = false,
    val connected: Boolean = false,
    val message: String = "Not connected"
)

@HiltViewModel
class BackendViewModel @Inject constructor(
    private val repository: ArchLensRepository
) : ViewModel() {
    private val _state = MutableStateFlow(BackendState())
    val state: StateFlow<BackendState> = _state

    fun checkConnection() {
        viewModelScope.launch {
            _state.value = BackendState(loading = true, message = "Connecting…")
            val baseUrl = repository.settings.first().backendUrl
            repository.checkBackend(baseUrl).fold(
                onSuccess = { message ->
                    _state.value = BackendState(
                        connected = true,
                        message = message ?: "Backend connected."
                    )
                },
                onFailure = { error ->
                    _state.value = BackendState(
                        connected = false,
                        message = error.message ?: "Connection failed."
                    )
                }
            )
        }
    }
}
