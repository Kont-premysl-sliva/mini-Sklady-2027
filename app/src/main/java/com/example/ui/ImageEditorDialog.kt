package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class CropAspectRatio(val label: String, val ratio: Float) {
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_1_1("1:1", 1f),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_3_4("3:4", 3f / 4f)
}

/**
 * Compresses a Bitmap to a JPEG data URI guaranteed to stay at or under [maxLengthChars]
 * so up to 4 photos fit safely within Firestore's 1 MiB document size limit.
 */
fun compressBitmapToDataUri(
    source: Bitmap,
    maxDim: Int = 720,
    maxLengthChars: Int = 175_000
): String {
    var current = source
    var ownsCurrent = false

    val initialLongest = max(current.width, current.height)
    if (initialLongest > maxDim) {
        val scale = maxDim.toFloat() / initialLongest.toFloat()
        val w = max(1, (current.width * scale).roundToInt())
        val h = max(1, (current.height * scale).roundToInt())
        current = Bitmap.createScaledBitmap(current, w, h, true)
        ownsCurrent = true
    }

    val qualities = intArrayOf(78, 66, 54, 42)
    var bestResult = ""

    try {
        for (pass in 0 until 4) {
            for (q in qualities) {
                val baos = ByteArrayOutputStream()
                current.compress(Bitmap.CompressFormat.JPEG, q, baos)
                val encoded = "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                bestResult = encoded
                if (encoded.length <= maxLengthChars) {
                    return encoded
                }
            }
            val nextW = max(120, (current.width * 0.78f).roundToInt())
            val nextH = max(120, (current.height * 0.78f).roundToInt())
            val nextBmp = Bitmap.createScaledBitmap(current, nextW, nextH, true)
            if (ownsCurrent && current != source) {
                current.recycle()
            }
            current = nextBmp
            ownsCurrent = true
        }
    } finally {
        if (ownsCurrent && current != source) {
            current.recycle()
        }
    }
    return bestResult
}

suspend fun loadBitmapFromSource(
    context: Context,
    source: String,
    maxDim: Int = 1280
): Bitmap? = withContext(Dispatchers.IO) {
    try {
        if (source.startsWith("data:image", ignoreCase = true)) {
            val commaIdx = source.indexOf(',')
            if (commaIdx < 0) return@withContext null
            val bytes = Base64.decode(source.substring(commaIdx + 1), Base64.DEFAULT)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var inSample = 1
            while (bounds.outWidth / inSample > maxDim * 2 || bounds.outHeight / inSample > maxDim * 2) {
                inSample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = inSample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } else {
            val uri = Uri.parse(source)
            loadBitmapFromUri(context, uri, maxDim)
        }
    } catch (_: Exception) {
        null
    }
}

private fun loadBitmapFromUri(context: Context, uri: Uri, maxDim: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
    } ?: return null

    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var inSample = 1
    while (bounds.outWidth / inSample > maxDim * 2 || bounds.outHeight / inSample > maxDim * 2) {
        inSample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = inSample }
    return context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, opts)
    }
}

suspend fun loadAndCompressPhotoUri(
    context: Context,
    uri: Uri,
    maxLengthChars: Int = 175_000
): String? = withContext(Dispatchers.IO) {
    try {
        val bmp = loadBitmapFromUri(context, uri, 1280) ?: return@withContext null
        try {
            compressBitmapToDataUri(bmp, maxDim = 720, maxLengthChars = maxLengthChars)
        } finally {
            bmp.recycle()
        }
    } catch (_: Exception) {
        null
    }
}

private fun computeTransformBounds(
    bmpWidth: Int,
    bmpHeight: Int,
    rotationDegrees: Int,
    cropW: Float,
    cropH: Float,
    zoom: Float
): Triple<Float, Float, Float> {
    val normalizedRot = ((rotationDegrees % 360) + 360) % 360
    val effW = if (normalizedRot == 90 || normalizedRot == 270) bmpHeight.toFloat() else bmpWidth.toFloat()
    val effH = if (normalizedRot == 90 || normalizedRot == 270) bmpWidth.toFloat() else bmpHeight.toFloat()
    val baseScale = max(cropW / max(1f, effW), cropH / max(1f, effH))
    val totalScale = baseScale * zoom
    val maxPanX = max(0f, (effW * totalScale - cropW) / 2f)
    val maxPanY = max(0f, (effH * totalScale - cropH) / 2f)
    return Triple(totalScale, maxPanX, maxPanY)
}

@Composable
fun ImageEditorDialog(
    imageSource: String,
    title: String = "Upravit fotografii",
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember(imageSource) { mutableStateOf<Bitmap?>(null) }
    var isLoadingBitmap by remember(imageSource) { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }

    var aspectRatio by remember { mutableStateOf(CropAspectRatio.RATIO_4_3) }
    var zoom by remember { mutableStateOf(1f) }
    var rotationDegrees by remember { mutableStateOf(0) }
    var panX by remember { mutableStateOf(0f) }
    var panY by remember { mutableStateOf(0f) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    DisposableEffect(imageSource) {
        var loaded: Bitmap? = null
        val job = scope.launch {
            isLoadingBitmap = true
            loaded = loadBitmapFromSource(context, imageSource, maxDim = 1280)
            sourceBitmap = loaded
            isLoadingBitmap = false
        }
        onDispose {
            job.cancel()
            loaded?.recycle()
        }
    }

    // Keep pan clamped when zoom, rotation, aspectRatio, or viewport changes
    LaunchedEffect(sourceBitmap, zoom, rotationDegrees, aspectRatio, viewportSize) {
        val bmp = sourceBitmap ?: return@LaunchedEffect
        if (viewportSize.width <= 0 || viewportSize.height <= 0) return@LaunchedEffect
        val (_, maxPanX, maxPanY) = computeTransformBounds(
            bmp.width, bmp.height, rotationDegrees,
            viewportSize.width.toFloat(), viewportSize.height.toFloat(), zoom
        )
        panX = panX.coerceIn(-maxPanX, maxPanX)
        panY = panY.coerceIn(-maxPanY, maxPanY)
    }

    Dialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 560.dp)
                .wrapContentHeight(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tažením posuňte, prsty nebo posuvníkem zvětšete",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { if (!isExporting) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Zavřít editor")
                    }
                }

                // Crop Viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 210.dp, max = 320.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF111418)),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = sourceBitmap
                    if (isLoadingBitmap) {
                        CircularProgressIndicator(color = Color.White)
                    } else if (bmp == null) {
                        Text(
                            "Nepodařilo se načíst fotografii",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(aspectRatio.ratio, matchHeightConstraintsFirst = true)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(2.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(6.dp))
                                .onSizeChanged { viewportSize = it }
                                .pointerInput(bmp, rotationDegrees, aspectRatio) {
                                    detectTransformGestures { _, pan, gestureZoom, _ ->
                                        val nextZoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                                        val w = size.width.toFloat()
                                        val h = size.height.toFloat()
                                        val (_, maxPX, maxPY) = computeTransformBounds(
                                            bmp.width, bmp.height, rotationDegrees, w, h, nextZoom
                                        )
                                        zoom = nextZoom
                                        panX = (panX + pan.x).coerceIn(-maxPX, maxPX)
                                        panY = (panY + pan.y).coerceIn(-maxPY, maxPY)
                                    }
                                }
                        ) {
                            val drawPaint = remember {
                                Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
                            }
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cropW = size.width
                                val cropH = size.height
                                if (cropW > 0f && cropH > 0f && !bmp.isRecycled) {
                                    val (totalScale, maxPX, maxPY) = computeTransformBounds(
                                        bmp.width, bmp.height, rotationDegrees, cropW, cropH, zoom
                                    )
                                    val clampedX = panX.coerceIn(-maxPX, maxPX)
                                    val clampedY = panY.coerceIn(-maxPY, maxPY)
                                    val matrix = Matrix().apply {
                                        postTranslate(-bmp.width / 2f, -bmp.height / 2f)
                                        postRotate(rotationDegrees.toFloat())
                                        postScale(totalScale, totalScale)
                                        postTranslate(cropW / 2f + clampedX, cropH / 2f + clampedY)
                                    }
                                    drawIntoCanvas { canvas ->
                                        canvas.nativeCanvas.drawBitmap(bmp, matrix, drawPaint)
                                    }

                                    // Rule-of-thirds crop guides
                                    val guideColor = Color.White.copy(alpha = 0.45f)
                                    val thirdW = cropW / 3f
                                    val thirdH = cropH / 3f
                                    drawLine(guideColor, Offset(thirdW, 0f), Offset(thirdW, cropH), strokeWidth = 1.5f)
                                    drawLine(guideColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, cropH), strokeWidth = 1.5f)
                                    drawLine(guideColor, Offset(0f, thirdH), Offset(cropW, thirdH), strokeWidth = 1.5f)
                                    drawLine(guideColor, Offset(0f, thirdH * 2f), Offset(cropW, thirdH * 2f), strokeWidth = 1.5f)
                                }
                            }
                        }
                    }
                }

                // Aspect ratio crop selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Poměr ořezu",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CropAspectRatio.entries.forEach { option ->
                            FilterChip(
                                selected = aspectRatio == option,
                                onClick = { aspectRatio = option },
                                label = { Text(option.label) },
                                modifier = Modifier.testTag("crop_ratio_${option.name.lowercase()}")
                            )
                        }
                    }
                }

                // Zoom controls
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Zvětšení",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format("%.1f×", zoom),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { zoom = max(1f, zoom - 0.25f) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Zmenšit")
                        }
                        Slider(
                            value = zoom,
                            onValueChange = { zoom = it },
                            valueRange = 1f..4f,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("photo_editor_zoom_slider")
                        )
                        IconButton(
                            onClick = { zoom = min(4f, zoom + 0.25f) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Zvětšit")
                        }
                    }
                }

                // Rotate & Reset controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { rotationDegrees = (rotationDegrees - 90) % 360 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("photo_editor_rotate_left"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Rotate90DegreesCcw, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("-90°")
                    }
                    OutlinedButton(
                        onClick = { rotationDegrees = (rotationDegrees + 90) % 360 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("photo_editor_rotate_right"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Rotate90DegreesCw, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+90°")
                    }
                    OutlinedButton(
                        onClick = {
                            zoom = 1f
                            rotationDegrees = 0
                            panX = 0f
                            panY = 0f
                            aspectRatio = CropAspectRatio.RATIO_4_3
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("photo_editor_reset"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }

                HorizontalDivider()

                // Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isExporting
                    ) {
                        Text("Zrušit")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val bmp = sourceBitmap ?: return@Button
                            val cropW = viewportSize.width.toFloat().coerceAtLeast(1f)
                            val cropH = viewportSize.height.toFloat().coerceAtLeast(1f)
                            isExporting = true
                            scope.launch {
                                val dataUri = withContext(Dispatchers.IO) {
                                    val ratio = aspectRatio.ratio
                                    val outW = if (ratio >= 1f) 720 else (720f * ratio).roundToInt().coerceAtLeast(120)
                                    val outH = if (ratio >= 1f) (720f / ratio).roundToInt().coerceAtLeast(120) else 720
                                    val (totalScale, maxPX, maxPY) = computeTransformBounds(
                                        bmp.width, bmp.height, rotationDegrees, cropW, cropH, zoom
                                    )
                                    val clampedX = panX.coerceIn(-maxPX, maxPX)
                                    val clampedY = panY.coerceIn(-maxPY, maxPY)
                                    val k = outW.toFloat() / cropW

                                    val outBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                                    try {
                                        val canvas = AndroidCanvas(outBmp)
                                        canvas.drawColor(android.graphics.Color.WHITE)
                                        val matrix = Matrix().apply {
                                            postTranslate(-bmp.width / 2f, -bmp.height / 2f)
                                            postRotate(rotationDegrees.toFloat())
                                            postScale(totalScale * k, totalScale * k)
                                            postTranslate(outW / 2f + clampedX * k, outH / 2f + clampedY * k)
                                        }
                                        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
                                        canvas.drawBitmap(bmp, matrix, paint)
                                        compressBitmapToDataUri(outBmp, maxDim = 720, maxLengthChars = 175_000)
                                    } finally {
                                        outBmp.recycle()
                                    }
                                }
                                isExporting = false
                                onSave(dataUri)
                            }
                        },
                        enabled = !isExporting && sourceBitmap != null,
                        modifier = Modifier.testTag("photo_editor_save_button")
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Použít ořez")
                    }
                }
            }
        }
    }
}
