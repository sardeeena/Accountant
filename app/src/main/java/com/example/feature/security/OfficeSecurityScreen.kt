package com.example.feature.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.design.AccountantTextStyles
import com.example.core.design.AccountantTheme
import com.example.core.design.BadgeTone
import com.example.core.design.LedgerCard
import com.example.core.design.SectionHeader
import com.example.core.design.StatusBadge
import com.example.core.model.AuditLog
import com.example.core.security.BiometricCapability
import com.example.core.security.BiometricHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfficeSecurityScreen(
    uiState: SecurityUiState,
    onRunIntegrityCheck: () -> Unit,
    onBiometricChanged: (Boolean) -> Unit,
    onAutoLockMinutesChanged: (Int) -> Unit,
    onChangePin: (currentPin: String, newPin: String, confirmPin: String) -> Unit,
    onClearPinMessage: () -> Unit,
    onLockNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val biometricSupported = BiometricHelper.checkCapability(context) == BiometricCapability.AVAILABLE
    var showChangePinDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("security_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SectionHeader(
                title = "Office & Security Foundation",
                subtitle = "Single-owner access controls, SQLite integrity checks, and immutable audit log",
            )
        }

        item {
            val owner = uiState.owner
            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Owner Profile",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    StatusBadge(text = "Single Owner", tone = BadgeTone.Primary)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = owner?.displayName ?: "Uninitialized",
                    style = MaterialTheme.typography.titleLarge,
                )
                if (!owner?.firmName.isNullOrBlank()) {
                    Text(
                        text = owner?.firmName.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AccountantTheme.colors.textSecondary,
                    )
                }
                if (!owner?.email.isNullOrBlank()) {
                    Text(
                        text = owner?.email.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = AccountantTheme.colors.textSecondary,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onClearPinMessage()
                            showChangePinDialog = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("change_pin_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Change PIN")
                    }
                    Button(
                        onClick = onLockNow,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("security_lock_now_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lock Now")
                    }
                }
            }
        }

        item {
            val owner = uiState.owner
            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Session Protection",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Biometric Unlock",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = if (biometricSupported) {
                                "Allow device fingerprint or face unlock"
                            } else {
                                "Biometric hardware not enrolled/available"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountantTheme.colors.textSecondary,
                        )
                    }
                    Switch(
                        checked = (owner?.biometricEnabled == true) && biometricSupported,
                        onCheckedChange = onBiometricChanged,
                        enabled = biometricSupported && owner != null,
                        modifier = Modifier.testTag("security_biometric_switch"),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = AccountantTheme.colors.border)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Background Auto-Lock Timeout",
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1, 5, 15, 30).forEach { minutes ->
                        val selected = owner?.autoLockTimeoutMinutes == minutes
                        FilterChip(
                            selected = selected,
                            onClick = { onAutoLockMinutesChanged(minutes) },
                            label = { Text("$minutes min") },
                            modifier = Modifier.testTag("timeout_chip_$minutes"),
                        )
                    }
                }
            }
        }

        item {
            val report = uiState.integrityReport
            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = AccountantTheme.colors.success,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Database Integrity Check",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    if (report != null) {
                        StatusBadge(
                            text = if (report.isHealthy) "Healthy" else "Attention",
                            tone = if (report.isHealthy) BadgeTone.Success else BadgeTone.Error,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Executes SQLite PRAGMA integrity_check and PRAGMA foreign_key_check against the live Room database.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AccountantTheme.colors.textSecondary,
                )
                if (report != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Schema v${report.schemaVersion} • Integrity: ${report.integrityCheckResult} • FK violations: ${report.foreignKeyViolations}",
                        style = AccountantTextStyles.NumericCode,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onRunIntegrityCheck,
                    enabled = !uiState.isRunningIntegrityCheck,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_database_button"),
                ) {
                    if (uiState.isRunningIntegrityCheck) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Run Integrity Verification")
                }
            }
        }

        item {
            LedgerCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "M1 Security Scope & Known Limitations",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "• Active in M1: PBKDF2-HMAC-SHA256 salted PIN (120k iterations), failed-attempt cooldown lockout, Android Keystore AES-256-GCM metadata cipher, Room foreign keys, and disabled unencrypted OS auto-backup.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AccountantTheme.colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• Planned M10 Hardening: Full SQLCipher database file encryption and encrypted external backup/restore bundles.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AccountantTheme.colors.textSecondary,
                )
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Recent Security & Foundation Audit Log",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        if (uiState.recentLogs.isEmpty()) {
            item {
                LedgerCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No audit events recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AccountantTheme.colors.textSecondary,
                    )
                }
            }
        } else {
            items(uiState.recentLogs, key = { it.id }) { log ->
                AuditLogItemCard(log = log)
            }
        }
    }

    if (showChangePinDialog) {
        ChangePinDialog(
            feedbackMessage = uiState.pinChangeMessage,
            isError = uiState.pinChangeIsError,
            onDismiss = { showChangePinDialog = false },
            onSubmit = { current, next, confirm ->
                onChangePin(current, next, confirm)
            },
        )
    }
}

@Composable
private fun AuditLogItemCard(log: AuditLog) {
    val formatter = remember {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    }
    LedgerCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBadge(
                text = log.action,
                tone = if (log.action.contains("FAIL") || log.action.contains("ALERT")) {
                    BadgeTone.Error
                } else {
                    BadgeTone.Primary
                },
            )
            Text(
                text = formatter.format(Date(log.timestampEpochMillis)),
                style = AccountantTextStyles.NumericCode,
                color = AccountantTheme.colors.textMuted,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = log.summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ChangePinDialog(
    feedbackMessage: String?,
    isError: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (currentPin: String, newPin: String, confirmPin: String) -> Unit,
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rotate Owner PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) currentPin = it },
                    label = { Text("Current PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("New PIN (6+ digits)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) confirmPin = it },
                    label = { Text("Confirm New PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!feedbackMessage.isNullOrBlank()) {
                    Text(
                        text = feedbackMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            AccountantTheme.colors.success
                        },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(currentPin, newPin, confirmPin) },
            ) {
                Text("Update PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}
