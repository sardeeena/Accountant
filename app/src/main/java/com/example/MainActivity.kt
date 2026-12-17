package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.design.AccountantProTheme
import com.example.feature.auth.AuthGateState
import com.example.feature.auth.AuthLoadingScreen
import com.example.feature.auth.AuthViewModel
import com.example.feature.auth.OwnerSetupScreen
import com.example.feature.auth.OwnerUnlockScreen
import com.example.navigation.AccountantShell

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as AccountantProApplication).container

        setContent {
            AccountantProTheme {
                val authViewModel: AuthViewModel = viewModel(
                    factory = AuthViewModel.Factory(container.ownerAuthRepository),
                )
                val authState by authViewModel.uiState.collectAsStateWithLifecycle()

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_STOP -> authViewModel.onAppBackgrounded()
                            Lifecycle.Event.ON_START -> authViewModel.onAppForegrounded()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                when (val gate = authState.gateState) {
                    AuthGateState.Loading -> AuthLoadingScreen()
                    AuthGateState.NeedsSetup -> OwnerSetupScreen(
                        uiState = authState,
                        onCreateOwner = authViewModel::initializeOwner,
                        onClearError = authViewModel::clearError,
                    )
                    is AuthGateState.Locked -> OwnerUnlockScreen(
                        owner = gate.owner,
                        uiState = authState,
                        onUnlockWithPin = authViewModel::unlockWithPin,
                        onBiometricSuccess = authViewModel::onBiometricSuccess,
                        onBiometricError = authViewModel::onBiometricError,
                        onClearError = authViewModel::clearError,
                    )
                    is AuthGateState.Unlocked -> AccountantShell(
                        container = container,
                        onLockWorkspace = authViewModel::lockWorkspace,
                    )
                }
            }
        }
    }
}
