package com.example.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PodpisPronajimateleProfil
import com.example.data.PodpisyPronajimateleCatalog
import com.example.utils.PdfGenerator

data class SignatureCaptureState(
    val paths: List<Path> = emptyList(),
    val currentPath: Path = Path(),
    val canvasSize: IntSize = IntSize.Zero
) {
    val isEmpty: Boolean get() = paths.isEmpty()

    fun renderToBitmap(targetWidth: Int = 800, targetHeight: Int = 340): Bitmap {
        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val androidCanvas = android.graphics.Canvas(bitmap)
        androidCanvas.drawColor(android.graphics.Color.WHITE)
        val srcW = canvasSize.width.coerceAtLeast(1).toFloat()
        val srcH = canvasSize.height.coerceAtLeast(1).toFloat()
        val scale = minOf(targetWidth / srcW, targetHeight / srcH)
        val dx = (targetWidth - srcW * scale) * 0.5f
        val dy = (targetHeight - srcH * scale) * 0.5f
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postTranslate(dx, dy)
        }
        val paint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(15, 23, 42)
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = (5.5f * scale).coerceIn(5f, 12f)
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
            isAntiAlias = true
        }
        paths.forEach { p ->
            val copy = android.graphics.Path(p.asAndroidPath())
            copy.transform(matrix)
            androidCanvas.drawPath(copy, paint)
        }
        return bitmap
    }
}

@Composable
fun SignatureCanvasPad(
    state: SignatureCaptureState,
    onStateChange: (SignatureCaptureState) -> Unit,
    placeholderText: String = "Podepište se prstem sem",
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(190.dp)
) {
    Box(
        modifier = modifier
            .background(Color.White, RoundedCornerShape(10.dp))
            .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .onSizeChanged { newSize ->
                if (newSize != state.canvasSize) {
                    onStateChange(state.copy(canvasSize = newSize))
                }
            }
            .pointerInput(state.canvasSize) {
                var activePath = Path()
                detectDragGestures(
                    onDragStart = { offset ->
                        activePath = Path().apply { moveTo(offset.x, offset.y) }
                        onStateChange(state.copy(currentPath = activePath))
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        activePath.lineTo(change.position.x, change.position.y)
                        val copy = Path().apply { addPath(activePath) }
                        onStateChange(state.copy(currentPath = copy))
                    },
                    onDragEnd = {
                        onStateChange(
                            state.copy(
                                paths = state.paths + activePath,
                                currentPath = Path()
                            )
                        )
                        activePath = Path()
                    },
                    onDragCancel = {
                        if (!activePath.isEmpty) {
                            onStateChange(
                                state.copy(
                                    paths = state.paths + activePath,
                                    currentPath = Path()
                                )
                            )
                        }
                        activePath = Path()
                    }
                )
            }
    ) {
        if (state.paths.isEmpty() && state.currentPath.isEmpty) {
            Text(
                text = placeholderText,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF94A3B8),
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val lineY = size.height * 0.80f
            drawLine(
                color = Color(0xFFE2E8F0),
                start = androidx.compose.ui.geometry.Offset(24f, lineY),
                end = androidx.compose.ui.geometry.Offset(size.width - 24f, lineY),
                strokeWidth = 2f
            )
            val stroke = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            state.paths.forEach { path ->
                drawPath(path, color = Color(0xFF0F172A), style = stroke)
            }
            drawPath(state.currentPath, color = Color(0xFF0F172A), style = stroke)
        }
    }
}

@Composable
fun SignatureDialog(
    telefon: String,
    tenantName: String = "",
    contractSummary: String = "",
    landlordCatalog: PodpisyPronajimateleCatalog? = null,
    onSelectLandlordSigner: (String) -> Unit = {},
    onOpenLandlordManager: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (Bitmap, String) -> Unit
) {
    val context = LocalContext.current
    var captureState by remember { mutableStateOf(SignatureCaptureState()) }
    var vopAccepted by remember { mutableStateOf(false) }

    val activeLandlord: PodpisPronajimateleProfil? = landlordCatalog?.activeSigner()
    val landlordBitmap = remember(activeLandlord?.podpisBase64) {
        PdfGenerator.base64ToBitmap(activeLandlord?.podpisBase64)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 620.dp),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Draw,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Osobní podpis smlouvy",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (tenantName.isNotBlank()) {
                                Text(
                                    text = "Nájemce: $tenantName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (contractSummary.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = contractSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Landlord signer quick selector
                if (landlordCatalog != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Za pronajímatele podepisuje:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (onOpenLandlordManager != null) {
                                    TextButton(
                                        onClick = onOpenLandlordManager,
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(if (activeLandlord?.hasSignature == true) "Upravit podpisy" else "Podepsat pronajímatele")
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                landlordCatalog.signers.take(3).forEach { signer ->
                                    val selected = signer.id == landlordCatalog.selectedSignerId
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectLandlordSigner(signer.id) },
                                        label = {
                                            Text(
                                                text = signer.jmeno,
                                                maxLines = 1,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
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
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    )
                                }
                            }
                            if (landlordBitmap != null && activeLandlord != null) {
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
                                            bitmap = landlordBitmap.asImageBitmap(),
                                            contentDescription = "Uložený podpis pronajímatele",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .width(110.dp)
                                                .height(42.dp)
                                                .padding(2.dp)
                                        )
                                    }
                                    Text(
                                        text = "${activeLandlord.displayLabel} – bude vložen do PDF",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF15803D)
                                    )
                                }
                            }
                        }
                    }
                }

                // Highlighted VOP & safety consent box
                Surface(
                    color = Color(0xFFFFFBEB),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vopAccepted = !vopAccepted }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = vopAccepted,
                            onCheckedChange = { vopAccepted = it },
                            modifier = Modifier.testTag("signature_vop_consent_checkbox")
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Souhlas se smlouvou a Všeobecnými obchodními podmínkami (VOP)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E)
                            )
                            Text(
                                text = "Potvrzuji, že jsem si přečetl(a) nájemní smlouvu a VOP a beru na vědomí zejména zákaz skladování hořlavých, výbušných, toxických, zapáchajících a nebezpečných látek.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF78350F)
                            )
                        }
                    }
                }

                // Tenant signature pad
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Podpis nájemce (prstem na displej):",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(
                        onClick = { captureState = captureState.copy(paths = emptyList(), currentPath = Path()) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("signature_clear_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Vymazat")
                    }
                }

                SignatureCanvasPad(
                    state = captureState,
                    onStateChange = { captureState = it },
                    placeholderText = "Podepište se prstem do tohoto pole",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .testTag("signature_canvas_pad")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("signature_cancel_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Zrušit")
                    }
                    Button(
                        onClick = {
                            if (!vopAccepted) {
                                Toast.makeText(context, "Potvrďte prosím souhlas se smlouvou a VOP", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (captureState.isEmpty) {
                                Toast.makeText(context, "Vložte prosím podpis nájemce do rámečku", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val bitmap = captureState.renderToBitmap(800, 340)
                            onConfirm(bitmap, "")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                        modifier = Modifier
                            .weight(1.4f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("signature_confirm_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Podepsat a uložit")
                    }
                }
            }
        }
    }
}
