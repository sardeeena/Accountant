package com.example.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.core.design.AccountantTheme
import com.example.core.design.BadgeTone
import com.example.core.design.LedgerCard
import com.example.core.design.StatusBadge
import com.example.core.model.OwnerProfile
import com.example.core.security.BiometricCapability
import com.example.core.security.BiometricHelper

@Composable
fun AuthLoadingScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Preparing Accountant Pro...",
                style = MaterialTheme.typography.bodyMedium,
                color = AccountantTheme.colors.textSecondary,
            )
        }
    }
}

@Composable
fun OwnerSetupScreen(
    uiState: AuthUiState,
    onCreateOwner: (
        displayName: String,
        firmName: String,
        email: String,
        pin: String,
        confirmPin: String,
        biometricEnabled: Boolean,
    ) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val biometricCapability = BiometricHelper.checkCapability(context)
    val biometricSupported = biometricCapability == BiometricCapability.AVAILABLE

    var displayName by rememberSaveable { mutableStateOf("") }
    var firmName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var confirmPin by rememberSaveable { mutableStateOf("") }
    var pinVisible by rememberSaveable { mutableStateOf(false) }
    var biometricEnabled by rememberSaveable { mutableStateOf(biometricSupported) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AuthBrandHeader(
                badge = "Single-Owner Office",
                title = stringResource(R.string.auth_setup_title),
                subtitle = stringResource(R.string.auth_setup_subtitle),
            )

            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Accountant Identity",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it
                        onClearError()
                    },
                    label = { Text(stringResource(R.string.auth_display_name_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_display_name_input"),
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = firmName,
                    onValueChange = { firmName = it },
                    label = { Text(stringResource(R.string.auth_firm_name_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_firm_name_input"),
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(R.string.auth_email_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_email_input"),
                )
            }

            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Access Protection",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Your PIN is salted and hashed locally using PBKDF2-HMAC-SHA256.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AccountantTheme.colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = pin,
                    onValueChange = { next ->
                        if (next.length <= 12 && next.all { it.isDigit() }) {
                            pin = next
                            onClearError()
                        }
                    },
                    label = { Text(stringResource(R.string.auth_pin_label)) },
                    singleLine = true,
                    visualTransformation = if (pinVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Next,
                    ),
                    trailingIcon = {
                        IconButton(onClick = { pinVisible = !pinVisible }) {
                            Icon(
                                imageVector = if (pinVisible) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = if (pinVisible) "Hide PIN" else "Show PIN",
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_pin_input"),
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { next ->
                        if (next.length <= 12 && next.all { it.isDigit() }) {
                            confirmPin = next
                            onClearError()
                        }
                    },
                    label = { Text(stringResource(R.string.auth_pin_confirm_label)) },
                    singleLine = true,
                    visualTransformation = if (pinVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_pin_confirm_input"),
                )

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Biometric Unlock",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when (biometricCapability) {
                                BiometricCapability.AVAILABLE -> "Use device fingerprint or face unlock"
                                BiometricCapability.NOT_ENROLLED -> "Enroll biometrics in Android Settings to enable"
                                BiometricCapability.UNAVAILABLE -> "Biometric hardware unavailable on this device"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = biometricEnabled && biometricSupported,
                        onCheckedChange = { biometricEnabled = it },
                        enabled = biometricSupported,
                        modifier = Modifier.testTag("setup_biometric_switch"),
                    )
                }
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                AuthErrorBanner(message = uiState.errorMessage)
            }

            Button(
                onClick = {
                    onCreateOwner(
                        displayName,
                        firmName,
                        email,
                        pin,
                        confirmPin,
                        biometricEnabled && biometricSupported,
                    )
                },
                enabled = !uiState.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("setup_submit_button"),
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(stringResource(R.string.auth_create_owner_button))
                }
            }
        }
    }
}

@Composable
fun OwnerUnlockScreen(
    owner: OwnerProfile,
    uiState: AuthUiState,
    onUnlockWithPin: (String) -> Unit,
    onBiometricSuccess: () -> Unit,
    onBiometricError: (String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricAvailable = owner.biometricEnabled &&
        BiometricHelper.checkCapability(context) == BiometricCapability.AVAILABLE &&
        activity != null

    var pin by rememberSaveable { mutableStateOf("") }
    var pinVisible by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AuthBrandHeader(
                badge = "Workspace Locked",
                title = stringResource(R.string.auth_unlock_title),
                subtitle = stringResource(R.string.auth_unlock_subtitle),
            )

            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = owner.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = owner.firmName ?: "Private Accounting Office",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                    StatusBadge(text = "Owner", tone = BadgeTone.Primary)
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = pin,
                    onValueChange = { next ->
                        if (next.length <= 12 && next.all { it.isDigit() }) {
                            pin = next
                            onClearError()
                        }
                    },
                    label = { Text(stringResource(R.string.auth_pin_label)) },
                    singleLine = true,
                    visualTransformation = if (pinVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onUnlockWithPin(pin) },
                    ),
                    trailingIcon = {
                        IconButton(onClick = { pinVisible = !pinVisible }) {
                            Icon(
                                imageVector = if (pinVisible) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = if (pinVisible) "Hide PIN" else "Show PIN",
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unlock_pin_input"),
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { onUnlockWithPin(pin) },
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("unlock_submit_button"),
                ) {
                    Text(stringResource(R.string.auth_unlock_button))
                }

                if (biometricAvailable && activity != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            BiometricHelper.authenticate(
                                activity = activity,
                                onSuccess = onBiometricSuccess,
                                onError = onBiometricError,
                                onFallbackToPin = {},
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("unlock_biometric_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.auth_biometric_button))
                    }
                }
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                AuthErrorBanner(message = uiState.errorMessage)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = AccountantTheme.colors.success,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Local-first protection • Offline ready",
                    style = MaterialTheme.typography.bodySmall,
                    color = AccountantTheme.colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun AuthBrandHeader(
    badge: String,
    title: String,
    subtitle: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_accountant_emblem_1797518157034),
                contentDescription = "Accountant Pro Emblem",
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Column {
                StatusBadge(text = badge, tone = BadgeTone.Accent)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Accountant Pro",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = AccountantTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun AuthErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_error_banner"),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(14.dp),
        )
    }
}
