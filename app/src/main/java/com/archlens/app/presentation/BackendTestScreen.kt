package com.archlens.app.presentation

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

class BackendTestScreen {
    @Composable
    fun BackendTestScreen(
        viewModel: BackendViewModel = hiltViewModel()
    ) {
        val state by viewModel.state.collectAsState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "ArchLens Backend",
                style = MaterialTheme.typography.headlineMedium
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(text = state.message)

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { viewModel.checkConnection() },
                enabled = !state.loading
            ) {
                Text(if (state.loading) "Connecting..." else "Test Connection")
            }

            if (state.connected) {
                Text(
                    text = "Backend Connected Successfully",
                    color = Color(0xFF16A34A)
                )
            }
        }
    }
}