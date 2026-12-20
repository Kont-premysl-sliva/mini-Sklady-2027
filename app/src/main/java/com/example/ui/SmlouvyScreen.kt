package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EditableContractTemplate
import com.example.data.EditableVopTemplate
import com.example.data.Koje
import com.example.data.Rezervace
import com.example.data.UlozenaSmlouva
import com.example.utils.PdfGenerator
import com.example.utils.RentalContractData
import com.example.utils.VopDocument

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmlouvyScreen(
    viewModel: AppViewModel,
    initialKojeId: String? = null,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val kojeList by viewModel.vsechnyKoje.collectAsStateWithLifecycle()
    val rezervaceList by viewModel.vsechnyRezervace.collectAsStateWithLifecycle()
    val contractTemplate by viewModel.contractTemplate.collectAsStateWithLifecycle()
    val vopTemplate by viewModel.vopTemplate.collectAsStateWithLifecycle()
    val savedContracts by viewModel.ulozeneSmlouvy.collectAsStateWithLifecycle()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var selectedKoje by remember { mutableStateOf<Koje?>(null) }
    var selectedRezervace by remember { mutableStateOf<Rezervace?>(null) }
    var loadedContractId by remember { mutableStateOf("") }
    var loadedContractCislo by remember { mutableStateOf("") }

    var includeLetterheadBg by remember { mutableStateOf(true) }
    var attachVop by remember { mutableStateOf(false) }

    // Editable inline fields populated from selected Koje/Rezervace or loaded saved contract
    var najemceJmeno by remember { mutableStateOf("") }
    var najemceAdresa by remember { mutableStateOf("") }
    var najemceIco by remember { mutableStateOf("") }
    var najemceTelefon by remember { mutableStateOf("") }
    var najemceEmail by remember { mutableStateOf("") }
    var cipCislo by remember { mutableStateOf("") }
    var cipPocetKs by remember { mutableStateOf("1") }
    var dobaNajmu by remember { mutableStateOf("–") }
    var cenaNajmu by remember { mutableStateOf("dle ceníku") }
    var kauce by remember { mutableStateOf("5.000,- Kč") }
    var poznamka by remember { mutableStateOf("") }

    var showKojePicker by remember { mutableStateOf(false) }
    var kojeSearch by remember { mutableStateOf("") }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var customerSearch by remember { mutableStateOf("") }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showContractTemplateEditor by remember { mutableStateOf(false) }
    var showVopTemplateEditor by remember { mutableStateOf(false) }
    var contractToDelete by remember { mutableStateOf<UlozenaSmlouva?>(null) }

    var vopSearch by remember { mutableStateOf("") }
    var savedSearch by remember { mutableStateOf("") }

    fun populateFieldsFromSelection(koje: Koje?, rez: Rezervace?) {
        val d = RentalContractData.from(koje = koje, rezervace = rez)
        najemceJmeno = d.najemceJmeno
        najemceAdresa = d.najemceAdresa
        najemceIco = d.najemceIco
        najemceTelefon = d.najemceTelefon
        najemceEmail = d.najemceEmail
        cipCislo = d.cipCislo
        cipPocetKs = d.cipPocetKs
        dobaNajmu = d.dobaNajmu
        cenaNajmu = d.cenaNajmu
        kauce = d.kauce
    }

    LaunchedEffect(kojeList, initialKojeId) {
        if (selectedKoje == null && kojeList.isNotEmpty()) {
            val picked = if (!initialKojeId.isNullOrBlank()) {
                kojeList.firstOrNull { it.id == initialKojeId }
            } else {
                null
            } ?: kojeList.firstOrNull { it.obsazeno || it.stav.equals("Obsazeno", ignoreCase = true) }
                ?: kojeList.firstOrNull()
            selectedKoje = picked
            val tenantName = picked?.najemceJmeno.orEmpty().trim()
            val matchedRez = if (tenantName.isNotEmpty()) {
                rezervaceList.firstOrNull { it.jmeno.trim().equals(tenantName, ignoreCase = true) }
            } else {
                null
            }
            selectedRezervace = matchedRez
            populateFieldsFromSelection(picked, matchedRez)
        }
    }

    val currentContractData = remember(
        selectedKoje, selectedRezervace, najemceJmeno, najemceAdresa, najemceIco,
        najemceTelefon, najemceEmail, cipCislo, cipPocetKs, dobaNajmu, cenaNajmu, kauce
    ) {
        val base = RentalContractData.from(koje = selectedKoje, rezervace = selectedRezervace)
        base.copy(
            najemceJmeno = najemceJmeno.trim(),
            najemceAdresa = najemceAdresa.trim(),
            najemceIco = najemceIco.trim(),
            najemceTelefon = najemceTelefon.trim(),
            najemceEmail = najemceEmail.trim(),
            cipCislo = cipCislo.trim(),
            cipPocetKs = cipPocetKs.trim().ifBlank { "1" },
            dobaNajmu = dobaNajmu.trim().ifBlank { "–" },
            cenaNajmu = cenaNajmu.trim().ifBlank { "dle ceníku" },
            kauce = kauce.trim().ifBlank { "5.000,- Kč" }
        )
    }

    // --- Dialogs ---
    if (showContractTemplateEditor) {
        ContractTemplateEditorDialog(
            initialTemplate = contractTemplate,
            onDismiss = { showContractTemplateEditor = false },
            onSave = { updated ->
                showContractTemplateEditor = false
                viewModel.saveContractTemplate(updated) { ok, err ->
                    Toast.makeText(
                        context,
                        if (ok) "Vzor smlouvy uložen a synchronizován" else "Chyba uložení vzoru: ${err ?: ""}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onResetDefault = {
                showContractTemplateEditor = false
                viewModel.resetContractTemplate { ok, err ->
                    Toast.makeText(
                        context,
                        if (ok) "Obnoven oficiální výchozí vzor smlouvy" else "Chyba: ${err ?: ""}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    if (showVopTemplateEditor) {
        VopTemplateEditorDialog(
            initialTemplate = vopTemplate,
            onDismiss = { showVopTemplateEditor = false },
            onSave = { updated ->
                showVopTemplateEditor = false
                viewModel.saveVopTemplate(updated) { ok, err ->
                    Toast.makeText(
                        context,
                        if (ok) "Upravené VOP uloženy a synchronizovány" else "Chyba uložení VOP: ${err ?: ""}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onResetDefault = {
                showVopTemplateEditor = false
                viewModel.resetVopTemplate { ok, err ->
                    Toast.makeText(
                        context,
                        if (ok) "Obnoveny oficiální výchozí VOP" else "Chyba: ${err ?: ""}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    contractToDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { contractToDelete = null },
            title = { Text("Smazat uloženou smlouvu?") },
            text = { Text("Opravdu chcete odstranit smlouvu ${item.cisloSmlouvy} (${item.najemceJmeno} • ${item.kojeOznaceni})?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val target = item
                        contractToDelete = null
                        viewModel.deleteUlozenaSmlouva(target) { ok, err ->
                            Toast.makeText(
                                context,
                                if (ok) "Smlouva smazána" else "Chyba mazání: ${err ?: ""}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) {
                    Text("Smazat")
                }
            },
            dismissButton = {
                TextButton(onClick = { contractToDelete = null }) { Text("Zrušit") }
            }
        )
    }

    if (showKojePicker) {
        val filtered = remember(kojeList, kojeSearch) {
            val q = kojeSearch.trim().lowercase()
            kojeList.filter {
                q.isBlank() ||
                    it.znaceni.lowercase().contains(q) ||
                    it.kod.lowercase().contains(q) ||
                    it.najemceJmeno.orEmpty().lowercase().contains(q)
            }.sortedWith(compareBy({ it.kod.toIntOrNull() ?: Int.MAX_VALUE }, { it.znaceni }))
        }
        AlertDialog(
            onDismissRequest = { showKojePicker = false },
            title = { Text("Vybrat kóji ke smlouvě") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = kojeSearch,
                        onValueChange = { kojeSearch = it },
                        label = { Text("Hledat kód, název nebo nájemce") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.id }) { k ->
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = if (k.kod.isNotBlank()) "#${k.kod} • ${k.znaceni}" else k.znaceni,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                supportingContent = {
                                    val tenant = k.najemceJmeno.orEmpty().ifBlank { "Volná" }
                                    Text("Typ ${k.typ} • $tenant")
                                },
                                modifier = Modifier.clickable {
                                    selectedKoje = k
                                    loadedContractId = ""
                                    loadedContractCislo = ""
                                    val tenantName = k.najemceJmeno.orEmpty().trim()
                                    val matched = if (tenantName.isNotEmpty()) {
                                        rezervaceList.firstOrNull { it.jmeno.trim().equals(tenantName, ignoreCase = true) }
                                    } else null
                                    if (matched != null) selectedRezervace = matched
                                    populateFieldsFromSelection(k, matched ?: selectedRezervace)
                                    showKojePicker = false
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showKojePicker = false }) { Text("Zavřít") }
            }
        )
    }

    if (showCustomerPicker) {
        val filtered = remember(rezervaceList, customerSearch) {
            val q = customerSearch.trim().lowercase()
            rezervaceList.filter {
                q.isBlank() ||
                    it.jmeno.lowercase().contains(q) ||
                    it.telefon.lowercase().contains(q) ||
                    it.email.lowercase().contains(q)
            }.sortedBy { it.jmeno.lowercase() }
        }
        AlertDialog(
            onDismissRequest = { showCustomerPicker = false },
            title = { Text("Vybrat zákazníka") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customerSearch,
                        onValueChange = { customerSearch = it },
                        label = { Text("Hledat jméno, telefon, e-mail") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.id }) { r ->
                            ListItem(
                                headlineContent = { Text(r.jmeno, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text("${r.telefon} • ${r.email.ifBlank { r.stav }}") },
                                modifier = Modifier.clickable {
                                    selectedRezervace = r
                                    loadedContractId = ""
                                    loadedContractCislo = ""
                                    populateFieldsFromSelection(selectedKoje, r)
                                    showCustomerPicker = false
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomerPicker = false }) { Text("Zavřít") }
            }
        )
    }

    if (showSignatureDialog) {
        SignatureDialog(
            telefon = currentContractData.najemceTelefon,
            onDismiss = { showSignatureDialog = false },
            onConfirm = { sigBitmap, smsCode ->
                showSignatureDialog = false
                val signedData = currentContractData.copy(smsCode = smsCode.trim())
                viewModel.saveContractSnapshotFromData(
                    data = signedData,
                    koje = selectedKoje,
                    rezervace = selectedRezervace,
                    includeLetterhead = includeLetterheadBg,
                    attachVop = attachVop,
                    signatureBitmap = sigBitmap,
                    stav = "Podepsána",
                    poznamka = poznamka,
                    existingId = loadedContractId,
                    existingCislo = loadedContractCislo
                ) { ok, _ ->
                    if (ok) {
                        Toast.makeText(context, "Podepsaná smlouva uložena do sekce Uložené", Toast.LENGTH_SHORT).show()
                    }
                }
                PdfGenerator.generateRentalContractPdf(
                    context = context,
                    data = signedData,
                    signatureBitmap = sigBitmap,
                    includeLetterhead = includeLetterheadBg,
                    attachVop = attachVop,
                    contractTemplate = contractTemplate,
                    vopTemplate = vopTemplate
                )
            }
        )
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Smlouvy & VOP") },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
                TabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Tab(
                        selected = selectedTabIndex == 0,
                        onClick = { selectedTabIndex = 0 },
                        modifier = Modifier.testTag("smlouvy_tab_contract"),
                        text = { Text("SMLOUVA", maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTabIndex == 1,
                        onClick = { selectedTabIndex = 1 },
                        modifier = Modifier.testTag("smlouvy_tab_vop"),
                        text = { Text("VOP", maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTabIndex == 2,
                        onClick = { selectedTabIndex = 2 },
                        modifier = Modifier.testTag("smlouvy_tab_saved"),
                        text = { Text("ULOŽENÉ (${savedContracts.size})", maxLines = 1) }
                    )
                }
            }
        }
    ) { paddingValues ->
        when (selectedTabIndex) {
            0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Template customization card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = if (contractTemplate.isCustomized()) "Vzor smlouvy: Upravený" else "Vzor smlouvy: Oficiální (2 strany)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Text všech článků a údajů pronajímatele lze kdykoliv upravit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            FilledTonalButton(
                                onClick = { showContractTemplateEditor = true },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("smlouvy_edit_contract_template_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Upravit vzor")
                            }
                        }
                    }

                    // Parameters & inline fields
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (loadedContractCislo.isNotBlank()) "Smlouva $loadedContractCislo" else "Nová nájemní smlouva",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (loadedContractId.isNotBlank()) {
                                    TextButton(onClick = {
                                        loadedContractId = ""
                                        loadedContractCislo = ""
                                        poznamka = ""
                                    }) {
                                        Text("Nový návrh")
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { kojeSearch = ""; showKojePicker = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("smlouvy_pick_koje_button"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = selectedKoje?.let { "Kóje: ${it.znaceni}" } ?: "Vybrat kóji",
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = { customerSearch = ""; showCustomerPicker = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("smlouvy_pick_customer_button"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = selectedRezervace?.jmeno?.ifBlank { "Zákazník" } ?: "Vybrat zákazníka",
                                        maxLines = 1
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = najemceJmeno,
                                onValueChange = { najemceJmeno = it },
                                label = { Text("Nájemce (jméno / firma)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = najemceAdresa,
                                onValueChange = { najemceAdresa = it },
                                label = { Text("Adresa nájemce") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = najemceTelefon,
                                    onValueChange = { najemceTelefon = it },
                                    label = { Text("Mobil") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = najemceIco,
                                    onValueChange = { najemceIco = it },
                                    label = { Text("IČO") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = najemceEmail,
                                onValueChange = { najemceEmail = it },
                                label = { Text("E-mail") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = dobaNajmu,
                                    onValueChange = { dobaNajmu = it },
                                    label = { Text("Doba nájmu") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.2f)
                                )
                                OutlinedTextField(
                                    value = cenaNajmu,
                                    onValueChange = { cenaNajmu = it },
                                    label = { Text("Nájemné") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = cipCislo,
                                    onValueChange = { cipCislo = it },
                                    label = { Text("ČIP číslo") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = cipPocetKs,
                                    onValueChange = { cipPocetKs = it },
                                    label = { Text("Čip ks") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.6f)
                                )
                                OutlinedTextField(
                                    value = kauce,
                                    onValueChange = { kauce = it },
                                    label = { Text("Kauce") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = poznamka,
                                onValueChange = { poznamka = it },
                                label = { Text("Interní poznámka ke smlouvě (volitelná)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Export & Save actions
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Uložení, podpis a export PDF",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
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
                                    modifier = Modifier.testTag("smlouvy_letterhead_switch")
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.14f))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable { attachVop = !attachVop }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = if (vopTemplate.isCustomized()) "Připojit upravené VOP" else "Připojit VOP při odesílání (+${VopDocument.PAGE_COUNT} stran)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "Přidá Všeobecné obchodní podmínky za 2stránkovou smlouvu",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                                    )
                                }
                                Switch(
                                    checked = attachVop,
                                    onCheckedChange = { attachVop = it },
                                    modifier = Modifier.testTag("smlouvy_attach_vop_switch")
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    if (currentContractData.najemceJmeno.isBlank()) {
                                        Toast.makeText(context, "Vyplňte jméno nájemce před uložením smlouvy.", Toast.LENGTH_SHORT).show()
                                        return@FilledTonalButton
                                    }
                                    viewModel.saveContractSnapshotFromData(
                                        data = currentContractData,
                                        koje = selectedKoje,
                                        rezervace = selectedRezervace,
                                        includeLetterhead = includeLetterheadBg,
                                        attachVop = attachVop,
                                        stav = if (loadedContractId.isNotBlank()) "Upravena" else "Uložena",
                                        poznamka = poznamka,
                                        existingId = loadedContractId,
                                        existingCislo = loadedContractCislo
                                    ) { ok, err ->
                                        Toast.makeText(
                                            context,
                                            if (ok) "Smlouva uložena do sekce ULOŽENÉ" else "Chyba uložení: ${err ?: ""}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        if (ok) selectedTabIndex = 2
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("smlouvy_save_only_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (loadedContractId.isNotBlank()) "Uložit změny smlouvy $loadedContractCislo" else "Uložit smlouvu do sekce Uložené")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val email = currentContractData.najemceEmail
                                        if (currentContractData.najemceJmeno.isNotBlank()) {
                                            viewModel.saveContractSnapshotFromData(
                                                data = currentContractData,
                                                koje = selectedKoje,
                                                rezervace = selectedRezervace,
                                                includeLetterhead = includeLetterheadBg,
                                                attachVop = attachVop,
                                                stav = "Odeslána",
                                                poznamka = poznamka,
                                                existingId = loadedContractId,
                                                existingCislo = loadedContractCislo
                                            ) { ok, savedId ->
                                                if (ok && !savedId.isNullOrBlank()) {
                                                    val savedDoc = viewModel.ulozeneSmlouvy.value.firstOrNull { it.id == savedId }
                                                    if (savedDoc != null) {
                                                        viewModel.recordSavedContractDispatch(savedDoc, "E-mail", email.ifBlank { currentContractData.najemceJmeno })
                                                    }
                                                }
                                            }
                                        }
                                        PdfGenerator.generateRentalContractPdf(
                                            context = context,
                                            data = currentContractData,
                                            signatureBitmap = null,
                                            includeLetterhead = includeLetterheadBg,
                                            attachVop = attachVop,
                                            contractTemplate = contractTemplate,
                                            vopTemplate = vopTemplate,
                                            deliveryMode = "email",
                                            recipientEmail = email,
                                            emailSubject = "Nájemní smlouva MiniSklady – ${currentContractData.oznaceniKontejneru}",
                                            messageBody = "Dobrý den,\n\nv příloze zasíláme nájemní smlouvu MiniSklady${if (attachVop) " včetně VOP" else ""}.\n\nS pozdravem\nmini SKLADY, s.r.o."
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0369A1)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("smlouvy_send_email_button"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("E-mail", maxLines = 1)
                                }

                                Button(
                                    onClick = {
                                        val phone = currentContractData.najemceTelefon
                                        if (currentContractData.najemceJmeno.isNotBlank()) {
                                            viewModel.saveContractSnapshotFromData(
                                                data = currentContractData,
                                                koje = selectedKoje,
                                                rezervace = selectedRezervace,
                                                includeLetterhead = includeLetterheadBg,
                                                attachVop = attachVop,
                                                stav = "Odeslána",
                                                poznamka = poznamka,
                                                existingId = loadedContractId,
                                                existingCislo = loadedContractCislo
                                            ) { ok, savedId ->
                                                if (ok && !savedId.isNullOrBlank()) {
                                                    val savedDoc = viewModel.ulozeneSmlouvy.value.firstOrNull { it.id == savedId }
                                                    if (savedDoc != null) {
                                                        viewModel.recordSavedContractDispatch(savedDoc, "WhatsApp", phone.ifBlank { currentContractData.najemceJmeno })
                                                    }
                                                }
                                            }
                                        }
                                        PdfGenerator.generateRentalContractPdf(
                                            context = context,
                                            data = currentContractData,
                                            signatureBitmap = null,
                                            includeLetterhead = includeLetterheadBg,
                                            attachVop = attachVop,
                                            contractTemplate = contractTemplate,
                                            vopTemplate = vopTemplate,
                                            deliveryMode = "whatsapp",
                                            recipientPhone = phone,
                                            messageBody = "Dobrý den, zasíláme nájemní smlouvu MiniSklady (${currentContractData.oznaceniKontejneru})."
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("smlouvy_send_whatsapp_button"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("WhatsApp", maxLines = 1)
                                }
                            }

                            Button(
                                onClick = { showSignatureDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("smlouvy_sign_send_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (attachVop) "Podepsat, uložit a odeslat + VOP" else "Podepsat, uložit a odeslat smlouvu")
                            }

                            OutlinedButton(
                                onClick = {
                                    if (currentContractData.najemceJmeno.isNotBlank()) {
                                        viewModel.saveContractSnapshotFromData(
                                            data = currentContractData,
                                            koje = selectedKoje,
                                            rezervace = selectedRezervace,
                                            includeLetterhead = includeLetterheadBg,
                                            attachVop = attachVop,
                                            stav = "Odeslána",
                                            poznamka = poznamka,
                                            existingId = loadedContractId,
                                            existingCislo = loadedContractCislo
                                        )
                                    }
                                    PdfGenerator.generateRentalContractPdf(
                                        context = context,
                                        data = currentContractData,
                                        signatureBitmap = null,
                                        includeLetterhead = includeLetterheadBg,
                                        attachVop = attachVop,
                                        contractTemplate = contractTemplate,
                                        vopTemplate = vopTemplate
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("smlouvy_send_pdf_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (attachVop) "Sdílet smlouvu + VOP (PDF)" else "Sdílet smlouvu (2 str. PDF)")
                            }
                        }
                    }
                }
            }

            1 -> {
                val filteredSections = remember(vopTemplate, vopSearch) {
                    val q = vopSearch.trim().lowercase()
                    if (q.isBlank()) {
                        vopTemplate.sections
                    } else {
                        vopTemplate.sections.filter { sec ->
                            sec.title.lowercase().contains(q) || sec.paragraphs.any { it.lowercase().contains(q) }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (vopTemplate.isCustomized()) "${vopTemplate.title} (Upravené)" else "${vopTemplate.title} (${VopDocument.PAGE_COUNT} stran)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "${vopTemplate.subtitle} • účinné od ${vopTemplate.effectiveDate} • ${vopTemplate.website}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = { showVopTemplateEditor = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("vop_edit_template_button"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Upravit VOP")
                                    }
                                    OutlinedButton(
                                        onClick = { PdfGenerator.generateStandaloneVopPdf(context, vopTemplate, share = false) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("vop_open_pdf_button"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Otevřít PDF")
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { PdfGenerator.generateStandaloneVopPdf(context, vopTemplate, share = true) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("vop_share_pdf_button"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Odeslat VOP")
                                    }
                                    Button(
                                        onClick = {
                                            attachVop = true
                                            selectedTabIndex = 0
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("vop_attach_and_return_button"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Připojit", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = vopSearch,
                            onValueChange = { vopSearch = it },
                            label = { Text("Hledat v textu VOP (kauce, čip, výpověď, pokuta...)") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    items(filteredSections, key = { it.id }) { section ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = section.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                section.paragraphs.forEach { p ->
                                    Text(
                                        text = p,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }

            else -> {
                val filteredSaved = remember(savedContracts, savedSearch) {
                    val q = savedSearch.trim().lowercase()
                    if (q.isBlank()) savedContracts
                    else savedContracts.filter {
                        it.cisloSmlouvy.lowercase().contains(q) ||
                            it.najemceJmeno.lowercase().contains(q) ||
                            it.kojeOznaceni.lowercase().contains(q) ||
                            it.stav.lowercase().contains(q)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = savedSearch,
                            onValueChange = { savedSearch = it },
                            label = { Text("Hledat uloženou smlouvu (číslo, nájemce, kóje...)") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("saved_contracts_search_field")
                        )
                    }

                    if (filteredSaved.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.BookmarkAdded,
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Zatím žádné uložené smlouvy",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Každá vytvořená, podepsaná nebo odeslaná smlouva se automaticky uloží do této sekce a synchronizuje s PC.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredSaved, key = { it.id }) { item ->
                            val badgeColor = when {
                                item.podepsano || item.stav.equals("Podepsána", ignoreCase = true) -> Color(0xFF15803D)
                                item.stav.equals("Odeslána", ignoreCase = true) -> Color(0xFF0369A1)
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("saved_contract_card_${item.id}"),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.cisloSmlouvy.ifBlank { "Smlouva" },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (item.attachVop) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "+ VOP",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Surface(
                                                color = badgeColor.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = item.stav,
                                                    color = badgeColor,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = item.najemceJmeno,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Kóje: ${item.kojeOznaceni} (${item.kojeTyp}) • Doba: ${item.dobaNajmu}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "Cena: ${item.cenaNajmu} • Kauce: ${item.kauce} • Datum: ${item.datumPodpisu}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!item.odeslanoKdy.isNullOrBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Default.MarkEmailRead, contentDescription = null, tint = Color(0xFF0369A1), modifier = Modifier.size(15.dp))
                                            Text(
                                                text = "Odesláno: ${item.odeslanoKdy} • ${item.odeslanoKanal.orEmpty()} (${item.odeslanoKam.orEmpty()})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF0369A1),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    if (!item.podepsanoKdy.isNullOrBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF15803D), modifier = Modifier.size(15.dp))
                                            Text(
                                                text = "Podepsáno: ${item.podepsanoKdy}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF15803D),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    if (!item.poznamka.isNullOrBlank()) {
                                        Text(
                                            text = "Poznámka: ${item.poznamka}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                loadedContractId = item.id
                                                loadedContractCislo = item.cisloSmlouvy
                                                selectedKoje = kojeList.firstOrNull { it.id == item.kojeId } ?: selectedKoje
                                                selectedRezervace = rezervaceList.firstOrNull { it.id == item.rezervaceId } ?: selectedRezervace
                                                najemceJmeno = item.najemceJmeno
                                                najemceAdresa = item.najemceAdresa.orEmpty()
                                                najemceIco = item.najemceIco.orEmpty()
                                                najemceTelefon = item.najemceTelefon.orEmpty()
                                                najemceEmail = item.najemceEmail.orEmpty()
                                                cipCislo = item.cipCislo.orEmpty()
                                                cipPocetKs = item.cipPocetKs.orEmpty().ifBlank { "1" }
                                                dobaNajmu = item.dobaNajmu
                                                cenaNajmu = item.cenaNajmu
                                                kauce = item.kauce
                                                includeLetterheadBg = item.includeLetterhead
                                                attachVop = item.attachVop
                                                poznamka = item.poznamka.orEmpty()
                                                selectedTabIndex = 0
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("Upravit", maxLines = 1)
                                        }
                                        Button(
                                            onClick = {
                                                val snapContractTpl = if (!item.vzorSmlouvyJson.isNullOrBlank()) {
                                                    EditableContractTemplate.fromJson(item.vzorSmlouvyJson)
                                                } else contractTemplate
                                                val snapVopTpl = if (!item.vzorVopJson.isNullOrBlank()) {
                                                    EditableVopTemplate.fromJson(item.vzorVopJson)
                                                } else vopTemplate
                                                val email = item.najemceEmail.orEmpty()
                                                viewModel.recordSavedContractDispatch(item, "E-mail", email.ifBlank { item.najemceJmeno })
                                                PdfGenerator.generateRentalContractPdf(
                                                    context = context,
                                                    data = item.toRentalContractData(),
                                                    signatureBitmap = PdfGenerator.base64ToBitmap(item.podpisBase64),
                                                    includeLetterhead = item.includeLetterhead,
                                                    attachVop = item.attachVop,
                                                    contractTemplate = snapContractTpl,
                                                    vopTemplate = snapVopTpl,
                                                    deliveryMode = "email",
                                                    recipientEmail = email,
                                                    emailSubject = "Nájemní smlouva ${item.cisloSmlouvy} – MiniSklady",
                                                    messageBody = "Dobrý den,\n\nv příloze zasíláme nájemní smlouvu ${item.cisloSmlouvy}${if (item.attachVop) " včetně VOP" else ""}.\n\nS pozdravem\nmini SKLADY, s.r.o."
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0369A1)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("E-mail", maxLines = 1)
                                        }
                                        Button(
                                            onClick = {
                                                val snapContractTpl = if (!item.vzorSmlouvyJson.isNullOrBlank()) {
                                                    EditableContractTemplate.fromJson(item.vzorSmlouvyJson)
                                                } else contractTemplate
                                                val snapVopTpl = if (!item.vzorVopJson.isNullOrBlank()) {
                                                    EditableVopTemplate.fromJson(item.vzorVopJson)
                                                } else vopTemplate
                                                val phone = item.najemceTelefon.orEmpty()
                                                viewModel.recordSavedContractDispatch(item, "WhatsApp", phone.ifBlank { item.najemceJmeno })
                                                PdfGenerator.generateRentalContractPdf(
                                                    context = context,
                                                    data = item.toRentalContractData(),
                                                    signatureBitmap = PdfGenerator.base64ToBitmap(item.podpisBase64),
                                                    includeLetterhead = item.includeLetterhead,
                                                    attachVop = item.attachVop,
                                                    contractTemplate = snapContractTpl,
                                                    vopTemplate = snapVopTpl,
                                                    deliveryMode = "whatsapp",
                                                    recipientPhone = phone,
                                                    messageBody = "Dobrý den, zasíláme nájemní smlouvu ${item.cisloSmlouvy} MiniSklady."
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("WA", maxLines = 1)
                                        }
                                        IconButton(
                                            onClick = {
                                                val snapContractTpl = if (!item.vzorSmlouvyJson.isNullOrBlank()) {
                                                    EditableContractTemplate.fromJson(item.vzorSmlouvyJson)
                                                } else contractTemplate
                                                val snapVopTpl = if (!item.vzorVopJson.isNullOrBlank()) {
                                                    EditableVopTemplate.fromJson(item.vzorVopJson)
                                                } else vopTemplate
                                                PdfGenerator.generateRentalContractPdf(
                                                    context = context,
                                                    data = item.toRentalContractData(),
                                                    signatureBitmap = PdfGenerator.base64ToBitmap(item.podpisBase64),
                                                    includeLetterhead = item.includeLetterhead,
                                                    attachVop = item.attachVop,
                                                    contractTemplate = snapContractTpl,
                                                    vopTemplate = snapVopTpl
                                                )
                                            },
                                            modifier = Modifier.testTag("pdf_saved_contract_${item.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.PictureAsPdf,
                                                contentDescription = "Náhled PDF",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = { contractToDelete = item },
                                            modifier = Modifier.testTag("delete_saved_contract_${item.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Smazat smlouvu",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}
