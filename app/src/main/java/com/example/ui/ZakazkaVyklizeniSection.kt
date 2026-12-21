package com.example.ui

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.media.ExifInterface
import androidx.core.content.FileProvider
import com.example.data.VYKLIZENI_FOTO_COUNT
import com.example.data.VYKLIZENI_PDF_COUNT
import com.example.data.VYKLIZENI_PRITOMNI_COUNT
import com.example.data.VYKLIZENI_VIDEO_COUNT
import com.example.data.VyklizeniPrilohaRef
import com.example.data.Zakazka
import com.example.data.ZakazkaVyklizeni
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

private const val MAX_VYKLIZENI_VIDEO_BYTES = 15 * 1024 * 1024
private const val MAX_VYKLIZENI_PDF_BYTES = 10 * 1024 * 1024

private class VyklizeniTakePictureContract : ActivityResultContract<Uri, Boolean>() {
    override fun createIntent(context: Context, input: Uri): Intent {
        return Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, input)
            clipData = ClipData.newRawUri("", input)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Boolean = resultCode == Activity.RESULT_OK
}

private class VyklizeniCaptureVideoContract : ActivityResultContract<Uri, Uri?>() {
    override fun createIntent(context: Context, input: Uri): Intent {
        return Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, input)
            putExtra(MediaStore.EXTRA_SIZE_LIMIT, 14L * 1024L * 1024L)
            putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 0)
            clipData = ClipData.newRawUri("", input)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        if (resultCode != Activity.RESULT_OK) return null
        return intent?.data
    }
}

private data class PendingVyklizeniDelete(
    val typ: String, // "foto", "video", "pdf"
    val slotIndex: Int,
    val ref: VyklizeniPrilohaRef,
    val label: String
)

private data class ProcessedPhotoPayload(
    val fullJpegBytes: ByteArray,
    val thumbDataUri: String,
    val fileName: String
)

private data class ProcessedBinaryPayload(
    val bytes: ByteArray,
    val mimeType: String,
    val fileName: String,
    val thumbDataUri: String = ""
)

@Composable
fun ZakazkaVyklizeniSection(
    zakazkaId: String,
    vyklizeniRaw: ZakazkaVyklizeni,
    viewModel: AppViewModel,
    onVyklizeniChange: (ZakazkaVyklizeni, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vyklizeni = remember(vyklizeniRaw) { vyklizeniRaw.normalized() }

    var busyMessage by remember { mutableStateOf<String?>(null) }

    // Photo capture/picker state
    var photoSlotForPickerDialog by remember { mutableStateOf<Int?>(null) }
    var activePhotoSlotIndex by remember { mutableStateOf<Int?>(null) }
    var pendingPhotoCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingPhotoCameraFilePath by remember { mutableStateOf<String?>(null) }
    var previewPhotoSlotIndex by remember { mutableStateOf<Int?>(null) }

    // Video capture/picker state
    var videoSlotForPickerDialog by remember { mutableStateOf<Int?>(null) }
    var activeVideoSlotIndex by remember { mutableStateOf<Int?>(null) }
    var pendingVideoCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingVideoCameraFilePath by remember { mutableStateOf<String?>(null) }

    // PDF picker state
    var activePdfSlotIndex by remember { mutableStateOf<Int?>(null) }

    // 2-step delete confirmation state
    var pendingDelete by remember { mutableStateOf<PendingVyklizeniDelete?>(null) }

    fun handlePhotoPicked(slotIdx: Int, uri: Uri, fallbackFilePath: String? = null) {
        scope.launch {
            busyMessage = "Zpracovávám a ukládám fotografii ${slotIdx + 1}..."
            val processed = withContext(Dispatchers.IO) {
                preparePhotoPayload(context, uri, fallbackFilePath, slotIdx)
            }
            if (processed == null) {
                busyMessage = null
                Toast.makeText(context, "Nepodařilo se načíst fotografii.", Toast.LENGTH_LONG).show()
                return@launch
            }
            val oldRef = vyklizeni.fotografie.getOrNull(slotIdx)
            viewModel.uploadVyklizeniPriloha(
                zakazkaId = zakazkaId,
                typ = "foto",
                nazev = processed.fileName,
                mimeType = "image/jpeg",
                bytes = processed.fullJpegBytes,
                nahledBase64 = processed.thumbDataUri
            ) { res ->
                busyMessage = null
                res.onSuccess { newRef ->
                    val nextList = vyklizeni.fotografie.toMutableList()
                    if (slotIdx in nextList.indices) nextList[slotIdx] = newRef
                    onVyklizeniChange(vyklizeni.copy(fotografie = nextList), true)
                    if (oldRef != null && oldRef.id.isNotBlank() && oldRef.id != newRef.id) {
                        viewModel.deleteVyklizeniPriloha(oldRef)
                    }
                    Toast.makeText(context, "Foto ${slotIdx + 1} uloženo do cloudu", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Chyba nahrání fotografie", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun handleVideoPicked(slotIdx: Int, uri: Uri?, fallbackFilePath: String? = null) {
        scope.launch {
            busyMessage = "Zpracovávám a nahrávám video ${slotIdx + 1}..."
            val processed = withContext(Dispatchers.IO) {
                prepareVideoPayload(context, uri, fallbackFilePath, slotIdx)
            }
            if (processed.isFailure) {
                busyMessage = null
                Toast.makeText(
                    context,
                    processed.exceptionOrNull()?.localizedMessage ?: "Nepodařilo se načíst video.",
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }
            val payload = processed.getOrNull()!!
            val oldRef = vyklizeni.videa.getOrNull(slotIdx)
            viewModel.uploadVyklizeniPriloha(
                zakazkaId = zakazkaId,
                typ = "video",
                nazev = payload.fileName,
                mimeType = payload.mimeType,
                bytes = payload.bytes,
                nahledBase64 = payload.thumbDataUri
            ) { res ->
                busyMessage = null
                res.onSuccess { newRef ->
                    val nextList = vyklizeni.videa.toMutableList()
                    if (slotIdx in nextList.indices) nextList[slotIdx] = newRef
                    onVyklizeniChange(vyklizeni.copy(videa = nextList), true)
                    if (oldRef != null && oldRef.id.isNotBlank() && oldRef.id != newRef.id) {
                        viewModel.deleteVyklizeniPriloha(oldRef)
                    }
                    Toast.makeText(context, "Video ${slotIdx + 1} uloženo do cloudu", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Chyba nahrání videa", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun handlePdfPicked(slotIdx: Int, uri: Uri) {
        scope.launch {
            busyMessage = "Nahrávám PDF dokument ${slotIdx + 1}..."
            val processed = withContext(Dispatchers.IO) {
                preparePdfPayload(context, uri, slotIdx)
            }
            if (processed.isFailure) {
                busyMessage = null
                Toast.makeText(
                    context,
                    processed.exceptionOrNull()?.localizedMessage ?: "Nepodařilo se načíst PDF.",
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }
            val payload = processed.getOrNull()!!
            val oldRef = vyklizeni.dokumentyPdf.getOrNull(slotIdx)
            viewModel.uploadVyklizeniPriloha(
                zakazkaId = zakazkaId,
                typ = "pdf",
                nazev = payload.fileName,
                mimeType = payload.mimeType,
                bytes = payload.bytes,
                nahledBase64 = ""
            ) { res ->
                busyMessage = null
                res.onSuccess { newRef ->
                    val nextList = vyklizeni.dokumentyPdf.toMutableList()
                    if (slotIdx in nextList.indices) nextList[slotIdx] = newRef
                    onVyklizeniChange(vyklizeni.copy(dokumentyPdf = nextList), true)
                    if (oldRef != null && oldRef.id.isNotBlank() && oldRef.id != newRef.id) {
                        viewModel.deleteVyklizeniPriloha(oldRef)
                    }
                    Toast.makeText(context, "PDF dokument ${slotIdx + 1} uložen do cloudu", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Chyba nahrání PDF", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun downloadAndOpenExternal(ref: VyklizeniPrilohaRef, shareOnly: Boolean = false) {
        if (ref.id.isBlank()) {
            Toast.makeText(context, "Soubor není uložen v cloudu.", Toast.LENGTH_SHORT).show()
            return
        }
        busyMessage = "Stahuji ${ref.nazev.ifBlank { "přílohu" }}..."
        viewModel.downloadVyklizeniPriloha(ref) { res ->
            busyMessage = null
            res.onSuccess { bytes ->
                scope.launch {
                    val file = withContext(Dispatchers.IO) {
                        writeBytesToSharedCache(context, ref.nazev, ref.mimeType, bytes)
                    }
                    if (file == null) {
                        Toast.makeText(context, "Nepodařilo se uložit dočasný soubor.", Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    openOrShareCachedFile(context, file, ref.mimeType, shareOnly)
                }
            }.onFailure { err ->
                Toast.makeText(context, err.localizedMessage ?: "Stažení přílohy selhalo", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Launchers (Zero-permission Photo Picker, OpenDocument, and FileProvider Camera/Video)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slot = activePhotoSlotIndex
        activePhotoSlotIndex = null
        if (uri != null && slot != null) {
            handlePhotoPicked(slot, uri)
        }
    }

    val photoCameraLauncher = rememberLauncherForActivityResult(
        contract = VyklizeniTakePictureContract()
    ) { ok ->
        val slot = activePhotoSlotIndex
        val uri = pendingPhotoCameraUri
        val path = pendingPhotoCameraFilePath
        activePhotoSlotIndex = null
        pendingPhotoCameraUri = null
        pendingPhotoCameraFilePath = null
        if (ok && slot != null && uri != null) {
            handlePhotoPicked(slot, uri, path)
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slot = activeVideoSlotIndex
        activeVideoSlotIndex = null
        if (uri != null && slot != null) {
            handleVideoPicked(slot, uri)
        }
    }

    val videoCaptureLauncher = rememberLauncherForActivityResult(
        contract = VyklizeniCaptureVideoContract()
    ) { returnedUri ->
        val slot = activeVideoSlotIndex
        val expectedUri = pendingVideoCameraUri
        val expectedPath = pendingVideoCameraFilePath
        activeVideoSlotIndex = null
        pendingVideoCameraUri = null
        pendingVideoCameraFilePath = null
        if (slot != null && (returnedUri != null || (!expectedPath.isNullOrBlank() && File(expectedPath).length() > 0L))) {
            handleVideoPicked(slot, returnedUri ?: expectedUri, expectedPath)
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val slot = activePdfSlotIndex
        activePdfSlotIndex = null
        if (uri != null && slot != null) {
            handlePdfPicked(slot, uri)
        }
    }

    // Photo source chooser dialog
    photoSlotForPickerDialog?.let { slotIdx ->
        AlertDialog(
            onDismissRequest = { photoSlotForPickerDialog = null },
            title = { Text("Foto ${slotIdx + 1} – Vyklizení", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Vyberte zdroj fotografie. Fotografie se automaticky optimalizuje a synchronizuje mezi Androidem a PC.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            photoSlotForPickerDialog = null
                            val created = createTempMediaUri(context, "vyklizeni_foto_${slotIdx + 1}_${System.currentTimeMillis()}.jpg")
                            if (created != null) {
                                activePhotoSlotIndex = slotIdx
                                pendingPhotoCameraUri = created.first
                                pendingPhotoCameraFilePath = created.second.absolutePath
                                runCatching { photoCameraLauncher.launch(created.first) }.onFailure {
                                    Toast.makeText(context, "Fotoaparát není na tomto zařízení dostupný.", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, "Nepodařilo se připravit soubor pro fotoaparát.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("vyklizeni_foto_camera_btn")
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Vyfotit fotoaparátem")
                    }
                    FilledTonalButton(
                        onClick = {
                            photoSlotForPickerDialog = null
                            activePhotoSlotIndex = slotIdx
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("vyklizeni_foto_gallery_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Vybrat z galerie")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { photoSlotForPickerDialog = null }) { Text("Zrušit") }
            }
        )
    }

    // Video source chooser dialog
    videoSlotForPickerDialog?.let { slotIdx ->
        AlertDialog(
            onDismissRequest = { videoSlotForPickerDialog = null },
            title = { Text("Video ${slotIdx + 1} – Vyklizení", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Maximální velikost jednoho videa pro cloudovou synchronizaci je 15 MB.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            videoSlotForPickerDialog = null
                            val created = createTempMediaUri(context, "vyklizeni_video_${slotIdx + 1}_${System.currentTimeMillis()}.mp4")
                            if (created != null) {
                                activeVideoSlotIndex = slotIdx
                                pendingVideoCameraUri = created.first
                                pendingVideoCameraFilePath = created.second.absolutePath
                                runCatching { videoCaptureLauncher.launch(created.first) }.onFailure {
                                    Toast.makeText(context, "Kamera není na tomto zařízení dostupná.", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, "Nepodařilo se připravit soubor pro video.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("vyklizeni_video_camera_btn")
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Natočit video")
                    }
                    FilledTonalButton(
                        onClick = {
                            videoSlotForPickerDialog = null
                            activeVideoSlotIndex = slotIdx
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("vyklizeni_video_gallery_btn")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Vybrat video ze zařízení")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { videoSlotForPickerDialog = null }) { Text("Zrušit") }
            }
        )
    }

    // Full-resolution photo preview dialog
    previewPhotoSlotIndex?.let { slotIdx ->
        val ref = vyklizeni.fotografie.getOrNull(slotIdx)
        if (ref != null && ref.isFilled) {
            VyklizeniPhotoPreviewDialog(
                slotNumber = slotIdx + 1,
                ref = ref,
                viewModel = viewModel,
                onDismiss = { previewPhotoSlotIndex = null },
                onReplace = {
                    previewPhotoSlotIndex = null
                    photoSlotForPickerDialog = slotIdx
                },
                onShare = { downloadAndOpenExternal(ref, shareOnly = true) },
                onRequestDelete = {
                    previewPhotoSlotIndex = null
                    pendingDelete = PendingVyklizeniDelete(
                        typ = "foto",
                        slotIndex = slotIdx,
                        ref = ref,
                        label = "Foto ${slotIdx + 1} (${ref.nazev.ifBlank { "Vyklizení" }})"
                    )
                }
            )
        } else {
            previewPhotoSlotIndex = null
        }
    }

    // Mandatory 2-step delete dialog for any media slot
    pendingDelete?.let { del ->
        TwoStepDeleteDialog(
            itemTitle = del.label,
            detailText = "Opravdu chcete odstranit přílohu „${del.label}“ ze sekce VYKLIZENÍ?",
            onConfirmDelete = {
                val target = del
                pendingDelete = null
                if (target.ref.id.isNotBlank()) {
                    viewModel.deleteVyklizeniPriloha(target.ref)
                }
                val updated = when (target.typ) {
                    "foto" -> {
                        val next = vyklizeni.fotografie.toMutableList()
                        if (target.slotIndex in next.indices) next[target.slotIndex] = VyklizeniPrilohaRef()
                        vyklizeni.copy(fotografie = next)
                    }
                    "video" -> {
                        val next = vyklizeni.videa.toMutableList()
                        if (target.slotIndex in next.indices) next[target.slotIndex] = VyklizeniPrilohaRef()
                        vyklizeni.copy(videa = next)
                    }
                    else -> {
                        val next = vyklizeni.dokumentyPdf.toMutableList()
                        if (target.slotIndex in next.indices) next[target.slotIndex] = VyklizeniPrilohaRef()
                        vyklizeni.copy(dokumentyPdf = next)
                    }
                }
                onVyklizeniChange(updated, true)
                Toast.makeText(context, "Příloha odstraněna", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { pendingDelete = null }
        )
    }

    // Main Card UI
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("zakazka_vyklizeni_card"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Inventory2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "VYKLIZENÍ",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Foto ${vyklizeni.photoCount}/$VYKLIZENI_FOTO_COUNT • Video ${vyklizeni.videoCount}/$VYKLIZENI_VIDEO_COUNT • PDF ${vyklizeni.pdfCount}/$VYKLIZENI_PDF_COUNT",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (busyMessage != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = busyMessage.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            // 1. Datum vyklizení
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = vyklizeni.datumVyklizeni,
                    onValueChange = { onVyklizeniChange(vyklizeni.copy(datumVyklizeni = it), false) },
                    label = { Text("Datum vyklizení") },
                    placeholder = { Text("dd.MM.rrrr") },
                    leadingIcon = { Icon(Icons.Default.Event, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vyklizeni_datum_input")
                )
                FilledTonalButton(
                    onClick = {
                        onVyklizeniChange(
                            vyklizeni.copy(datumVyklizeni = Zakazka.todayDateString()),
                            false
                        )
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("vyklizeni_datum_dnes_btn")
                ) {
                    Text("Dnes")
                }
            }

            HorizontalDivider()

            // 2. Přítomni (3x jméno, příjmení + telefon)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.People,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Přítomni (3× jméno, příjmení a telefon)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                for (i in 0 until VYKLIZENI_PRITOMNI_COUNT) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = vyklizeni.pritomni.getOrElse(i) { "" },
                                onValueChange = { nextVal ->
                                    val updatedList = vyklizeni.pritomni.toMutableList()
                                    updatedList[i] = nextVal
                                    onVyklizeniChange(vyklizeni.copy(pritomni = updatedList), false)
                                },
                                label = { Text("Přítomný ${i + 1} – jméno a příjmení") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vyklizeni_pritomny_${i + 1}_input")
                            )
                            OutlinedTextField(
                                value = vyklizeni.pritomniTelefony.getOrElse(i) { "" },
                                onValueChange = { nextTel ->
                                    val updatedPhones = vyklizeni.pritomniTelefony.toMutableList()
                                    updatedPhones[i] = nextTel
                                    onVyklizeniChange(vyklizeni.copy(pritomniTelefony = updatedPhones), false)
                                },
                                label = { Text("Telefon") },
                                placeholder = { Text("+420 777 111 222") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Phone,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vyklizeni_pritomny_${i + 1}_telefon_input")
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // 3. Foto dokumentace (6x foto)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Foto dokumentace (6× foto)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${vyklizeni.photoCount} / $VYKLIZENI_FOTO_COUNT",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                for (rowIdx in 0 until 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (colIdx in 0 until 3) {
                            val slotIdx = rowIdx * 3 + colIdx
                            val ref = vyklizeni.fotografie.getOrElse(slotIdx) { VyklizeniPrilohaRef() }
                            VyklizeniPhotoSlotTile(
                                slotIndex = slotIdx,
                                ref = ref,
                                onClick = {
                                    if (ref.isFilled) {
                                        previewPhotoSlotIndex = slotIdx
                                    } else {
                                        photoSlotForPickerDialog = slotIdx
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // 4. Video (2x video)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Video dokumentace (2× video)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${vyklizeni.videoCount} / $VYKLIZENI_VIDEO_COUNT (max 15 MB)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (slotIdx in 0 until VYKLIZENI_VIDEO_COUNT) {
                        val ref = vyklizeni.videa.getOrElse(slotIdx) { VyklizeniPrilohaRef() }
                        VyklizeniVideoSlotCard(
                            slotIndex = slotIdx,
                            ref = ref,
                            onAddOrReplace = { videoSlotForPickerDialog = slotIdx },
                            onPlay = { downloadAndOpenExternal(ref, shareOnly = false) },
                            onRequestDelete = {
                                pendingDelete = PendingVyklizeniDelete(
                                    typ = "video",
                                    slotIndex = slotIdx,
                                    ref = ref,
                                    label = "Video ${slotIdx + 1} (${ref.nazev.ifBlank { "Vyklizení" }})"
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            HorizontalDivider()

            // 5. Dokumenty PDF : Upomínky, maily (3x dokument)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Dokumenty PDF – Upomínky, maily (3× dokument)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${vyklizeni.pdfCount} / $VYKLIZENI_PDF_COUNT",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                for (slotIdx in 0 until VYKLIZENI_PDF_COUNT) {
                    val ref = vyklizeni.dokumentyPdf.getOrElse(slotIdx) { VyklizeniPrilohaRef() }
                    VyklizeniPdfSlotRow(
                        slotIndex = slotIdx,
                        ref = ref,
                        onPickOrReplace = {
                            activePdfSlotIndex = slotIdx
                            pdfPickerLauncher.launch(arrayOf("application/pdf"))
                        },
                        onOpen = { downloadAndOpenExternal(ref, shareOnly = false) },
                        onShare = { downloadAndOpenExternal(ref, shareOnly = true) },
                        onRequestDelete = {
                            pendingDelete = PendingVyklizeniDelete(
                                typ = "pdf",
                                slotIndex = slotIdx,
                                ref = ref,
                                label = "PDF dokument ${slotIdx + 1} (${ref.nazev.ifBlank { "Dokument" }})"
                            )
                        }
                    )
                }
            }

            HorizontalDivider()

            // 6. Poznámka
            OutlinedTextField(
                value = vyklizeni.poznamka,
                onValueChange = { onVyklizeniChange(vyklizeni.copy(poznamka = it), false) },
                label = { Text("Poznámka k vyklizení") },
                placeholder = { Text("Stav kóje, obsah, předání klíčů, poznámky k upomínkám...") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vyklizeni_poznamka_input")
            )
        }
    }
}

@Composable
private fun VyklizeniPhotoSlotTile(
    slotIndex: Int,
    ref: VyklizeniPrilohaRef,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbBitmap = remember(ref.nahledBase64) {
        decodeBase64DataUriToBitmap(ref.nahledBase64)
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .aspectRatio(1f)
            .defaultMinSize(minWidth = 48.dp, minHeight = 84.dp)
            .testTag("vyklizeni_foto_slot_${slotIndex + 1}"),
        shape = RoundedCornerShape(10.dp),
        color = if (ref.isFilled) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = if (ref.isFilled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap.asImageBitmap(),
                    contentDescription = "Vyklizení foto ${slotIndex + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(bottomEnd = 8.dp),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        text = "${slotIndex + 1}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            } else if (ref.isFilled) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(6.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Foto ${slotIndex + 1}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddAPhoto,
                        contentDescription = "Přidat foto ${slotIndex + 1}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Foto ${slotIndex + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun VyklizeniVideoSlotCard(
    slotIndex: Int,
    ref: VyklizeniPrilohaRef,
    onAddOrReplace: () -> Unit,
    onPlay: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbBitmap = remember(ref.nahledBase64) {
        decodeBase64DataUriToBitmap(ref.nahledBase64)
    }

    Card(
        modifier = modifier.testTag("vyklizeni_video_slot_${slotIndex + 1}"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        border = BorderStroke(
            width = 1.dp,
            color = if (ref.isFilled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        if (!ref.isFilled) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 112.dp)
                    .clickable(onClick = onAddOrReplace)
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = "Přidat video ${slotIndex + 1}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "Video ${slotIndex + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Natočit / vybrat",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .background(Color(0xFF1E293B))
                        .clickable(onClick = onPlay),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumbBitmap != null) {
                        Image(
                            bitmap = thumbBitmap.asImageBitmap(),
                            contentDescription = "Náhled videa ${slotIndex + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Přehrát video ${slotIndex + 1}",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = ref.nazev.ifBlank { "Video ${slotIndex + 1}" },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOfNotNull(
                        ref.formattedSize().takeIf { it.isNotBlank() },
                        ref.pridanoKdy.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onAddOrReplace,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Nahradit", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(
                            onClick = onRequestDelete,
                            modifier = Modifier.testTag("vyklizeni_video_delete_${slotIndex + 1}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Smazat video ${slotIndex + 1}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VyklizeniPdfSlotRow(
    slotIndex: Int,
    ref: VyklizeniPrilohaRef,
    onPickOrReplace: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRequestDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (ref.isFilled) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        border = BorderStroke(
            width = 1.dp,
            color = if (ref.isFilled) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vyklizeni_pdf_slot_${slotIndex + 1}")
    ) {
        if (!ref.isFilled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clickable(onClick = onPickOrReplace)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.UploadFile,
                    contentDescription = "Nahrát PDF dokument ${slotIndex + 1}",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PDF dokument ${slotIndex + 1} (Upomínka / e-mail)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Klepněte pro výběr PDF souboru (max 10 MB)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpen)
                    .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = "PDF dokument ${slotIndex + 1}",
                    tint = Color(0xFFB91C1C),
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ref.nazev.ifBlank { "Dokument ${slotIndex + 1}.pdf" },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOfNotNull(
                        "Dokument ${slotIndex + 1}",
                        ref.formattedSize().takeIf { it.isNotBlank() },
                        ref.pridanoKdy.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onOpen,
                    modifier = Modifier.testTag("vyklizeni_pdf_open_${slotIndex + 1}")
                ) {
                    Icon(Icons.Default.Description, contentDescription = "Otevřít PDF ${slotIndex + 1}", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("vyklizeni_pdf_share_${slotIndex + 1}")
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Sdílet PDF ${slotIndex + 1}")
                }
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.testTag("vyklizeni_pdf_delete_${slotIndex + 1}")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Smazat PDF ${slotIndex + 1}", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun VyklizeniPhotoPreviewDialog(
    slotNumber: Int,
    ref: VyklizeniPrilohaRef,
    viewModel: AppViewModel,
    onDismiss: () -> Unit,
    onReplace: () -> Unit,
    onShare: () -> Unit,
    onRequestDelete: () -> Unit
) {
    var displayBitmap by remember(ref.id, ref.nahledBase64) {
        mutableStateOf(decodeBase64DataUriToBitmap(ref.nahledBase64))
    }
    var isLoadingFull by remember(ref.id) { mutableStateOf(ref.id.isNotBlank() && ref.chunkCount > 0) }

    LaunchedEffect(ref.id) {
        if (ref.id.isNotBlank() && ref.chunkCount > 0) {
            isLoadingFull = true
            viewModel.downloadVyklizeniPriloha(ref) { res ->
                isLoadingFull = false
                res.onSuccess { bytes ->
                    val decoded = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                    if (decoded != null) displayBitmap = decoded
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 560.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Vyklizení – Foto $slotNumber",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val meta = listOfNotNull(
                            ref.nazev.takeIf { it.isNotBlank() },
                            ref.formattedSize().takeIf { it.isNotBlank() },
                            ref.pridanoKdy.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Zavřít náhled")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0F172A)),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = displayBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Detail fotografie $slotNumber",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (isLoadingFull) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .size(24.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onReplace,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Nahradit")
                    }
                    FilledTonalButton(
                        onClick = onShare,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sdílet")
                    }
                    Button(
                        onClick = onRequestDelete,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Smazat")
                    }
                }
            }
        }
    }
}

// --- Media & File Helpers ---

private fun createTempMediaUri(context: Context, fileName: String): Pair<Uri, File>? {
    return runCatching {
        val dir = File(context.cacheDir, "vyklizeni_media").apply { mkdirs() }
        val file = File(dir, fileName)
        if (!file.exists()) file.createNewFile()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        uri to file
    }.getOrNull()
}

private fun queryDisplayName(context: Context, uri: Uri, fallback: String): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)?.trim()
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
    }
    return fallback
}

private fun decodeBase64DataUriToBitmap(dataUri: String): Bitmap? {
    if (dataUri.isBlank()) return null
    return runCatching {
        val pure = if (dataUri.contains(",")) dataUri.substringAfter(",") else dataUri
        val bytes = Base64.decode(pure, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

private fun scaleBitmapMaxDim(source: Bitmap, maxDim: Int): Bitmap {
    val w = source.width
    val h = source.height
    if (w <= maxDim && h <= maxDim) return source
    val scale = minOf(maxDim.toFloat() / w.coerceAtLeast(1), maxDim.toFloat() / h.coerceAtLeast(1))
    val tw = (w * scale).toInt().coerceAtLeast(1)
    val th = (h * scale).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, tw, th, true)
}

private fun encodeBitmapToJpegBytes(bitmap: Bitmap, maxDim: Int, quality: Int): ByteArray {
    val scaled = scaleBitmapMaxDim(bitmap, maxDim)
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
    if (scaled !== bitmap) scaled.recycle()
    return out.toByteArray()
}

private fun preparePhotoPayload(
    context: Context,
    uri: Uri,
    fallbackFilePath: String?,
    slotIdx: Int
): ProcessedPhotoPayload? {
    return runCatching {
        val rawBytes = readBytesFromUriOrPath(context, uri, fallbackFilePath) ?: return null
        if (rawBytes.isEmpty()) return null

        val exifOrientation = runCatching {
            ExifInterface(rawBytes.inputStream()).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 2560 || bounds.outHeight / sample > 2560) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(
            rawBytes,
            0,
            rawBytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null

        val oriented = rotateBitmapByExif(decoded, exifOrientation)
        try {
            val fullBytes = encodeBitmapToJpegBytes(oriented, maxDim = 1280, quality = 80)
            val thumbBytes = encodeBitmapToJpegBytes(oriented, maxDim = 280, quality = 70)
            val thumbUri = "data:image/jpeg;base64,${Base64.encodeToString(thumbBytes, Base64.NO_WRAP)}"
            val name = queryDisplayName(context, uri, "vyklizeni_foto_${slotIdx + 1}.jpg")
            ProcessedPhotoPayload(
                fullJpegBytes = fullBytes,
                thumbDataUri = thumbUri,
                fileName = name
            )
        } finally {
            oriented.recycle()
            if (oriented !== decoded) decoded.recycle()
        }
    }.getOrNull()
}

private fun rotateBitmapByExif(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        else -> return bitmap
    }
    return runCatching {
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }.getOrDefault(bitmap)
}

private fun prepareVideoPayload(
    context: Context,
    uri: Uri?,
    fallbackFilePath: String?,
    slotIdx: Int
): Result<ProcessedBinaryPayload> {
    return runCatching {
        val bytes = readBytesFromUriOrPath(context, uri, fallbackFilePath, maxBytes = MAX_VYKLIZENI_VIDEO_BYTES)
            ?: throw IllegalStateException("Nepodařilo se načíst video.")
        if (bytes.isEmpty()) throw IllegalStateException("Vybrané video je prázdné.")
        if (bytes.size > MAX_VYKLIZENI_VIDEO_BYTES) {
            throw IllegalArgumentException("Video přesahuje limit 15 MB. Natočte prosím kratší záznam.")
        }

        val mime = uri?.let { context.contentResolver.getType(it) }?.takeIf { it.startsWith("video/") } ?: "video/mp4"
        val name = uri?.let { queryDisplayName(context, it, "vyklizeni_video_${slotIdx + 1}.mp4") }
            ?: "vyklizeni_video_${slotIdx + 1}.mp4"

        val thumbDataUri = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                if (uri != null) {
                    retriever.setDataSource(context, uri)
                } else if (!fallbackFilePath.isNullOrBlank()) {
                    retriever.setDataSource(fallbackFilePath)
                }
                val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (frame != null) {
                    try {
                        val thumbBytes = encodeBitmapToJpegBytes(frame, maxDim = 280, quality = 68)
                        "data:image/jpeg;base64,${Base64.encodeToString(thumbBytes, Base64.NO_WRAP)}"
                    } finally {
                        frame.recycle()
                    }
                } else {
                    ""
                }
            } finally {
                retriever.release()
            }
        }.getOrDefault("")

        ProcessedBinaryPayload(
            bytes = bytes,
            mimeType = mime,
            fileName = name,
            thumbDataUri = thumbDataUri
        )
    }
}

private fun preparePdfPayload(
    context: Context,
    uri: Uri,
    slotIdx: Int
): Result<ProcessedBinaryPayload> {
    return runCatching {
        val bytes = readBytesFromUriOrPath(context, uri, null, maxBytes = MAX_VYKLIZENI_PDF_BYTES)
            ?: throw IllegalStateException("Nepodařilo se načíst PDF soubor.")
        if (bytes.isEmpty()) throw IllegalStateException("Vybraný PDF soubor je prázdný.")
        if (bytes.size > MAX_VYKLIZENI_PDF_BYTES) {
            throw IllegalArgumentException("PDF soubor přesahuje limit 10 MB.")
        }
        val name = queryDisplayName(context, uri, "vyklizeni_dokument_${slotIdx + 1}.pdf")
        ProcessedBinaryPayload(
            bytes = bytes,
            mimeType = "application/pdf",
            fileName = name
        )
    }
}

private fun readBytesFromUriOrPath(
    context: Context,
    uri: Uri?,
    fallbackFilePath: String?,
    maxBytes: Int = 16 * 1024 * 1024
): ByteArray? {
    val stream = (uri?.let { runCatching { context.contentResolver.openInputStream(it) }.getOrNull() })
        ?: fallbackFilePath?.let { path ->
            val f = File(path)
            if (f.exists() && f.length() > 0L) f.inputStream() else null
        }
        ?: return null

    stream.use { input ->
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Soubor překračuje maximální povolenou velikost (${maxBytes / (1024 * 1024)} MB).")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }
}

private fun writeBytesToSharedCache(
    context: Context,
    rawName: String,
    mimeType: String,
    bytes: ByteArray
): File? {
    return runCatching {
        val dir = File(context.cacheDir, "vyklizeni_downloads").apply { mkdirs() }
        val ext = when {
            mimeType.contains("pdf", ignoreCase = true) -> ".pdf"
            mimeType.contains("video", ignoreCase = true) -> ".mp4"
            else -> ".jpg"
        }
        val safeBase = rawName.trim().replace(Regex("[^a-zA-Z0-9._\\-]"), "_").ifBlank { "priloha$ext" }
        val finalName = if (safeBase.contains('.')) safeBase else "$safeBase$ext"
        val outFile = File(dir, finalName)
        FileOutputStream(outFile).use { it.write(bytes) }
        outFile
    }.getOrNull()
}

private fun openOrShareCachedFile(
    context: Context,
    file: File,
    mimeType: String,
    shareOnly: Boolean
) {
    val uri = runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull() ?: return

    val resolvedMime = mimeType.ifBlank { "*/*" }
    if (!shareOnly) {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, resolvedMime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            context.startActivity(Intent.createChooser(viewIntent, "Otevřít přílohu"))
            true
        }.getOrDefault(false)
        if (opened) return
    }

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = resolvedMime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(shareIntent, "Sdílet přílohu"))
    }.onFailure {
        Toast.makeText(context, "V zařízení není aplikace pro otevření tohoto souboru.", Toast.LENGTH_LONG).show()
    }
}
