package com.example.ui

import android.widget.Toast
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Koje
import com.example.data.NajemceZaznam
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KojeDetailScreen(
    kojeId: String?,
    viewModel: AppViewModel,
    onNavigateBack: () -> Unit
) {
    val isNew = (kojeId == null || kojeId == "-1" || kojeId == "new" || kojeId.isBlank())
    val koje by (if (!isNew) viewModel.getKojeById(kojeId!!) else kotlinx.coroutines.flow.flowOf(null))
        .collectAsStateWithLifecycle(initialValue = null)
    val rezervaceList by viewModel.vsechnyRezervace.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    var znaceni by remember { mutableStateOf("") }
    // Preserved silently for backward compatibility with existing Firestore records
    var preservedKod by remember { mutableStateOf("") }
    var preservedSkladId by remember { mutableStateOf("") }
    var typ by remember { mutableStateOf("M") }
    var popis by remember { mutableStateOf("") }
    var stav by remember { mutableStateOf("Volná") }
    var najemceJmeno by remember { mutableStateOf("") }
    var najemceKontakt by remember { mutableStateOf("") }
    var najemci by remember { mutableStateOf<List<NajemceZaznam>>(emptyList()) }
    var obrazekUri by remember { mutableStateOf<String?>(null) }

    var isLoaded by remember(kojeId) { mutableStateOf(false) }

    LaunchedEffect(koje) {
        if (!isLoaded && koje != null) {
            koje?.let {
                znaceni = it.znaceni
                preservedKod = it.kod
                preservedSkladId = it.skladId
                typ = it.typ.ifBlank { "M" }
                popis = it.popis
                stav = it.stav
                najemceJmeno = it.najemceJmeno ?: ""
                najemceKontakt = it.najemceKontakt ?: ""
                najemci = it.najemci
                obrazekUri = it.obrazekUri
            }
            isLoaded = true
        } else if (isNew && !isLoaded) {
            isLoaded = true
        }
    }

    var showZakaznikDialog by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showNajemceDialog by remember { mutableStateOf(false) }
    var editingNajemceIndex by remember { mutableStateOf<Int?>(null) }
    var dNazev by remember { mutableStateOf("") }
    var dPredano by remember { mutableStateOf("") }
    var dVraceno by remember { mutableStateOf("") }
    var dKontejner by remember { mutableStateOf("") }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val todayFormatted = remember {
        SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date())
    }

    fun openAddNajemceDialog() {
        editingNajemceIndex = null
        dNazev = ""
        dPredano = todayFormatted
        dVraceno = ""
        dKontejner = najemci.lastOrNull()?.kontejner?.takeIf { it.isNotBlank() }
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
        showNajemceDialog = true
    }

    val photoLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val dataUri = viewModel.processAndCompressImageToDataUri(context, uri)
                if (dataUri != null) {
                    obrazekUri = dataUri
                    Toast.makeText(context, "Fotografie načtena a připravena k synchronizaci", Toast.LENGTH_SHORT).show()
                    viewModel.parseImageToKojePopis(context, uri) { extractedNumber, parsedPopis ->
                        if (extractedNumber.isNotEmpty()) {
                            znaceni = extractedNumber
                        }
                        if (parsedPopis.isNotEmpty()) {
                            popis = parsedPopis
                        }
                    }
                } else {
                    Toast.makeText(context, "Nepodařilo se zpracovat obrázek", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun saveKojeAction() {
        val activeTenantFromList = najemci.lastOrNull { it.vraceno.isBlank() && it.nazev.isNotBlank() }
        val resolvedNajemceJmeno = when {
            najemceJmeno.trim().isNotEmpty() -> najemceJmeno.trim()
            activeTenantFromList != null -> activeTenantFromList.nazev.trim()
            else -> null
        }
        val generatedId = if (isNew) "koje_${System.currentTimeMillis()}" else (kojeId ?: "koje_${System.currentTimeMillis()}")
        val item = Koje(
            id = generatedId,
            znaceni = znaceni.trim().ifEmpty { "Kóje" },
            kod = preservedKod.trim(),
            typ = typ,
            skladId = preservedSkladId.trim(),
            popis = popis.trim(),
            stav = stav,
            obsazeno = stav == "Obsazeno",
            najemceJmeno = if (stav == "Obsazeno" || activeTenantFromList != null) resolvedNajemceJmeno else null,
            najemceKontakt = if (stav == "Obsazeno") najemceKontakt.trim().takeIf { it.isNotEmpty() } else null,
            najemci = najemci,
            obrazekUri = obrazekUri
        )

        if (isNew) {
            viewModel.insertKoje(item)
            Toast.makeText(context, "Nová kóje vytvořena a uložena", Toast.LENGTH_SHORT).show()
        } else {
            viewModel.updateKoje(item)
            Toast.makeText(context, "Kóje uložena a synchronizována", Toast.LENGTH_SHORT).show()
        }
        onNavigateBack()
    }

    if (showNajemceDialog) {
        AlertDialog(
            onDismissRequest = { showNajemceDialog = false },
            title = { Text(if (editingNajemceIndex == null) "Přidat nájemce" else "Upravit nájemce") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = dNazev,
                        onValueChange = { dNazev = it },
                        label = { Text("Název *") },
                        placeholder = { Text("např. Brady Martina") },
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
                            kontejner = dKontejner.trim()
                        )
                        val idx = editingNajemceIndex
                        najemci = if (idx != null && idx in najemci.indices) {
                            najemci.toMutableList().apply { set(idx, updatedEntry) }
                        } else {
                            najemci + updatedEntry
                        }
                        if (updatedEntry.vraceno.isBlank()) {
                            najemceJmeno = updatedEntry.nazev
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

    if (showZakaznikDialog) {
        val availableZakaznici = rezervaceList.filter { it.stav == "Nová" }
        AlertDialog(
            onDismissRequest = { showZakaznikDialog = false },
            title = { Text("Vybrat zákazníka") },
            text = {
                if (availableZakaznici.isEmpty()) {
                    Text("Nejsou k dispozici žádní noví zákazníci pro přiřazení.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                        items(availableZakaznici) { zakaznik ->
                            ListItem(
                                headlineContent = { Text(zakaznik.jmeno) },
                                supportingContent = { Text("${zakaznik.email}\n${zakaznik.telefon}") },
                                modifier = Modifier.clickable {
                                    najemceJmeno = zakaznik.jmeno
                                    najemceKontakt = zakaznik.telefon
                                    stav = "Obsazeno"
                                    val defaultKontejner = najemci.lastOrNull()?.kontejner?.takeIf { it.isNotBlank() }
                                        ?: if (znaceni.isNotBlank()) "Skladový $znaceni" else ""
                                    najemci = najemci + NajemceZaznam(
                                        nazev = zakaznik.jmeno,
                                        predano = todayFormatted,
                                        vraceno = "",
                                        kontejner = defaultKontejner
                                    )
                                    viewModel.updateRezervace(zakaznik.copy(stav = "Vyřízeno"))
                                    showZakaznikDialog = false
                                }
                            )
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
        SignatureDialog(
            telefon = najemceKontakt,
            onDismiss = { showSignatureDialog = false },
            onConfirm = { signatureBitmap, smsCode ->
                showSignatureDialog = false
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
                    obrazekUri = obrazekUri
                )
                com.example.utils.PdfGenerator.generateContractMap(
                    context = context,
                    koje = tempKoje,
                    jmeno = najemceJmeno,
                    telefon = najemceKontakt,
                    signatureBitmap = signatureBitmap,
                    smsCode = smsCode
                )
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "Nová Kóje" else "Detail Kóje $znaceni") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                    }
                },
                actions = {
                    if (!isNew && koje != null) {
                        IconButton(onClick = {
                            koje?.let { viewModel.deleteKoje(it) }
                            Toast.makeText(context, "Kóje smazána", Toast.LENGTH_SHORT).show()
                            onNavigateBack()
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Smazat kóji")
                        }
                    }
                    IconButton(
                        onClick = { saveKojeAction() },
                        modifier = Modifier.testTag("koje_save_top_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "Uložit")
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Photo Section
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(enabled = !isLoading) { photoLauncher.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    if (!obrazekUri.isNullOrBlank()) {
                        AppAsyncImage(
                            model = obrazekUri,
                            contentDescription = "Fotografie kóje",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Default.Image,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Klepnutím přidáte fotografii kóje",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Synchronizuje se živě s PC aplikací",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.4f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            if (!obrazekUri.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { obrazekUri = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Odstranit fotografii")
                    }
                }
            }

            OutlinedTextField(
                value = znaceni,
                onValueChange = { znaceni = it },
                label = { Text("Označení kóje (např. A01, S 17003)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("koje_znaceni_input"),
                singleLine = true
            )

            // Typ Dropdown
            var typExpanded by remember { mutableStateOf(false) }
            Column {
                Text("Typ / Velikost Kóje", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = "Typ $typ",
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
                        listOf("S", "M", "L", "XL").forEach { typOption ->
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
                Spacer(modifier = Modifier.height(6.dp))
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

            // Nájemci Table Section (Název | Předáno | Vráceno | Kontejner)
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
                                text = "Přehled a historie pronájmů kontejneru",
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

                    if (najemci.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Zatím žádní zapsaní nájemci. Klepněte na \"Přidat\" pro vložení záznamu.",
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
                                        modifier = Modifier.width(150.dp)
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
                                    Spacer(modifier = Modifier.width(48.dp))
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                najemci.forEachIndexed { index, zaznam ->
                                    Row(
                                        modifier = Modifier
                                            .clickable { openEditNajemceDialog(index) }
                                            .background(
                                                if (zaznam.vraceno.isBlank()) {
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.14f)
                                                } else {
                                                    Color.Transparent
                                                }
                                            )
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = zaznam.nazev.ifBlank { "-" },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (zaznam.vraceno.isBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(150.dp)
                                        )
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
                                        IconButton(
                                            onClick = {
                                                najemci = najemci.toMutableList().apply { removeAt(index) }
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
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                        ) {
                            Text("Přiřadit zákazníka z poptávek")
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
                            label = { Text("Kontakt (Telefon)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Button(
                            onClick = { showSignatureDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("Vytvořit smlouvu a podepsat")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = { saveKojeAction() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("koje_save_button"),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Uložit kóji a synchronizovat")
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
