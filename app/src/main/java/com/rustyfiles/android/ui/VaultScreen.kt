package com.rustyfiles.android.ui

import android.content.Context
import android.os.CancellationSignal
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rustyfiles.android.utils.BiometricStatus
import com.rustyfiles.android.utils.VaultBiometricHelper
import java.io.File
import java.security.MessageDigest

@Composable
fun VaultDashboardScreen(
    onOpenVaultFolder: (String) -> Unit,
    embedded: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { context.getSharedPreferences("rustyfiles_vault", Context.MODE_PRIVATE) }
    var savedHash by remember { mutableStateOf(prefs.getString("pin_hash", null)) }
    var fingerprintEnabled by remember {
        mutableStateOf(prefs.getBoolean(VaultBiometricHelper.PREF_KEY_FINGERPRINT_ENABLED, true))
    }
    var biometricStatus by remember { mutableStateOf(VaultBiometricHelper.checkStatus(context)) }
    var keyBound by remember { mutableStateOf(VaultBiometricHelper.hasEncryptedToken(prefs)) }
    var unlocked by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var authHint by remember { mutableStateOf<String?>(null) }
    var activeSignal by remember { mutableStateOf<CancellationSignal?>(null) }
    var autoPrompted by remember(unlocked) { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                biometricStatus = VaultBiometricHelper.checkStatus(context)
                keyBound = VaultBiometricHelper.hasEncryptedToken(prefs)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            activeSignal?.cancel()
            activeSignal = null
        }
    }

    val canUseFingerprint = VaultBiometricHelper.canOfferFingerprint(
        status = biometricStatus,
        fingerprintEnabled = fingerprintEnabled,
        hasPinConfigured = savedHash != null
    )
    val strongReady = remember(biometricStatus) { VaultBiometricHelper.isStrongBiometricReady(context) }

    fun launchFingerprintPrompt() {
        activeSignal?.cancel()
        authHint = null
        activeSignal = VaultBiometricHelper.promptFingerprint(
            context = context,
            prefs = prefs,
            onSuccess = { usedCrypto ->
                activeSignal = null
                unlocked = true
                pinInput = ""
                keyBound = VaultBiometricHelper.hasEncryptedToken(prefs)
                authHint = if (usedCrypto) "Unlocked via Keystore AES-256 fingerprint key" else null
            },
            onUsePin = {
                activeSignal = null
                authHint = "Enter your PIN code to unlock"
            },
            onError = { message ->
                activeSignal = null
                keyBound = VaultBiometricHelper.hasEncryptedToken(prefs)
                authHint = message
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        )
    }

    LaunchedEffect(canUseFingerprint, unlocked, embedded) {
        if (!embedded && !unlocked && canUseFingerprint && !autoPrompted) {
            autoPrompted = true
            launchFingerprintPrompt()
        }
    }

    val vaultDir = remember {
        val base = Environment.getExternalStorageDirectory() ?: File("/storage/emulated/0")
        File(base, ".rustyfiles_vault").apply {
            mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) try { nomedia.createNewFile() } catch (_: Exception) {}
        }
    }

    val containerModifier = if (embedded) {
        modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp)
    } else {
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
            .padding(bottom = 140.dp)
    }

    Column(
        modifier = containerModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (embedded) 12.dp else 16.dp)
    ) {
        if (!embedded) {
            Text(
                text = "Vault",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Text(if (unlocked) "🔓" else "🔒", fontSize = 32.sp)
        }

        if (!unlocked) {
            Text(
                text = when {
                    savedHash == null -> "Set a PIN to protect your private Vault"
                    canUseFingerprint -> "Unlock with PIN code or Fingerprint"
                    else -> "Enter your PIN to unlock Vault"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (savedHash == null) {
                    if (biometricStatus == BiometricStatus.READY) {
                        "Files in Vault are hidden from Gallery. After creating a PIN, you can also enable AES-256 fingerprint encryption."
                    } else {
                        "Files in Vault are hidden from Gallery and media apps."
                    }
                } else {
                    "Files in Vault are hidden from Gallery and media apps."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            OutlinedTextField(
                value = pinInput,
                onValueChange = { if (it.length <= 8) pinInput = it },
                label = { Text(if (savedHash == null) "Create 4–8 digit PIN" else "Enter PIN code") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (pinInput.length < 4) {
                        Toast.makeText(context, "PIN must be at least 4 digits", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val hash = sha256(pinInput)
                    if (savedHash == null) {
                        prefs.edit().putString("pin_hash", hash).apply()
                        savedHash = hash
                        unlocked = true
                        pinInput = ""
                        authHint = null
                        val msg = if (biometricStatus == BiometricStatus.READY) {
                            "PIN saved! You can now bind Fingerprint encryption below"
                        } else {
                            "Vault PIN saved"
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    } else if (hash == savedHash) {
                        unlocked = true
                        pinInput = ""
                        authHint = null
                    } else {
                        Toast.makeText(context, "Incorrect PIN", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (savedHash == null) "Create & Unlock" else "Unlock with PIN")
            }

            if (canUseFingerprint) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "OR",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                }

                OutlinedButton(
                    onClick = { launchFingerprintPrompt() },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            FingerprintGlyph(color = MaterialTheme.colorScheme.primary, size = 24.dp)
                        }
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = "Unlock with Fingerprint",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (keyBound) "AES-256 Keystore encrypted unlock"
                                else "Touch your phone's fingerprint sensor",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (savedHash != null && fingerprintEnabled && biometricStatus != BiometricStatus.READY) {
                Text(
                    text = VaultBiometricHelper.statusMessage(biometricStatus, keyBound),
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            if (authHint != null) {
                Text(
                    text = authHint!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val count = vaultDir.listFiles()?.count { it.name != ".nomedia" } ?: 0
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                    .clickable { onOpenVaultFolder(vaultDir.absolutePath) }
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Private Vault Folder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "$count hidden items • Tap to browse in file manager",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Fingerprint encryption toggle + Keystore enrollment button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        FingerprintGlyph(color = MaterialTheme.colorScheme.primary, size = 22.dp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fingerprint encryption",
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = VaultBiometricHelper.statusMessage(biometricStatus, keyBound),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = fingerprintEnabled && biometricStatus == BiometricStatus.READY,
                        enabled = biometricStatus == BiometricStatus.READY,
                        onCheckedChange = { enabled ->
                            fingerprintEnabled = enabled
                            prefs.edit()
                                .putBoolean(VaultBiometricHelper.PREF_KEY_FINGERPRINT_ENABLED, enabled)
                                .apply()
                        }
                    )
                }

                if (fingerprintEnabled && strongReady && !keyBound) {
                    OutlinedButton(
                        onClick = {
                            activeSignal?.cancel()
                            activeSignal = VaultBiometricHelper.enrollFingerprintEncryption(
                                context = context,
                                prefs = prefs,
                                onEnrolled = {
                                    activeSignal = null
                                    keyBound = true
                                    Toast.makeText(
                                        context,
                                        "AES-256 Keystore fingerprint encryption enabled",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onError = { msg ->
                                    activeSignal = null
                                    if (msg != "Cancelled") {
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Bind AES-256 Fingerprint Key", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(onClick = { onOpenVaultFolder(vaultDir.absolutePath) }, modifier = Modifier.fillMaxWidth()) {
                Text("Open Vault Folder")
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Text(
                    text = "Lock Vault",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable {
                        unlocked = false
                        authHint = null
                    }.padding(8.dp)
                )
            }
        }
    }
}

@Composable
private fun FingerprintGlyph(color: Color, size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round)
        drawArc(
            color = color,
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(w * 0.12f, h * 0.10f),
            size = Size(w * 0.76f, h * 0.76f),
            style = stroke
        )
        drawArc(
            color = color,
            startAngle = 165f,
            sweepAngle = 210f,
            useCenter = false,
            topLeft = Offset(w * 0.24f, h * 0.22f),
            size = Size(w * 0.52f, h * 0.58f),
            style = stroke
        )
        drawArc(
            color = color,
            startAngle = 15f,
            sweepAngle = 125f,
            useCenter = false,
            topLeft = Offset(w * 0.18f, h * 0.30f),
            size = Size(w * 0.64f, h * 0.58f),
            style = stroke
        )
        drawArc(
            color = color,
            startAngle = 185f,
            sweepAngle = 205f,
            useCenter = false,
            topLeft = Offset(w * 0.37f, h * 0.35f),
            size = Size(w * 0.26f, h * 0.36f),
            style = stroke
        )
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.48f),
            end = Offset(w * 0.50f, h * 0.80f),
            strokeWidth = w * 0.085f,
            cap = StrokeCap.Round
        )
    }
}

private fun sha256(input: String): String {
    val md = MessageDigest.getInstance("SHA-256")
    return md.digest(input.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}
