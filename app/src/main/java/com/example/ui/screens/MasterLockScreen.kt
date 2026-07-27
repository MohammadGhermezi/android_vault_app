package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MasterLockScreen(
    hasMasterPin: Boolean,
    onUnlockWithPin: (String) -> Boolean,
    onSetupMasterPin: (String, String) -> Unit,
    onUnlockWithBiometrics: () -> Boolean,
    pinHint: String
) {
    var enteredPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var recoveryHint by remember { mutableStateOf("") }
    var isConfirmStep by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showHintDialog by remember { mutableStateOf(false) }
    var showBiometricPrompt by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            // Header Lock Icon & Title
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (hasMasterPin) Icons.Default.Lock else Icons.Default.Shield,
                        contentDescription = "Vault Lock",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (hasMasterPin) "Master Vault Locked" else "Create Master PIN",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = if (!hasMasterPin) {
                        if (isConfirmStep) "Confirm your 4-digit Master PIN" else "Set a 4-digit PIN to secure your passwords"
                    } else "Enter your PIN or use Biometrics to unlock",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp)
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            // PIN Dot Indicators
            val activePin = if (isConfirmStep) confirmPin else enteredPin
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 16.dp)
            ) {
                for (i in 1..4) {
                    val isFilled = activePin.length >= i
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(
                                if (isFilled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                width = 1.5.dp,
                                color = if (isFilled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                shape = CircleShape
                            )
                    )
                }
            }

            // Setup Mode Optional Recovery Hint Field
            if (!hasMasterPin && isConfirmStep) {
                OutlinedTextField(
                    value = recoveryHint,
                    onValueChange = { recoveryHint = it },
                    label = { Text("Password Hint (Optional)") },
                    placeholder = { Text("e.g., Mom's birthday year") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth(0.85f)
                )
            }

            // Keypad Grid
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val keyRows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("BIO", "0", "DEL")
                )

                keyRows.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        row.forEach { key ->
                            KeypadButton(
                                label = key,
                                hasMasterPin = hasMasterPin,
                                onClick = {
                                    errorMessage = null
                                    when (key) {
                                        "DEL" -> {
                                            if (isConfirmStep) {
                                                if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
                                            } else {
                                                if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                            }
                                        }
                                        "BIO" -> {
                                            if (hasMasterPin) {
                                                showBiometricPrompt = true
                                            } else {
                                                errorMessage = "Please set a Master PIN first"
                                            }
                                        }
                                        else -> {
                                            if (isConfirmStep) {
                                                if (confirmPin.length < 4) {
                                                    confirmPin += key
                                                    if (confirmPin.length == 4) {
                                                        if (confirmPin == enteredPin) {
                                                            onSetupMasterPin(confirmPin, recoveryHint)
                                                        } else {
                                                            errorMessage = "PINs do not match. Try again."
                                                            confirmPin = ""
                                                        }
                                                    }
                                                }
                                            } else {
                                                if (enteredPin.length < 4) {
                                                    enteredPin += key
                                                    if (enteredPin.length == 4) {
                                                        if (!hasMasterPin) {
                                                            isConfirmStep = true
                                                        } else {
                                                            val success = onUnlockWithPin(enteredPin)
                                                            if (!success) {
                                                                errorMessage = "Incorrect Master PIN"
                                                                enteredPin = ""
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Bottom Actions (Hint / Reset)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (hasMasterPin) {
                    if (pinHint.isNotBlank()) {
                        TextButton(onClick = { showHintDialog = !showHintDialog }) {
                            Text(
                                text = if (showHintDialog) "Hint: $pinHint" else "Forgot PIN? Show Hint",
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    } else {
                        TextButton(onClick = { showBiometricPrompt = true }) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Use Biometric Unlock")
                        }
                    }
                } else if (isConfirmStep) {
                    TextButton(onClick = {
                        isConfirmStep = false
                        enteredPin = ""
                        confirmPin = ""
                    }) {
                        Text("Back to enter PIN")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    // Biometric Verification Dialog
    if (showBiometricPrompt) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showBiometricPrompt = false },
            icon = {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Biometrics",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "Biometric Verification",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = "Touch the fingerprint sensor or confirm your identity to unlock your Master Vault.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBiometricPrompt = false
                        val success = onUnlockWithBiometrics()
                        if (!success) {
                            errorMessage = "Biometrics is disabled in Settings"
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("confirm_biometric_scan")
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan Fingerprint & Unlock")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBiometricPrompt = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel / Use PIN")
                }
            }
        )
    }
}

@Composable
private fun KeypadButton(
    label: String,
    hasMasterPin: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(
                if (label == "BIO" || label == "DEL") MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable { onClick() }
            .testTag("keypad_$label"),
        contentAlignment = Alignment.Center
    ) {
        when (label) {
            "DEL" -> Icon(
                imageVector = Icons.Default.Backspace,
                contentDescription = "Delete",
                tint = MaterialTheme.colorScheme.onSurface
            )
            "BIO" -> Icon(
                imageVector = Icons.Default.Fingerprint,
                contentDescription = "Biometrics",
                tint = if (hasMasterPin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            )
            else -> Text(
                text = label,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
