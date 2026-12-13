package com.example.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.random.Random

@Composable
fun SignatureDialog(
    telefon: String,
    onDismiss: () -> Unit,
    onConfirm: (Bitmap, String) -> Unit
) {
    val context = LocalContext.current
    val smsCode = remember { String.format("%04d", Random.nextInt(10000)) }
    var enteredCode by remember { mutableStateOf("") }

    var currentPath by remember { mutableStateOf(Path()) }
    var paths by remember { mutableStateOf(listOf<Path>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Podpis Smlouvy") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Ověřovací SMS kód: $smsCode", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = {
                    val uri = Uri.parse("smsto:$telefon")
                    val intent = Intent(Intent.ACTION_SENDTO, uri)
                    intent.putExtra("sms_body", "Váš ověřovací kód pro podpis smlouvy Minisklady: $smsCode")
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        android.widget.Toast.makeText(context, "V zařízení není dostupná aplikace pro SMS", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("Odeslat SMS zákazníkovi")
                }
                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = enteredCode,
                    onValueChange = { enteredCode = it },
                    label = { Text("Zadejte kód z SMS") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text("Podpis zákazníka:", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(Color.White)
                        .border(1.dp, Color.Gray, RoundedCornerShape(4.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    currentPath = Path().apply {
                                        moveTo(offset.x, offset.y)
                                    }
                                },
                                onDrag = { change, _ ->
                                    currentPath.lineTo(change.position.x, change.position.y)
                                    // Trigger recomposition by reassigning
                                    val updatedPath = Path().apply { addPath(currentPath) }
                                    currentPath = updatedPath
                                },
                                onDragEnd = {
                                    paths = paths + currentPath
                                    currentPath = Path()
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        paths.forEach { path ->
                            drawPath(path, color = Color.Black, style = Stroke(width = 5f))
                        }
                        drawPath(currentPath, color = Color.Black, style = Stroke(width = 5f))
                    }
                }
                TextButton(
                    onClick = {
                        paths = emptyList()
                        currentPath = Path()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Vymazat podpis")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (enteredCode == smsCode && paths.isNotEmpty()) {
                        // Vytvoření bitmapy
                        val bitmap = Bitmap.createBitmap(800, 400, Bitmap.Config.ARGB_8888)
                        val androidCanvas = android.graphics.Canvas(bitmap)
                        androidCanvas.drawColor(android.graphics.Color.WHITE)
                        val paint = android.graphics.Paint().apply {
                            color = android.graphics.Color.BLACK
                            style = android.graphics.Paint.Style.STROKE
                            strokeWidth = 10f
                            isAntiAlias = true
                        }
                        paths.forEach { path ->
                            androidCanvas.drawPath(path.asAndroidPath(), paint)
                        }
                        onConfirm(bitmap, enteredCode)
                    } else {
                        android.widget.Toast.makeText(context, "Neplatný kód nebo chybí podpis", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            ) {
                Text("Dokončit a odeslat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Zrušit") }
        }
    )
}
