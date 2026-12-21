package com.example.ui

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CANONICAL_KOJE_TYPES
import com.example.data.DEFAULT_SKLAD_ID
import com.example.data.Koje
import com.example.data.MAPA_GRID_STEP
import com.example.data.NajemceZaznam
import com.example.data.Rezervace
import com.example.data.defaultMapaSirka
import com.example.data.defaultMapaVyska
import com.example.data.nextSystemNumber
import com.example.data.normalizeKojeTypeCode
import com.example.data.sortNajemciWithActiveFirst
import com.example.data.verifyActiveTenant
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MAX_KOJE_PHOTOS = 4

/**
 * Custom TakePicture contract that explicitly attaches ClipData and READ/WRITE URI flags
 * so Samsung, Xiaomi, Huawei, and Android 14-16 camera apps can always write to FileProvider URIs.
 */
private class TakePictureWithGrantsContract : ActivityResultContract<Uri, Boolean>() {
    override fun createIntent(context: Context, input: Uri): Intent {
        return Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, input)
            clipData = ClipData.newRawUri("", input)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Boolean {
        return resultCode == Activity.RESULT_OK
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KojeDetailScreen(
    kojeId: String?,
    viewModel: AppViewModel,
    onNavigateToCreateZakazka: (String?, String?) -> Unit = { _, _ -> },
    onNavigateBack: () -> Unit
) {
    val isNew = (kojeId == null || kojeId == "-1" || kojeId == "new" || kojeId.isBlank())
    val draftKey = if (isNew) "__new__" else kojeId!!
    val allKojeList by viewModel.vsechnyKoje.collectAsStateWithLifecycle()
    val koje = remember(kojeId, allKojeList) {
        if (isNew) null else allKojeList.find { it.id == kojeId }
    }
    val rezervaceList by viewModel.vsechnyRezervace.collectAsStateWithLifecycle()
    val zakazkyList by viewModel.vsechnyZakazky.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    var znaceni by rememberSaveable(draftKey) { mutableStateOf("") }
    // Systémové číslo (001, 002, ...) a jediný sklad areálu
    var preservedKod by rememberSaveable(draftKey) { mutableStateOf("") }
    var preservedSkladId by rememberSaveable(draftKey) { mutableStateOf(DEFAULT_SKLAD_ID) }
    var typ by rememberSaveable(draftKey) { mutableStateOf("M") }
    var popis by rememberSaveable(draftKey) { mutableStateOf("") }
    var stav by rememberSaveable(draftKey) { mutableStateOf("Volná") }
    var najemceJmeno by rememberSaveable(draftKey) { mutableStateOf("") }
    var najemceKontakt by rememberSaveable(draftKey) { mutableStateOf("") }
    var najemci by remember(draftKey) { mutableStateOf<List<NajemceZaznam>>(emptyList()) }
    var fotografieSlots by remember(draftKey) {
        mutableStateOf(
            viewModel.getKojePhotoDraft(draftKey) ?: List(MAX_KOJE_PHOTOS) { null }
        )
    }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var isAutoSavingPhoto by remember { mutableStateOf(false) }
    var photoStatusMessage by remember { mutableStateOf<String?>(null) }
    var photoErrorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var saveErrorMessage by remember { mutableStateOf<String?>(null) }
    var mapaXText by rememberSaveable(draftKey) { mutableStateOf("") }
    var mapaYText by rememberSaveable(draftKey) { mutableStateOf("") }
    var mapaSirkaText by rememberSaveable(draftKey) { mutableStateOf("400") }
    var mapaVyskaText by rememberSaveable(draftKey) { mutableStateOf("200") }

    var isLoaded by rememberSaveable(draftKey) { mutableStateOf(false) }
    var isNajemciHydrated by remember(draftKey) { mutableStateOf(false) }

    fun updateFotografieSlots(newSlots: List<String?>) {
        val normalized = List(MAX_KOJE_PHOTOS) { idx -> newSlots.getOrNull(idx) }
        fotografieSlots = normalized
        viewModel.setKojePhotoDraft(draftKey, normalized)
    }

    LaunchedEffect(koje, allKojeList) {
        val loadedKoje = koje
        if (!isNew && loadedKoje != null) {
            if (!isLoaded) {
                znaceni = loadedKoje.znaceni
                preservedKod = loadedKoje.kod.ifBlank { nextSystemNumber(allKojeList) }
                preservedSkladId = loadedKoje.skladId.ifBlank { DEFAULT_SKLAD_ID }
                typ = normalizeKojeTypeCode(loadedKoje.typ)
                popis = loadedKoje.popis
                stav = loadedKoje.stav
                najemceJmeno = loadedKoje.najemceJmeno ?: ""
                najemceKontakt = loadedKoje.najemceKontakt ?: ""
                mapaXText = loadedKoje.mapaX?.toString() ?: ""
                mapaYText = loadedKoje.mapaY?.toString() ?: ""
                mapaSirkaText = (loadedKoje.mapaSirka ?: defaultMapaSirka(loadedKoje.typ)).toString()
                mapaVyskaText = (loadedKoje.mapaVyska ?: defaultMapaVyska(loadedKoje.typ)).toString()
                isLoaded = true
            }
            if (!isNajemciHydrated) {
                najemci = sortNajemciWithActiveFirst(loadedKoje.najemci)
                isNajemciHydrated = true
            }
            val existingDraft = viewModel.getKojePhotoDraft(draftKey)
            if (existingDraft == null) {
                val initialPhotos = if (loadedKoje.fotografie.isNotEmpty()) {
                    loadedKoje.fotografie.take(MAX_KOJE_PHOTOS)
                } else {
                    listOfNotNull(loadedKoje.obrazekUri?.takeIf { uri -> uri.isNotBlank() })
                }
                val padded = List(MAX_KOJE_PHOTOS) { idx -> initialPhotos.getOrNull(idx) }
                fotografieSlots = padded
                viewModel.setKojePhotoDraft(draftKey, padded)
            } else {
                fotografieSlots = existingDraft
            }
        } else if (isNew && !isLoaded) {
            preservedKod = nextSystemNumber(allKojeList)
            preservedSkladId = DEFAULT_SKLAD_ID
            isLoaded = true
        } else if (isNew && preservedKod.isBlank()) {
            preservedKod = nextSystemNumber(allKojeList)
        }
    }

    val sortedZakaznici = remember(rezervaceList) {
        rezervaceList.sortedBy { it.jmeno.lowercase(Locale.getDefault()) }
    }

    val tenantCheck = remember(najemci, najemceJmeno, stav) {
        verifyActiveTenant(najemci, najemceJmeno, stav)
    }

    var showZakaznikDialog by remember { mutableStateOf(false) }
    var zakaznikSearchQuery by remember { mutableStateOf("") }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var includeLetterheadBg by remember { mutableStateOf(true) }
    var attachVopToContract by remember { mutableStateOf(false) }

    // Nájemce add/edit dialog state
    var showNajemceDialog by remember { mutableStateOf(false) }
    var editingNajemceIndex by remember { mutableStateOf<Int?>(null) }
    var dNazev by remember { mutableStateOf("") }
    var dPredano by remember { mutableStateOf("") }
    var dVraceno by remember { mutableStateOf("") }
    var dKontejner by remember { mutableStateOf("") }
    var dZakazka by remember { mutableStateOf("") }
    var dSelectedKontakt by remember { mutableStateOf("") }
    var dCustomerDropdownExpanded by remember { mutableStateOf(false) }
    var dCustomerFilter by remember { mutableStateOf("") }

    // Photo picker, camera & editor state
    var activePhotoSlot by rememberSaveable { mutableIntStateOf(0) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var photoSourceDialogSlot by remember { mutableStateOf<Int?>(null) }
    var editingPhotoSlot by remember { mutableStateOf<Int?>(null) }
    var showDeleteKojeDialog by remember { mutableStateOf(false) }
    var pendingDeleteNajemceIndex by remember { mutableStateOf<Int?>(null) }
    var pendingDeletePhotoSlot by remember { mutableStateOf<Int?>(null) }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val dateFormatter = remember { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()) }
    val todayFormatted = remember { dateFormatter.format(Date()) }

    fun formatMillisOrEmpty(millis: Long?): String {
        return if (millis != null && millis > 0L) dateFormatter.format(Date(millis)) else ""
    }

    fun applyCustomerToNajemceFields(zakaznik: Rezervace) {
        dNazev = zakaznik.jmeno
        dPredano = formatMillisOrEmpty(zakaznik.datumZahajeni).ifBlank { todayFormatted }
        dVraceno = formatMillisOrEmpty(zakaznik.ukonceniPronajmu)
        dSelectedKontakt = zakaznik.telefon.ifBlank { zakaznik.email }
        val resolvedZak = com.example.data.resolveZakazkaForNajemce(
            zaznam = NajemceZaznam(
                nazev = zakaznik.jmeno,
                predano = dPredano,
                vraceno = dVraceno,
                kontejner = dKontejner
            ),
            kojeId = kojeId,
            kojeZnaceni = znaceni,
            zakazky = zakazkyList
        )
        if (resolvedZak.isNotBlank()) {
            dZakazka = resolvedZak
        }
    }

    fun openAddNajemceDialog() {
        editingNajemceIndex = null
        dNazev = ""
        dPredano = todayFormatted
        dVraceno = ""
        dZakazka = ""
        dSelectedKontakt = ""
        dCustomerFilter = ""
        dCustomerDropdownExpanded = false
        dKontejner = najemci.firstOrNull { it.kontejner.isNotBlank() }?.kontejner
            ?: if (znaceni.isNotBlank()) "Skladový $znaceni" else ""
        showNajemceDialog = true
    }

    fun openEditNajemceDialog(index: Int) {
        val entry = najemci.getOrNull(index) ?: return
        editingNajemceIndex = index
        dNazev = entry.nazev
        dPredano = entry.predano
        dVraceno = entry.vraceno
        dKontejner = entry.kontejner
        dZakazka = com.example.data.resolveZakazkaForNajemce(
            zaznam = entry,
            kojeId = kojeId,
            kojeZnaceni = znaceni,
            zakazky = zakazkyList
        )
        dSelectedKontakt = ""
        dCustomerFilter = ""
        dCustomerDropdownExpanded = false
        showNajemceDialog = true
    }

    fun sortAndVerifyActiveTenant() {
        val sorted = sortNajemciWithActiveFirst(najemci)
        najemci = sorted
        val check = verifyActiveTenant(sorted, najemceJmeno, stav)
        if (check.activeTenant != null) {
            najemceJmeno = check.activeTenant.nazev
            stav = "Obsazeno"
            if (najemceKontakt.isBlank()) {
                val matched = sortedZakaznici.firstOrNull {
                    it.jmeno.trim().equals(check.activeTenant.nazev.trim(), ignoreCase = true)
                }
                if (matched != null) {
                    najemceKontakt = matched.telefon.ifBlank { matched.email }
                }
            }
            Toast.makeText(
                context,
                "Ověřeno: Aktuální nájemce je ${check.activeTenant.nazev} (nahoře)",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            if (stav == "Obsazeno") {
                stav = "Volná"
                najemceJmeno = ""
                najemceKontakt = ""
            }
            Toast.makeText(context, "Ověřeno: Kóje nemá aktivního nájemce", Toast.LENGTH_SHORT).show()
        }
    }

    fun persistExistingKojePhotos(updatedSlots: List<String?>, successLabel: String) {
        updateFotografieSlots(updatedSlots)
        photoErrorMessage = null
        saveErrorMessage = null
        if (isNew || kojeId.isNullOrBlank()) {
            photoStatusMessage = "$successLabel — pro dokončení uložte novou kóji"
            return
        }
        val compactPhotos = updatedSlots
            .mapNotNull { it?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .take(MAX_KOJE_PHOTOS)
        isAutoSavingPhoto = true
        photoStatusMessage = "Ukládám fotografie do Firebase..."
        viewModel.saveKojePhotos(
            kojeId = kojeId,
            znaceni = znaceni.ifBlank { koje?.znaceni ?: "" },
            fotografie = compactPhotos,
            fallbackKoje = koje
        ) { ok, syncedNow, err ->
            isAutoSavingPhoto = false
            if (ok) {
                photoErrorMessage = null
                photoStatusMessage = if (syncedNow) {
                    "$successLabel a uloženo do Firebase ✓"
                } else {
                    "$successLabel (uloženo lokálně, odešle se po obnovení signálu)"
                }
                Toast.makeText(
                    context,
                    if (syncedNow) "$successLabel a uloženo do Firebase" else "$successLabel (čeká na signál)",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                val msg = err?.takeIf { it.isNotBlank() } ?: "Nepodařilo se uložit fotografii do Firebase Firestore"
                photoStatusMessage = null
                photoErrorMessage = msg
                saveErrorMessage = msg
                Toast.makeText(context, "Chyba uložení fotografie: $msg", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun handleCapturedOrPickedPhotoUri(
        uri: Uri,
        targetSlot: Int,
        fromCamera: Boolean,
        fallbackFilePath: String? = null
    ) {
        isProcessingPhoto = true
        photoErrorMessage = null
        saveErrorMessage = null
        photoStatusMessage = if (fromCamera) "Zpracovávám vyfocený snímek..." else "Zpracovávám fotografii z galerie..."
        viewModel.decodeAndCompressKojePhoto(
            context = context,
            uri = uri,
            fallbackFilePath = fallbackFilePath
        ) { dataUri ->
            isProcessingPhoto = false
            if (fromCamera) {
                val fileToDelete = fallbackFilePath ?: pendingCameraFilePath
                fileToDelete?.let { path ->
                    runCatching { File(path).delete() }
                }
                pendingCameraFilePath = null
                pendingCameraUriString = null
            }
            if (dataUri != null) {
                // Preserve existing saved photos even if Android recreated the process while Camera was open
                val baseSlots = viewModel.getKojePhotoDraft(draftKey) ?: run {
                    val saved = koje?.fotografie?.take(MAX_KOJE_PHOTOS)
                        ?: listOfNotNull(koje?.obrazekUri?.takeIf { it.isNotBlank() })
                    List(MAX_KOJE_PHOTOS) { idx -> saved.getOrNull(idx) }
                }
                val updated = baseSlots.toMutableList().apply { set(targetSlot, dataUri) }
                persistExistingKojePhotos(
                    updatedSlots = updated,
                    successLabel = "Foto ${targetSlot + 1} ${if (fromCamera) "vyfoceno" else "načteno"}"
                )
                if (targetSlot == 0 && znaceni.isBlank() && popis.isBlank() && viewModel.hasGeminiApiKey()) {
                    viewModel.parseImageToKojePopis(context, uri) { extractedNumber, parsedPopis ->
                        if (extractedNumber.isNotEmpty() && znaceni.isBlank()) {
                            znaceni = extractedNumber
                        }
                        if (parsedPopis.isNotEmpty() && popis.isBlank()) {
                            popis = parsedPopis
                        }
                    }
                }
            } else {
                photoStatusMessage = null
                photoErrorMessage = "Nepodařilo se načíst ani zkomprimovat vybranou fotografii. Zkuste prosím jiný snímek."
                Toast.makeText(context, "Nepodařilo se načíst ani zkomprimovat fotografii", Toast.LENGTH_LONG).show()
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val targetSlot = activePhotoSlot.coerceIn(0, MAX_KOJE_PHOTOS - 1)
            handleCapturedOrPickedPhotoUri(uri, targetSlot, fromCamera = false)
        }
    }

    val fallbackGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val targetSlot = activePhotoSlot.coerceIn(0, MAX_KOJE_PHOTOS - 1)
            handleCapturedOrPickedPhotoUri(uri, targetSlot, fromCamera = false)
        }
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = TakePictureWithGrantsContract()
    ) { success ->
        val filePath = pendingCameraFilePath
        val capturedFile = filePath?.let { File(it) }
        val fileHasContent = capturedFile != null && capturedFile.exists() && capturedFile.length() > 1024L
        val capturedUri = pendingCameraUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: capturedFile?.let { Uri.fromFile(it) }
        if ((success || fileHasContent) && capturedUri != null) {
            val targetSlot = activePhotoSlot.coerceIn(0, MAX_KOJE_PHOTOS - 1)
            handleCapturedOrPickedPhotoUri(
                uri = capturedUri,
                targetSlot = targetSlot,
                fromCamera = true,
                fallbackFilePath = filePath
            )
        } else {
            filePath?.let { path ->
                runCatching { File(path).delete() }
            }
            pendingCameraFilePath = null
            pendingCameraUriString = null
        }
    }

    fun launchPhotoPicker(slotIndex: Int) {
        activePhotoSlot = slotIndex.coerceIn(0, MAX_KOJE_PHOTOS - 1)
        try {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (_: Throwable) {
            try {
                fallbackGalleryLauncher.launch("image/*")
            } catch (_: Throwable) {
                photoErrorMessage = "Galerii obrázků se nepodařilo otevřít."
                Toast.makeText(context, "Galerii obrázků se nepodařilo otevřít", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun launchCameraCapture(slotIndex: Int) {
        val targetSlot = slotIndex.coerceIn(0, MAX_KOJE_PHOTOS - 1)
        activePhotoSlot = targetSlot
        try {
            pendingCameraFilePath?.let { oldPath ->
                runCatching { File(oldPath).delete() }
            }
            val camDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val photoFile = File.createTempFile("koje_cam_${targetSlot + 1}_", ".jpg", camDir)
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingCameraFilePath = photoFile.absolutePath
            pendingCameraUriString = contentUri.toString()
            cameraCaptureLauncher.launch(contentUri)
        } catch (e: Exception) {
            pendingCameraFilePath = null
            pendingCameraUriString = null
            photoErrorMessage = "Fotoaparát se nepodařilo spustit: ${e.localizedMessage ?: "není dostupný"}"
            Toast.makeText(
                context,
                "Fotoaparát není na tomto zařízení dostupný",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun nextAvailablePhotoSlot(): Int {
        val firstEmpty = fotografieSlots.indexOfFirst { it.isNullOrBlank() }
        return if (firstEmpty >= 0) firstEmpty else 0
    }

    fun navigateBackAndClearDraft() {
        viewModel.clearKojePhotoDraft(draftKey)
        onNavigateBack()
    }

    BackHandler(
        enabled = !isSaving &&
            editingPhotoSlot == null &&
            photoSourceDialogSlot == null &&
            !showNajemceDialog &&
            !showZakaznikDialog &&
            !showSignatureDialog
    ) {
        navigateBackAndClearDraft()
    }

    fun saveKojeAction() {
        if (isSaving) return
        if (isProcessingPhoto || isAutoSavingPhoto) {
            Toast.makeText(context, "Počkejte prosím, fotografie se ještě zpracovává nebo ukládá...", Toast.LENGTH_SHORT).show()
            return
        }
        val sortedNajemci = sortNajemciWithActiveFirst(najemci)
        val finalCheck = verifyActiveTenant(sortedNajemci, najemceJmeno, stav)
        val activeTenantFromList = finalCheck.activeTenant

        val resolvedStav = if (activeTenantFromList != null && stav == "Volná") "Obsazeno" else stav
        val resolvedNajemceJmeno = when {
            activeTenantFromList != null -> activeTenantFromList.nazev.trim()
            najemceJmeno.trim().isNotEmpty() && resolvedStav == "Obsazeno" -> najemceJmeno.trim()
            else -> null
        }

        val compactPhotos = fotografieSlots.mapNotNull { it?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .take(MAX_KOJE_PHOTOS)
        val primaryPhoto = compactPhotos.firstOrNull()

        val parsedMapaX = mapaXText.trim().toIntOrNull()?.coerceIn(0, 20000)
        val parsedMapaY = mapaYText.trim().toIntOrNull()?.coerceIn(0, 20000)
        val parsedMapaSirka = (mapaSirkaText.trim().toIntOrNull() ?: defaultMapaSirka(typ)).coerceIn(50, 5000)
        val parsedMapaVyska = (mapaVyskaText.trim().toIntOrNull() ?: defaultMapaVyska(typ)).coerceIn(50, 5000)

        val finalSysCode = preservedKod.trim().ifBlank { nextSystemNumber(allKojeList) }
        val generatedId = if (isNew) "koje_$finalSysCode" else (kojeId ?: "koje_${System.currentTimeMillis()}")
        val item = Koje(
            id = generatedId,
            znaceni = znaceni.trim().ifEmpty { "Kóje" },
            kod = finalSysCode,
            typ = normalizeKojeTypeCode(typ),
            skladId = preservedSkladId.trim().ifBlank { DEFAULT_SKLAD_ID },
            popis = popis.trim(),
            stav = resolvedStav,
            obsazeno = resolvedStav == "Obsazeno",
            najemceJmeno = if (resolvedStav == "Obsazeno" || activeTenantFromList != null) resolvedNajemceJmeno else null,
            najemceKontakt = if (resolvedStav == "Obsazeno" || activeTenantFromList != null) najemceKontakt.trim().takeIf { it.isNotEmpty() } else null,
            najemci = sortedNajemci,
            fotografie = compactPhotos,
            obrazekUri = primaryPhoto,
            mapaX = parsedMapaX,
            mapaY = parsedMapaY,
            mapaSirka = parsedMapaSirka,
            mapaVyska = parsedMapaVyska
        )

        isSaving = true
        saveErrorMessage = null
        val onSaveComplete: (Boolean, String?) -> Unit = { ok, err ->
            isSaving = false
            if (ok) {
                viewModel.clearKojePhotoDraft(draftKey)
                Toast.makeText(
                    context,
                    if (isNew) "Nová kóje vytvořena a uložena" else "Kóje i fotografie uloženy do Firebase",
                    Toast.LENGTH_SHORT
                ).show()
                onNavigateBack()
            } else {
                val msg = err?.takeIf { it.isNotBlank() } ?: "Nepodařilo se uložit do Firebase Firestore"
                saveErrorMessage = msg
                Toast.makeText(context, "Chyba uložení: $msg", Toast.LENGTH_LONG).show()
            }
        }

        if (isNew) {
            viewModel.insertKoje(item, onSaveComplete)
        } else {
            viewModel.updateKoje(item, onSaveComplete)
        }
    }

    // Photo Source Chooser Dialog (Camera vs Gallery)
    val chooserSlot = photoSourceDialogSlot
    if (chooserSlot != null) {
        val slotAlreadyHasPhoto = !fotografieSlots.getOrNull(chooserSlot).isNullOrBlank()
        AlertDialog(
            onDismissRequest = { photoSourceDialogSlot = null },
            title = {
                Text(
                    if (slotAlreadyHasPhoto) "Nahradit Foto ${chooserSlot + 1}"
                    else "Přidat Foto ${chooserSlot + 1}"
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Vyberte, zda chcete kóji vyfotit přímo fotoaparátem mobilu nebo vybrat obrázek z galerie.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            photoSourceDialogSlot = null
                            launchCameraCapture(chooserSlot)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("photo_source_camera_button")
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Vyfotit fotoaparátem")
                    }
                    OutlinedButton(
                        onClick = {
                            photoSourceDialogSlot = null
                            launchPhotoPicker(chooserSlot)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("photo_source_gallery_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Vybrat z galerie")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { photoSourceDialogSlot = null }) {
                    Text("Zrušit")
                }
            }
        )
    }

    // Photo Editor Dialog (Crop, Zoom, Rotate)
    val slotToEdit = editingPhotoSlot
    val photoSourceToEdit = slotToEdit?.let { fotografieSlots.getOrNull(it) }
    if (slotToEdit != null && !photoSourceToEdit.isNullOrBlank()) {
        ImageEditorDialog(
            imageSource = photoSourceToEdit,
            title = "Upravit Foto ${slotToEdit + 1}",
            onDismiss = { editingPhotoSlot = null },
            onSave = { editedDataUri ->
                editingPhotoSlot = null
                if (editedDataUri.startsWith("data:image", ignoreCase = true) && editedDataUri.length > 64) {
                    val updated = fotografieSlots.toMutableList().apply { set(slotToEdit, editedDataUri) }
                    persistExistingKojePhotos(
                        updatedSlots = updated,
                        successLabel = "Foto ${slotToEdit + 1} upraveno"
                    )
                } else {
                    photoErrorMessage = "Nepodařilo se uložit upravený ořez fotografie."
                }
            }
        )
    }

    // Add/Edit Nájemce Dialog (loads from Zákazníci)
    if (showNajemceDialog) {
        val filteredDialogCustomers = remember(sortedZakaznici, dCustomerFilter) {
            val q = dCustomerFilter.trim().lowercase(Locale.getDefault())
            if (q.isEmpty()) sortedZakaznici
            else sortedZakaznici.filter {
                it.jmeno.lowercase(Locale.getDefault()).contains(q) ||
                    it.telefon.lowercase(Locale.getDefault()).contains(q) ||
                    it.email.lowercase(Locale.getDefault()).contains(q)
            }
        }
        AlertDialog(
            onDismissRequest = { showNajemceDialog = false },
            title = { Text(if (editingNajemceIndex == null) "Přidat nájemce" else "Upravit nájemce") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Picker from Zákazníci
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Vybrat ze seznamu Zákazníci (${sortedZakaznici.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TextButton(
                                    onClick = { dCustomerDropdownExpanded = !dCustomerDropdownExpanded },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("najemce_pick_customer_toggle")
                                ) {
                                    Text(if (dCustomerDropdownExpanded) "Skrýt" else "Zobrazit")
                                }
                            }
                            if (dCustomerDropdownExpanded || (editingNajemceIndex == null && sortedZakaznici.isNotEmpty() && dNazev.isBlank())) {
                                if (sortedZakaznici.isEmpty()) {
                                    Text(
                                        text = "Seznam Zákazníci je zatím prázdný.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    CompactSearchBar(
                                        query = dCustomerFilter,
                                        onQueryChange = { dCustomerFilter = it },
                                        testTag = "koje_najemce_customer_search"
                                    )
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 160.dp)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        filteredDialogCustomers.forEach { zakaznik ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        applyCustomerToNajemceFields(zakaznik)
                                                        dCustomerDropdownExpanded = false
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = zakaznik.jmeno.ifBlank { "(bez jména)" },
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        val sub = listOf(zakaznik.telefon, zakaznik.email)
                                                            .filter { it.isNotBlank() }
                                                            .joinToString(" • ")
                                                        if (sub.isNotBlank()) {
                                                            Text(
                                                                text = sub,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    if (zakaznik.stav.isNotBlank()) {
                                                        Text(
                                                            text = zakaznik.stav,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = dNazev,
                        onValueChange = { dNazev = it },
                        label = { Text("Název *") },
                        placeholder = { Text("např. Novák Jan") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("najemce_nazev_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dPredano,
                        onValueChange = { dPredano = it },
                        label = { Text("Předáno") },
                        placeholder = { Text("např. 23.05.2023") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("najemce_predano_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dVraceno,
                        onValueChange = { dVraceno = it },
                        label = { Text("Vráceno (prázdné = aktivní)") },
                        placeholder = { Text("např. 16.04.2023") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("najemce_vraceno_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dKontejner,
                        onValueChange = { dKontejner = it },
                        label = { Text("Kontejner") },
                        placeholder = { Text("např. Skladový S 17003") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("najemce_kontejner_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dZakazka,
                        onValueChange = { dZakazka = it },
                        label = { Text("Zakázka") },
                        placeholder = { Text("např. 2026001") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("najemce_zakazka_input"),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanedNazev = dNazev.trim()
                        if (cleanedNazev.isEmpty()) {
                            Toast.makeText(context, "Zadejte název nájemce", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val updatedEntry = NajemceZaznam(
                            nazev = cleanedNazev,
                            predano = dPredano.trim(),
                            vraceno = dVraceno.trim(),
                            kontejner = dKontejner.trim(),
                            zakazka = dZakazka.trim()
                        )
                        val idx = editingNajemceIndex
                        val rawUpdated = if (idx != null && idx in najemci.indices) {
                            najemci.toMutableList().apply { set(idx, updatedEntry) }
                        } else {
                            najemci + updatedEntry
                        }
                        najemci = sortNajemciWithActiveFirst(rawUpdated)
                        val checkAfter = verifyActiveTenant(najemci, najemceJmeno, stav)
                        if (checkAfter.activeTenant != null) {
                            najemceJmeno = checkAfter.activeTenant.nazev
                            if (dSelectedKontakt.isNotBlank() && checkAfter.activeTenant.nazev == cleanedNazev) {
                                najemceKontakt = dSelectedKontakt
                            }
                            if (stav == "Volná") {
                                stav = "Obsazeno"
                            }
                        }
                        showNajemceDialog = false
                    },
                    modifier = Modifier.testTag("najemce_confirm_button")
                ) {
                    Text(if (editingNajemceIndex == null) "Přidat" else "Uložit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNajemceDialog = false }) {
                    Text("Zrušit")
                }
            }
        )
    }

    // All-Zákazníci Quick Assign Dialog
    if (showZakaznikDialog) {
        val filteredZakaznici = remember(sortedZakaznici, zakaznikSearchQuery) {
            val q = zakaznikSearchQuery.trim().lowercase(Locale.getDefault())
            if (q.isEmpty()) sortedZakaznici
            else sortedZakaznici.filter {
                it.jmeno.lowercase(Locale.getDefault()).contains(q) ||
                    it.telefon.lowercase(Locale.getDefault()).contains(q) ||
                    it.email.lowercase(Locale.getDefault()).contains(q)
            }
        }
        AlertDialog(
            onDismissRequest = { showZakaznikDialog = false },
            title = { Text("Vybrat zákazníka ze seznamu Zákazníci") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactSearchBar(
                        query = zakaznikSearchQuery,
                        onQueryChange = { zakaznikSearchQuery = it },
                        testTag = "koje_quick_assign_search"
                    )
                    if (filteredZakaznici.isEmpty()) {
                        Text(
                            "Žádný zákazník v seznamu Zákazníci neodpovídá filtru.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                            items(filteredZakaznici, key = { it.id.ifBlank { it.jmeno + it.telefon } }) { zakaznik ->
                                ListItem(
                                    headlineContent = {
                                        Text(
                                            zakaznik.jmeno.ifBlank { "(bez jména)" },
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    supportingContent = {
                                        val details = listOf(zakaznik.telefon, zakaznik.email, zakaznik.stav)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • ")
                                        Text(details.ifBlank { "Bez kontaktu" })
                                    },
                                    modifier = Modifier.clickable {
                                        najemceJmeno = zakaznik.jmeno
                                        najemceKontakt = zakaznik.telefon.ifBlank { zakaznik.email }
                                        stav = "Obsazeno"
                                        val defaultKontejner = najemci.firstOrNull { it.kontejner.isNotBlank() }?.kontejner
                                            ?: if (znaceni.isNotBlank()) "Skladový $znaceni" else ""
                                        val predanoStr = formatMillisOrEmpty(zakaznik.datumZahajeni).ifBlank { todayFormatted }
                                        val vracenoStr = formatMillisOrEmpty(zakaznik.ukonceniPronajmu)
                                        val draftRow = NajemceZaznam(
                                            nazev = zakaznik.jmeno,
                                            predano = predanoStr,
                                            vraceno = vracenoStr,
                                            kontejner = defaultKontejner
                                        )
                                        val resolvedZak = com.example.data.resolveZakazkaForNajemce(
                                            zaznam = draftRow,
                                            kojeId = kojeId,
                                            kojeZnaceni = znaceni,
                                            zakazky = zakazkyList
                                        )
                                        najemci = sortNajemciWithActiveFirst(
                                            listOf(draftRow.copy(zakazka = resolvedZak)) + najemci
                                        )
                                        if (!com.example.data.isRealizovaneRezervaceStatus(zakaznik.stav)) {
                                            viewModel.updateRezervace(
                                                zakaznik.copy(stav = com.example.data.STAV_REZERVACE_REALIZOVANE)
                                            )
                                        }
                                        zakaznikSearchQuery = ""
                                        showZakaznikDialog = false
                                    }
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showZakaznikDialog = false }) {
                    Text("Zavřít")
                }
            }
        )
    }

    if (showSignatureDialog) {
        val podpisyPronajimatele by viewModel.podpisyPronajimatele.collectAsStateWithLifecycle()
        SignatureDialog(
            telefon = najemceKontakt,
            tenantName = najemceJmeno,
            contractSummary = "Kóje $znaceni ($typ)",
            landlordCatalog = podpisyPronajimatele,
            onSelectLandlordSigner = { viewModel.selectLandlordSigner(it) },
            onDismiss = { showSignatureDialog = false },
            onConfirm = { signatureBitmap, smsCode ->
                showSignatureDialog = false
                val activeSigner = podpisyPronajimatele.activeSigner()
                val signedAt = com.example.data.Zakazka.nowShortDateTimeString()
                val compactPhotos = fotografieSlots.mapNotNull { it?.takeIf { s -> s.isNotBlank() } }
                val tempKoje = Koje(
                    id = if (isNew) "koje_${System.currentTimeMillis()}" else (kojeId ?: ""),
                    znaceni = znaceni,
                    kod = preservedKod,
                    typ = typ,
                    popis = popis,
                    stav = stav,
                    skladId = preservedSkladId,
                    najemceJmeno = najemceJmeno,
                    najemceKontakt = najemceKontakt,
                    najemci = najemci,
                    fotografie = compactPhotos,
                    obrazekUri = compactPhotos.firstOrNull()
                )
                val matchedRez = rezervaceList.find {
                    it.jmeno.trim().equals(najemceJmeno.trim(), ignoreCase = true)
                }
                val cData = com.example.utils.RentalContractData.from(
                    koje = tempKoje,
                    rezervace = matchedRez,
                    overrideJmeno = najemceJmeno,
                    overrideTelefon = najemceKontakt,
                    smsCode = smsCode
                )
                viewModel.saveContractSnapshotFromData(
                    data = cData,
                    koje = tempKoje,
                    rezervace = matchedRez,
                    includeLetterhead = includeLetterheadBg,
                    attachVop = attachVopToContract,
                    signatureBitmap = signatureBitmap,
                    landlordSignatureBase64 = activeSigner?.podpisBase64,
                    landlordSignerName = activeSigner?.displayLabel,
                    souhlasVop = true,
                    podpisStav = "podepsano",
                    stav = "Podepsána"
                )
                com.example.utils.PdfGenerator.generateRentalContractPdf(
                    context = context,
                    data = cData,
                    signatureBitmap = signatureBitmap,
                    landlordSignatureBitmap = com.example.utils.PdfGenerator.base64ToBitmap(activeSigner?.podpisBase64),
                    landlordSignerName = activeSigner?.displayLabel.orEmpty(),
                    vopAccepted = true,
                    signedTimestamp = signedAt,
                    includeLetterhead = includeLetterheadBg,
                    attachVop = attachVopToContract,
                    contractTemplate = viewModel.contractTemplate.value,
                    vopTemplate = viewModel.vopTemplate.value
                )
            }
        )
    }

    if (showDeleteKojeDialog && koje != null) {
        TwoStepDeleteDialog(
            itemTitle = "kóji ${koje.znaceni.ifBlank { koje.kod }}",
            detailText = "Chcete trvale smazat kóji ${koje.znaceni} (${koje.typ}) včetně historie a fotek z Firebase Firestore?",
            onConfirmDelete = {
                showDeleteKojeDialog = false
                isSaving = true
                viewModel.deleteKoje(koje) { ok, err ->
                    isSaving = false
                    if (ok) {
                        viewModel.clearKojePhotoDraft(draftKey)
                        Toast.makeText(context, "Kóje smazána", Toast.LENGTH_SHORT).show()
                        onNavigateBack()
                    } else {
                        Toast.makeText(context, "Chyba smazání: ${err ?: "nepodařilo se"}", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = { showDeleteKojeDialog = false }
        )
    }

    pendingDeleteNajemceIndex?.let { delIdx ->
        val rowName = najemci.getOrNull(delIdx)?.nazev?.ifBlank { "záznam nájemce" } ?: "záznam nájemce"
        TwoStepDeleteDialog(
            itemTitle = "záznam „$rowName“",
            detailText = "Chcete odstranit záznam nájemce „$rowName“ z historie kóje?",
            onConfirmDelete = {
                if (delIdx in najemci.indices) {
                    najemci = najemci.toMutableList().apply { removeAt(delIdx) }
                }
                pendingDeleteNajemceIndex = null
            },
            onDismiss = { pendingDeleteNajemceIndex = null }
        )
    }

    pendingDeletePhotoSlot?.let { slotIdx ->
        TwoStepDeleteDialog(
            itemTitle = "fotografii #${slotIdx + 1}",
            detailText = "Chcete odstranit fotografii #${slotIdx + 1} z kóje ${znaceni.ifBlank { preservedKod }}?",
            onConfirmDelete = {
                val updated = fotografieSlots.toMutableList().apply { set(slotIdx, null) }
                pendingDeletePhotoSlot = null
                persistExistingKojePhotos(
                    updatedSlots = updated,
                    successLabel = "Foto ${slotIdx + 1} odstraněno"
                )
            },
            onDismiss = { pendingDeletePhotoSlot = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "Nová Kóje" else "Detail Kóje $znaceni") },
                navigationIcon = {
                    IconButton(onClick = { if (!isSaving) navigateBackAndClearDraft() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                    }
                },
                actions = {
                    if (!isNew && koje != null) {
                        IconButton(
                            onClick = {
                                val matchedRez = najemceJmeno.trim().takeIf { it.isNotBlank() }?.let { tenant ->
                                    rezervaceList.firstOrNull { it.jmeno.trim().equals(tenant, ignoreCase = true) }
                                }
                                onNavigateToCreateZakazka(koje.id, matchedRez?.id)
                            },
                            modifier = Modifier.testTag("koje_create_zakazka_button")
                        ) {
                            Icon(Icons.Default.ReceiptLong, contentDescription = "Vytvořit zakázku")
                        }
                        IconButton(
                            onClick = { showDeleteKojeDialog = true },
                            enabled = !isSaving
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Smazat kóji")
                        }
                    }
                    IconButton(
                        onClick = { saveKojeAction() },
                        enabled = !isSaving && !isProcessingPhoto,
                        modifier = Modifier.testTag("koje_save_top_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Default.Save, contentDescription = "Uložit")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 4-Photo Gallery Section with Crop / Zoom / Rotate Editor
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Fotografie kóje (max 4)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Vyfoťte fotoaparátem mobilu nebo vyberte z galerie",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isLoading || isProcessingPhoto || isAutoSavingPhoto) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    }

                    if (!photoStatusMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isProcessingPhoto || isAutoSavingPhoto) Icons.Default.Sync else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = photoStatusMessage ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    if (!photoErrorMessage.isNullOrBlank() || !saveErrorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Error,
                                        contentDescription = "Chyba uložení fotografie",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = photoErrorMessage ?: saveErrorMessage ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                if (!isNew && !isAutoSavingPhoto && !isProcessingPhoto) {
                                    TextButton(
                                        onClick = {
                                            persistExistingKojePhotos(
                                                updatedSlots = fotografieSlots,
                                                successLabel = "Fotografie uloženy"
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("koje_photo_retry_save_button")
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Zkusit uložit znovu")
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val quickSlot = nextAvailablePhotoSlot()
                        Button(
                            onClick = { launchCameraCapture(quickSlot) },
                            enabled = !isLoading && !isProcessingPhoto && !isAutoSavingPhoto,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("koje_take_photo_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Vyfotit (${quickSlot + 1})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { launchPhotoPicker(quickSlot) },
                            enabled = !isLoading && !isProcessingPhoto && !isAutoSavingPhoto,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("koje_pick_gallery_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Galerie (${quickSlot + 1})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    // 2x2 Grid of 4 Photo Slots
                    for (row in 0 until 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            for (col in 0 until 2) {
                                val slotIdx = row * 2 + col
                                val photoData = fotografieSlots.getOrNull(slotIdx)
                                PhotoSlotCard(
                                    slotIndex = slotIdx,
                                    photoData = photoData,
                                    enabled = !isLoading && !isProcessingPhoto && !isAutoSavingPhoto,
                                    onTakePhoto = { launchCameraCapture(slotIdx) },
                                    onPickFromGallery = { launchPhotoPicker(slotIdx) },
                                    onChooseSource = { photoSourceDialogSlot = slotIdx },
                                    onEdit = { editingPhotoSlot = slotIdx },
                                    onDelete = {
                                        pendingDeletePhotoSlot = slotIdx
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Read-only system number badge (auto-assigned from 001)
            val displaySysNumber = preservedKod.ifBlank { nextSystemNumber(allKojeList) }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Tag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Systémové číslo: #$displaySysNumber",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        text = "Hlavní areál",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }

            OutlinedTextField(
                value = znaceni,
                onValueChange = { znaceni = it },
                label = { Text("Označení kóje (např. K001, A01)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("koje_znaceni_input"),
                singleLine = true
            )

            // Typ Dropdown (reduced strictly to Typ XS, Typ S, Typ M, Typ L, Typ L+, Typ XL)
            var typExpanded by remember { mutableStateOf(false) }
            Column {
                Text("Typ / Velikost Kóje", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = "Typ ${normalizeKojeTypeCode(typ)}",
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { typExpanded = true },
                        trailingIcon = {
                            IconButton(onClick = { typExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Vybrat typ")
                            }
                        }
                    )
                    DropdownMenu(
                        expanded = typExpanded,
                        onDismissRequest = { typExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        CANONICAL_KOJE_TYPES.forEach { typOption ->
                            DropdownMenuItem(
                                text = { Text("Typ $typOption") },
                                onClick = {
                                    typ = typOption
                                    typExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Column {
                Text("Stav kóje", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Volná", "Obsazeno", "Oprava").forEach { stavOption ->
                        FilterChip(
                            selected = stav == stavOption,
                            onClick = { stav = stavOption },
                            label = { Text(stavOption) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = popis,
                onValueChange = { popis = it },
                label = { Text("Popis kóje (např. Přízemí u vstupu, 4 m²)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4
            )

            // Nájemci Table Section (Název | Předáno | Vráceno | Kontejner) + Active Tenant Verification
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nájemci",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Načítáno ze seznamu Zákazníci • aktivní nájemce na konci",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { openAddNajemceDialog() },
                            modifier = Modifier.testTag("add_najemce_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Přidat")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Active-Tenant Verification Banner
                    val bannerBg = if (tenantCheck.isWarning) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    }
                    val bannerFg = if (tenantCheck.isWarning) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                    Surface(
                        color = bannerBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tenant_verification_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (tenantCheck.isWarning) Icons.Default.Warning else Icons.Default.VerifiedUser,
                                    contentDescription = if (tenantCheck.isWarning) "Upozornění ověření nájemce" else "Nájemce ověřen",
                                    tint = bannerFg,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = tenantCheck.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = bannerFg,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (tenantCheck.isWarning) {
                                FilledTonalButton(
                                    onClick = { sortAndVerifyActiveTenant() },
                                    modifier = Modifier.testTag("verify_fix_tenant_button"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Seřadit a ověřit")
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (najemci.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Zatím žádní zapsaní nájemci. Klepněte na \"Přidat\" a vyberte ze seznamu Zákazníci.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        val hScroll = rememberScrollState()
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.horizontalScroll(hScroll)) {
                                // Table Header
                                Row(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Název",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(170.dp)
                                    )
                                    Text(
                                        text = "Předáno",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(96.dp)
                                    )
                                    Text(
                                        text = "Vráceno",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(96.dp)
                                    )
                                    Text(
                                        text = "Kontejner",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(135.dp)
                                    )
                                    Text(
                                        text = "Zakázka",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(105.dp)
                                    )
                                    Spacer(modifier = Modifier.width(48.dp))
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                najemci.forEachIndexed { index, zaznam ->
                                    val isCurrentActiveRow = index == tenantCheck.activeIndex
                                    val resolvedZakazka = com.example.data.resolveZakazkaForNajemce(
                                        zaznam = zaznam,
                                        kojeId = kojeId,
                                        kojeZnaceni = znaceni,
                                        zakazky = zakazkyList
                                    )
                                    Row(
                                        modifier = Modifier
                                            .clickable { openEditNajemceDialog(index) }
                                            .background(
                                                if (isCurrentActiveRow) {
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                                } else if (zaznam.vraceno.isBlank()) {
                                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.18f)
                                                } else {
                                                    Color.Transparent
                                                }
                                            )
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.width(170.dp)) {
                                            Text(
                                                text = zaznam.nazev.ifBlank { "-" },
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isCurrentActiveRow) FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isCurrentActiveRow) {
                                                Text(
                                                    text = "Aktuální nájemce",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                        Text(
                                            text = zaznam.predano,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            modifier = Modifier.width(96.dp)
                                        )
                                        Text(
                                            text = zaznam.vraceno,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            modifier = Modifier.width(96.dp)
                                        )
                                        Text(
                                            text = zaznam.kontejner,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(135.dp)
                                        )
                                        Text(
                                            text = resolvedZakazka,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (resolvedZakazka.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (resolvedZakazka.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(105.dp)
                                        )
                                        IconButton(
                                            onClick = {
                                                pendingDeleteNajemceIndex = index
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Smazat záznam nájemce",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (index < najemci.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (stav == "Obsazeno") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Aktuální kontakt & smlouva",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )

                        Button(
                            onClick = { showZakaznikDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("assign_from_zakaznici_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                        ) {
                            Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Vybrat ze seznamu Zákazníci")
                        }

                        OutlinedTextField(
                            value = najemceJmeno,
                            onValueChange = { najemceJmeno = it },
                            label = { Text("Jméno aktivního nájemce") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = najemceKontakt,
                            onValueChange = { najemceKontakt = it },
                            label = { Text("Kontakt (Telefon / E-mail)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { includeLetterheadBg = !includeLetterheadBg }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Grafika hlavičkového papíru",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Vypněte při tisku na fyzický hlavičkový papír",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                                )
                            }
                            Switch(
                                checked = includeLetterheadBg,
                                onCheckedChange = { includeLetterheadBg = it },
                                modifier = Modifier.testTag("koje_contract_letterhead_switch")
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { attachVopToContract = !attachVopToContract }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Připojit VOP při odesílání (+9 stran)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Přiloží Všeobecné obchodní podmínky za smlouvu",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                                )
                            }
                            Switch(
                                checked = attachVopToContract,
                                onCheckedChange = { attachVopToContract = it },
                                modifier = Modifier.testTag("koje_contract_attach_vop_switch")
                            )
                        }

                        Button(
                            onClick = { showSignatureDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("koje_contract_sign_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text(if (attachVopToContract) "Podepsat a odeslat (+ VOP)" else "Vytvořit smlouvu a podepsat")
                        }

                        OutlinedButton(
                            onClick = {
                                val compactPhotos = fotografieSlots.mapNotNull { it?.takeIf { s -> s.isNotBlank() } }
                                val tempKoje = Koje(
                                    id = if (isNew) "koje_${System.currentTimeMillis()}" else (kojeId ?: ""),
                                    znaceni = znaceni,
                                    kod = preservedKod,
                                    typ = typ,
                                    popis = popis,
                                    stav = stav,
                                    skladId = preservedSkladId,
                                    najemceJmeno = najemceJmeno,
                                    najemceKontakt = najemceKontakt,
                                    najemci = najemci,
                                    fotografie = compactPhotos,
                                    obrazekUri = compactPhotos.firstOrNull()
                                )
                                val matchedRez = rezervaceList.find {
                                    it.jmeno.trim().equals(najemceJmeno.trim(), ignoreCase = true)
                                }
                                val cData = com.example.utils.RentalContractData.from(
                                    koje = tempKoje,
                                    rezervace = matchedRez,
                                    overrideJmeno = najemceJmeno,
                                    overrideTelefon = najemceKontakt
                                )
                                viewModel.saveContractSnapshotFromData(
                                    data = cData,
                                    koje = tempKoje,
                                    rezervace = matchedRez,
                                    includeLetterhead = includeLetterheadBg,
                                    attachVop = attachVopToContract,
                                    stav = "Odeslána"
                                )
                                com.example.utils.PdfGenerator.generateRentalContractPdf(
                                    context = context,
                                    data = cData,
                                    signatureBitmap = null,
                                    includeLetterhead = includeLetterheadBg,
                                    attachVop = attachVopToContract,
                                    contractTemplate = viewModel.contractTemplate.value,
                                    vopTemplate = viewModel.vopTemplate.value
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("koje_contract_pdf_button")
                        ) {
                            Text(
                                if (attachVopToContract) "Nájemní smlouva + VOP (11 stran PDF)"
                                else "Nájemní smlouva PDF (2 strany k tisku)"
                            )
                        }
                    }
                }
            }

            // Mapa areálu Coordinates & Container Dimensions (placed at the very bottom of the card)
            Card(
                modifier = Modifier.fillMaxWidth(),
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
                                text = "Mapa areálu (měřítko osy $MAPA_GRID_STEP)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Souřadnice X, Y a rozměr kontejneru X × Y",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                val oldW = mapaSirkaText
                                mapaSirkaText = mapaVyskaText
                                mapaVyskaText = oldW
                            },
                            modifier = Modifier.testTag("koje_map_rotate_size_button")
                        ) {
                            Icon(Icons.Default.ScreenRotationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Otočit X↔Y")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = mapaXText,
                            onValueChange = { v -> mapaXText = v.filter { it.isDigit() } },
                            label = { Text("Souřadnice X") },
                            placeholder = { Text("např. 600") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("koje_mapa_x_input")
                        )
                        OutlinedTextField(
                            value = mapaYText,
                            onValueChange = { v -> mapaYText = v.filter { it.isDigit() } },
                            label = { Text("Souřadnice Y") },
                            placeholder = { Text("např. 1000") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("koje_mapa_y_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = mapaSirkaText,
                            onValueChange = { v -> mapaSirkaText = v.filter { it.isDigit() } },
                            label = { Text("Velikost X (šířka)") },
                            placeholder = { Text("400") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("koje_mapa_sirka_input")
                        )
                        OutlinedTextField(
                            value = mapaVyskaText,
                            onValueChange = { v -> mapaVyskaText = v.filter { it.isDigit() } },
                            label = { Text("Velikost Y (výška)") },
                            placeholder = { Text("200") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("koje_mapa_vyska_input")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "S 200×200" to (200 to 200),
                            "M 400×200" to (400 to 200),
                            "L 600×200" to (600 to 200),
                            "XL 200×600" to (200 to 600)
                        ).forEach { (label, dims) ->
                            FilterChip(
                                selected = mapaSirkaText == dims.first.toString() && mapaVyskaText == dims.second.toString(),
                                onClick = {
                                    mapaSirkaText = dims.first.toString()
                                    mapaVyskaText = dims.second.toString()
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            if (!saveErrorMessage.isNullOrBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Error,
                            contentDescription = "Chyba uložení",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "Nepodařilo se uložit: $saveErrorMessage",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            Button(
                onClick = { saveKojeAction() },
                enabled = !isSaving && !isProcessingPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("koje_save_button"),
                shape = RoundedCornerShape(10.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ukládám do Firebase...")
                } else {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Uložit kóji a synchronizovat")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PhotoSlotCard(
    slotIndex: Int,
    photoData: String?,
    enabled: Boolean,
    onTakePhoto: () -> Unit,
    onPickFromGallery: () -> Unit,
    onChooseSource: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasPhoto = !photoData.isNullOrBlank()
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
        border = BorderStroke(
            width = if (slotIndex == 0 && hasPhoto) 1.5.dp else 1.dp,
            color = if (slotIndex == 0 && hasPhoto) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (hasPhoto) 122.dp else 94.dp)
                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                    .clickable(enabled = enabled) {
                        if (hasPhoto) onEdit() else onChooseSource()
                    }
                    .testTag("koje_photo_slot_${slotIndex + 1}"),
                contentAlignment = Alignment.Center
            ) {
                if (hasPhoto) {
                    AppAsyncImage(
                        model = photoData,
                        contentDescription = "Fotografie kóje ${slotIndex + 1}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    // Slot badge
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = if (slotIndex == 0) "Foto 1 • Hlavní" else "Foto ${slotIndex + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(6.dp)
                    ) {
                        Icon(
                            Icons.Default.PhotoCamera,
                            contentDescription = "Foto ${slotIndex + 1}",
                            modifier = Modifier.size(26.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (slotIndex == 0) "Foto 1 (Hlavní)" else "Foto ${slotIndex + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (hasPhoto) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onEdit,
                        enabled = enabled,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("koje_photo_edit_${slotIndex + 1}")
                    ) {
                        Icon(
                            Icons.Default.CropRotate,
                            contentDescription = "Upravit foto ${slotIndex + 1} (ořez, zvětšení, otočení)",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onChooseSource,
                        enabled = enabled,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("koje_photo_replace_${slotIndex + 1}")
                    ) {
                        Icon(
                            Icons.Default.PhotoCamera,
                            contentDescription = "Nahradit foto ${slotIndex + 1} (fotoaparát nebo galerie)",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        enabled = enabled,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("koje_photo_delete_${slotIndex + 1}")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Smazat foto ${slotIndex + 1}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onTakePhoto,
                        enabled = enabled,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("koje_photo_camera_${slotIndex + 1}")
                    ) {
                        Icon(
                            Icons.Default.PhotoCamera,
                            contentDescription = "Vyfotit foto ${slotIndex + 1} fotoaparátem",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onPickFromGallery,
                        enabled = enabled,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("koje_photo_gallery_${slotIndex + 1}")
                    ) {
                        Icon(
                            Icons.Default.PhotoLibrary,
                            contentDescription = "Vybrat foto ${slotIndex + 1} z galerie",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
