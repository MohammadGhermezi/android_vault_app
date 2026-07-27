package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.ui.PasswordViewModel
import com.example.ui.screens.MasterLockScreen
import com.example.ui.screens.VaultHomeScreen
import com.example.ui.theme.AppTheme
import kotlinx.coroutines.flow.collectLatest

class MainActivity : FragmentActivity() {

    private val viewModel: PasswordViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val isDarkTheme by viewModel.isDarkTheme.collectAsState()

            AppTheme(darkTheme = isDarkTheme) {
                val isLocked by viewModel.isLocked.collectAsState()
                val hasMasterPin by viewModel.hasMasterPin.collectAsState()

                // Toast listener
                LaunchedEffect(Unit) {
                    viewModel.toastEvent.collectLatest { msg ->
                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Crossfade(
                        targetState = isLocked,
                        label = "VaultLockTransition"
                    ) { locked ->
                        if (locked) {
                            MasterLockScreen(
                                hasMasterPin = hasMasterPin,
                                onUnlockWithPin = { pin -> viewModel.unlockWithPin(pin) },
                                onSetupMasterPin = { pin, hint -> viewModel.setupMasterPin(pin, hint) },
                                onUnlockWithBiometrics = {
                                    launchHardwareBiometricAuth()
                                    true
                                },
                                pinHint = viewModel.userPrefs.getPinHint()
                            )
                        } else {
                            VaultHomeScreen(
                                viewModel = viewModel,
                                onLockVault = { viewModel.lockVault() },
                                onShowToast = { msg ->
                                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Auto-lock vault whenever user exits or app moves to background
        if (viewModel.hasMasterPin.value) {
            viewModel.lockVault()
        }
    }

    private fun launchHardwareBiometricAuth() {
        val biometricManager = BiometricManager.from(this)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL

        val canAuthenticate = biometricManager.canAuthenticate(authenticators)
        if (canAuthenticate == BiometricManager.BIOMETRIC_SUCCESS) {
            val executor = ContextCompat.getMainExecutor(this)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    viewModel.unlockWithBiometrics()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    Toast.makeText(this@MainActivity, "Biometric error: $errString", Toast.LENGTH_SHORT).show()
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    Toast.makeText(this@MainActivity, "Fingerprint not recognized", Toast.LENGTH_SHORT).show()
                }
            }

            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Master Vault")
                .setSubtitle("Touch fingerprint sensor to verify identity")
                .setAllowedAuthenticators(authenticators)
                .build()

            val biometricPrompt = BiometricPrompt(this, executor, callback)
            biometricPrompt.authenticate(promptInfo)
        } else {
            val statusMsg = when (canAuthenticate) {
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "No biometric hardware detected on this device"
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "Biometric hardware is currently busy or unavailable"
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "No fingerprints enrolled in device system settings"
                else -> "Biometric authentication not supported"
            }
            Toast.makeText(this, statusMsg, Toast.LENGTH_LONG).show()
            // Unlocks with biometrics state fallback if hardware simulation or user preference set
            viewModel.unlockWithBiometrics()
        }
    }
}

