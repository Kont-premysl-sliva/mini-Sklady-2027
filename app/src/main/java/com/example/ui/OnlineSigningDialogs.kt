package com.example.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PodpisPronajimateleProfil
import com.example.data.PodpisyPronajimateleCatalog
import com.example.utils.PdfGenerator

@Composable
fun LandlordSignerSelectorCard(
    catalog: PodpisyPronajimateleCatalog,
    onSelectSigner: (String) -> Unit,
    onManageSignatures: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = catalog.activeSigner()
    val previewBitmap = remember(active?.podpisBase64) {
        PdfGenerator.base64ToBitmap(active?.podpisBase64)
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Podpis pronajímatele (mini SKLADY)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Vyberte, kdo podepisuje za firmu – vloží se do PDF i online odkazu",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onManageSignatures,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("manage_landlord_signatures_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Podpisy")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                catalog.signers.take(4).forEach { signer ->
                    val isSelected = signer.id == catalog.selectedSignerId
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectSigner(signer.id) },
                        label = {
                            Text(
                                text = signer.jmeno,
                                maxLines = 1,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (signer.hasSignature) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (signer.hasSignature) Color(0xFF15803D) else Color(0xFFD97706),
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("landlord_signer_chip_${signer.id}")
                    )
                }
            }

            if (active != null) {
                if (previewBitmap != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = "Náhled podpisu pronajímatele",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(44.dp)
                                    .padding(3.dp)
                            )
                        }
                        Text(
                            text = "Aktivní podpis: ${active.displayLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF15803D),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Text(
                        text = "Pro osobu „${active.displayLabel}“ zatím není uložený podpis. Klepněte na Podpisy a jednou se podepište prstem.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB45309)
                    )
                }
            }
        }
    }
}

@Composable
fun LandlordSignatureManagerDialog(
    catalog: PodpisyPronajimateleCatalog,
    onDismiss: () -> Unit,
    onSaveSigner: (signerId: String, jmeno: String, role: String, bitmap: Bitmap?) -> Unit
) {
    val context = LocalContext.current
    var editingId by remember { mutableStateOf(catalog.selectedSignerId) }
    val currentProfile = remember(catalog, editingId) {
        catalog.signers.firstOrNull { it.id == editingId }
    }
    var jmeno by remember(editingId, currentProfile) { mutableStateOf(currentProfile?.jmeno ?: "") }
    var role by remember(editingId, currentProfile) { mutableStateOf(currentProfile?.role ?: "") }
    var captureState by remember(editingId) { mutableStateOf(SignatureCaptureState()) }
    var addingNew by remember { mutableStateOf(false) }

    val existingPreview = remember(currentProfile?.podpisBase64) {
        PdfGenerator.base64ToBitmap(currentProfile?.podpisBase64)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 580.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Podpisy pronajímatele",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Uložte si jednou podpis Přemysla, Vojty nebo dalšího správce. Synchronizuje se mezi Androidem i PC a automaticky se vkládá do smluv.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    catalog.signers.forEach { s ->
                        val selected = !addingNew && s.id == editingId
                        FilterChip(
                            selected = selected,
                            onClick = {
                                addingNew = false
                                editingId = s.id
                            },
                            label = { Text(s.jmeno, maxLines = 1) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (s.hasSignature) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (s.hasSignature) Color(0xFF15803D) else Color(0xFFD97706),
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                    FilterChip(
                        selected = addingNew,
                        onClick = {
                            addingNew = true
                            editingId = "signer_${System.currentTimeMillis()}"
                            jmeno = ""
                            role = "Správce"
                            captureState = SignatureCaptureState()
                        },
                        label = { Text("Další") },
                        leadingIcon = {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = jmeno,
                        onValueChange = { jmeno = it },
                        label = { Text("Jméno") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = role,
                        onValueChange = { role = it },
                        label = { Text("Funkce / role") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (existingPreview != null && !addingNew) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Aktuálně uložený podpis:",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF15803D)
                        )
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Image(
                                bitmap = existingPreview.asImageBitmap(),
                                contentDescription = "Stávající podpis pronajímatele",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(74.dp)
                                    .padding(4.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (existingPreview != null && !addingNew) "Nakreslit nový podpis (přepíše stávající):" else "Nakreslete podpis prstem:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(
                        onClick = { captureState = captureState.copy(paths = emptyList(), currentPath = Path()) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Vymazat")
                    }
                }

                SignatureCanvasPad(
                    state = captureState,
                    onStateChange = { captureState = it },
                    placeholderText = "Podepište se prstem zde",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .testTag("landlord_signature_canvas")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Zavřít")
                    }
                    Button(
                        onClick = {
                            if (jmeno.trim().isBlank()) {
                                Toast.makeText(context, "Vyplňte prosím jméno osoby", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val bmp = if (!captureState.isEmpty) captureState.renderToBitmap(640, 260) else null
                            if (bmp == null && existingPreview == null) {
                                Toast.makeText(context, "Nakreslete prosím podpis do rámečku", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            onSaveSigner(editingId, jmeno.trim(), role.trim(), bmp)
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("save_landlord_signature_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Uložit podpis")
                    }
                }
            }
        }
    }
}

@Composable
fun OnlineSigningDispatchDialog(
    customerName: String,
    kojeLabel: String,
    priceLabel: String,
    phone: String,
    email: String,
    catalog: PodpisyPronajimateleCatalog,
    isSending: Boolean,
    onSelectSigner: (String) -> Unit,
    onOpenLandlordManager: () -> Unit,
    onSendWhatsApp: (PodpisPronajimateleProfil?) -> Unit,
    onSendEmail: (PodpisPronajimateleProfil?) -> Unit,
    onCopyLink: (PodpisPronajimateleProfil?) -> Unit,
    onDismiss: () -> Unit
) {
    val activeSigner = catalog.activeSigner()
    val previewBmp = remember(activeSigner?.podpisBase64) {
        PdfGenerator.base64ToBitmap(activeSigner?.podpisBase64)
    }

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        icon = { Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Odeslat k online podpisu") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = customerName.ifBlank { "Nový nájemce" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Kóje: ${kojeLabel.ifBlank { "—" }} • Cena: ${priceLabel.ifBlank { "dle ceníku" }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (phone.isNotBlank() || email.isNotBlank()) {
                            Text(
                                text = listOf(phone, email).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = "Zákazník otevře unikátní odkaz na svém mobilu, přečte si smlouvu a VOP, podepíše se prstem a podpis se automaticky propíše zpět do vaší aplikace.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Za pronajímatele podepíše:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    catalog.signers.take(3).forEach { s ->
                        val selected = s.id == catalog.selectedSignerId
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSigner(s.id) },
                            label = { Text(s.jmeno, maxLines = 1) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (s.hasSignature) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (s.hasSignature) Color(0xFF15803D) else Color(0xFFD97706),
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                if (previewBmp != null && activeSigner != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Image(
                                bitmap = previewBmp.asImageBitmap(),
                                contentDescription = "Podpis pronajímatele",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .width(96.dp)
                                    .height(36.dp)
                                    .padding(2.dp)
                            )
                        }
                        Text(
                            text = "Podpis připraven (${activeSigner.jmeno})",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF15803D)
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenLandlordManager,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Přidat podpis pronajímatele")
                    }
                }

                if (isSending) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Vytvářím podpisový odkaz…", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Button(
                        onClick = { onSendWhatsApp(activeSigner) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("online_sign_send_whatsapp_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Odeslat odkaz přes WhatsApp")
                    }
                    Button(
                        onClick = { onSendEmail(activeSigner) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0369A1)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("online_sign_send_email_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Odeslat odkaz e-mailem")
                    }
                    OutlinedButton(
                        onClick = { onCopyLink(activeSigner) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("online_sign_copy_link_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Zkopírovat odkaz do schránky")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSending) { Text("Zavřít") }
        }
    )
}
