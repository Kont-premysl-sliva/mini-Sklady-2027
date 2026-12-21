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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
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
import com.example.data.Zakazka
import com.example.utils.OnlineSigningHelper
import com.example.utils.PdfGenerator
import com.example.utils.RentalContractData
import com.example.utils.VopDocument

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmlouvyScreen(
    viewModel: AppViewModel,
    initialKojeId: String? = null,
    onNavigateBack: () -> Unit,
    onSelectAgenda: (MainAgendaTab) -> Unit = {}
) {
    val context = LocalContext.current
    val kojeList by viewModel.vsechnyKoje.collectAsStateWithLifecycle()
    val rezervaceList by viewModel.vsechnyRezervace.collectAsStateWithLifecycle()
    val contractTemplate by viewModel.contractTemplate.collectAsStateWithLifecycle()
    val vopTemplate by viewModel.vopTemplate.collectAsStateWithLifecycle()
    val savedContracts by viewModel.ulozeneSmlouvy.collectAsStateWithLifecycle()
    val podpisyPronajimatele by viewModel.podpisyPronajimatele.collectAsStateWithLifecycle()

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
    var showLandlordManager by remember { mutableStateOf(false) }
    var showOnlineSigningDialog by remember { mutableStateOf(false) }
    var isCreatingOnlineLink by remember { mutableStateOf(false) }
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
        TwoStepDeleteDialog(
            itemTitle = "smlouvu ${item.cisloSmlouvy.ifBlank { item.id }}",
            detailText = "Chcete trvale odstranit uloženou smlouvu ${item.cisloSmlouvy} (${item.najemceJmeno} • ${item.kojeOznaceni}) z Firebase Firestore?",
            onConfirmDelete = {
                val target = item
                contractToDelete = null
                viewModel.deleteUlozenaSmlouva(target) { ok, err ->
                    Toast.makeText(
                        context,
                        if (ok) "Smlouva smazána" else "Chyba mazání: ${err ?: ""}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDismiss = { contractToDelete = null }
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
            title = { Text("Vybrat kóji") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactSearchBar(
                        query = kojeSearch,
                        onQueryChange = { kojeSearch = it },
                        testTag = "smlouvy_koje_picker_search"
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
                    CompactSearchBar(
                        query = customerSearch,
                        onQueryChange = { customerSearch = it },
                        testTag = "smlouvy_customer_picker_search"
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

    if (showLandlordManager) {
        LandlordSignatureManagerDialog(
            catalog = podpisyPronajimatele,
            onDismiss = { showLandlordManager = false },
            onSaveSigner = { signerId, jmeno, role, bitmap ->
                viewModel.saveLandlordSignerProfile(signerId, jmeno, role, bitmap) { ok, err ->
                    if (ok) {
                        Toast.makeText(context, "Podpis pronajímatele ($jmeno) uložen", Toast.LENGTH_SHORT).show()
                        showLandlordManager = false
                    } else {
                        Toast.makeText(context, "Chyba uložení podpisu: ${err ?: ""}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    if (showOnlineSigningDialog) {
        OnlineSigningDispatchDialog(
            customerName = currentContractData.najemceJmeno,
            kojeLabel = currentContractData.oznaceniKontejneru,
            priceLabel = currentContractData.cenaNajmu,
            phone = currentContractData.najemceTelefon,
            email = currentContractData.najemceEmail,
            catalog = podpisyPronajimatele,
            isSending = isCreatingOnlineLink,
            onSelectSigner = { viewModel.selectLandlordSigner(it) },
            onOpenLandlordManager = { showLandlordManager = true },
            onSendWhatsApp = { activeSigner ->
                if (currentContractData.najemceJmeno.isBlank()) {
                    Toast.makeText(context, "Vyplňte jméno nájemce před odesláním.", Toast.LENGTH_SHORT).show()
                    return@OnlineSigningDispatchDialog
                }
                isCreatingOnlineLink = true
                viewModel.createOnlineSigningRequest(
                    data = currentContractData,
                    koje = selectedKoje,
                    rezervace = selectedRezervace,
                    includeLetterhead = includeLetterheadBg,
                    attachVop = true,
                    existingContractId = loadedContractId,
                    existingContractCislo = loadedContractCislo,
                    poznamka = poznamka,
                    landlordSigner = activeSigner,
                    channelLabel = "Online podpis (WhatsApp)",
                    recipientLabel = currentContractData.najemceTelefon.ifBlank { currentContractData.najemceJmeno }
                ) { ok, url, _, savedSml, err ->
                    isCreatingOnlineLink = false
                    if (ok && !url.isNullOrBlank()) {
                        showOnlineSigningDialog = false
                        if (savedSml != null) {
                            loadedContractId = savedSml.id
                            loadedContractCislo = savedSml.cisloSmlouvy
                        }
                        val msg = OnlineSigningHelper.buildSigningMessage(
                            customerName = currentContractData.najemceJmeno,
                            contractNo = savedSml?.cisloSmlouvy.orEmpty().ifBlank { "Smlouva" },
                            kojeLabel = currentContractData.oznaceniKontejneru,
                            signingUrl = url
                        )
                        OnlineSigningHelper.sendLinkViaWhatsApp(context, currentContractData.najemceTelefon, msg)
                    } else {
                        Toast.makeText(context, "Chyba vytvoření odkazu: ${err ?: ""}", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onSendEmail = { activeSigner ->
                if (currentContractData.najemceJmeno.isBlank()) {
                    Toast.makeText(context, "Vyplňte jméno nájemce před odesláním.", Toast.LENGTH_SHORT).show()
                    return@OnlineSigningDispatchDialog
                }
                isCreatingOnlineLink = true
                viewModel.createOnlineSigningRequest(
                    data = currentContractData,
                    koje = selectedKoje,
                    rezervace = selectedRezervace,
                    includeLetterhead = includeLetterheadBg,
                    attachVop = true,
                    existingContractId = loadedContractId,
                    existingContractCislo = loadedContractCislo,
                    poznamka = poznamka,
                    landlordSigner = activeSigner,
                    channelLabel = "Online podpis (E-mail)",
                    recipientLabel = currentContractData.najemceEmail.ifBlank { currentContractData.najemceJmeno }
                ) { ok, url, _, savedSml, err ->
                    isCreatingOnlineLink = false
                    if (ok && !url.isNullOrBlank()) {
                        showOnlineSigningDialog = false
                        if (savedSml != null) {
                            loadedContractId = savedSml.id
                            loadedContractCislo = savedSml.cisloSmlouvy
                        }
                        val cNo = savedSml?.cisloSmlouvy.orEmpty().ifBlank { "Smlouva" }
                        val msg = OnlineSigningHelper.buildSigningMessage(
                            customerName = currentContractData.najemceJmeno,
                            contractNo = cNo,
                            kojeLabel = currentContractData.oznaceniKontejneru,
                            signingUrl = url
                        )
                        OnlineSigningHelper.sendLinkViaEmail(
                            context = context,
                            email = currentContractData.najemceEmail,
                            subject = "Nájemní smlouva MiniSklady k podpisu – $cNo",
                            body = msg
                        )
                    } else {
                        Toast.makeText(context, "Chyba vytvoření odkazu: ${err ?: ""}", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onCopyLink = { activeSigner ->
                if (currentContractData.najemceJmeno.isBlank()) {
                    Toast.makeText(context, "Vyplňte jméno nájemce před vytvořením odkazu.", Toast.LENGTH_SHORT).show()
                    return@OnlineSigningDispatchDialog
                }
                isCreatingOnlineLink = true
                viewModel.createOnlineSigningRequest(
                    data = currentContractData,
                    koje = selectedKoje,
                    rezervace = selectedRezervace,
                    includeLetterhead = includeLetterheadBg,
                    attachVop = true,
                    existingContractId = loadedContractId,
                    existingContractCislo = loadedContractCislo,
                    poznamka = poznamka,
                    landlordSigner = activeSigner,
                    channelLabel = "Online podpis (Odkaz)",
                    recipientLabel = currentContractData.najemceJmeno
                ) { ok, url, _, savedSml, err ->
                    isCreatingOnlineLink = false
                    if (ok && !url.isNullOrBlank()) {
                        showOnlineSigningDialog = false
                        if (savedSml != null) {
                            loadedContractId = savedSml.id
                            loadedContractCislo = savedSml.cisloSmlouvy
                        }
                        OnlineSigningHelper.copyToClipboard(context, "MiniSklady podpis", url)
                    } else {
                        Toast.makeText(context, "Chyba vytvoření odkazu: ${err ?: ""}", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = { showOnlineSigningDialog = false }
        )
    }

    if (showSignatureDialog) {
        val activeSigner = podpisyPronajimatele.activeSigner()
        SignatureDialog(
            telefon = currentContractData.najemceTelefon,
            tenantName = currentContractData.najemceJmeno,
            contractSummary = "Kóje ${currentContractData.oznaceniKontejneru} (${currentContractData.velikostKontejneru}) • Doba: ${currentContractData.dobaNajmu} • Nájemné: ${currentContractData.cenaNajmu} • Kauce: ${currentContractData.kauce}",
            landlordCatalog = podpisyPronajimatele,
            onSelectLandlordSigner = { viewModel.selectLandlordSigner(it) },
            onOpenLandlordManager = { showLandlordManager = true },
            onDismiss = { showSignatureDialog = false },
            onConfirm = { sigBitmap, smsCode ->
                showSignatureDialog = false
                val signedData = currentContractData.copy(smsCode = smsCode.trim())
                val signerNow = podpisyPronajimatele.activeSigner() ?: activeSigner
                val signedAt = Zakazka.nowShortDateTimeString()
                viewModel.saveContractSnapshotFromData(
                    data = signedData,
                    koje = selectedKoje,
                    rezervace = selectedRezervace,
                    includeLetterhead = includeLetterheadBg,
                    attachVop = attachVop,
                    signatureBitmap = sigBitmap,
                    landlordSignatureBase64 = signerNow?.podpisBase64,
                    landlordSignerName = signerNow?.displayLabel,
                    souhlasVop = true,
                    podpisStav = "podepsano",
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
                    landlordSignatureBitmap = PdfGenerator.base64ToBitmap(signerNow?.podpisBase64),
                    landlordSignerName = signerNow?.displayLabel.orEmpty(),
                    vopAccepted = true,
                    signedTimestamp = signedAt,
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
                TwoRowAgendaNavBar(
                    activeAgenda = MainAgendaTab.SMLOUVY,
                    subTabs = listOf("VZOR", "VOP", "ULOŽENÉ (${savedContracts.size})"),
                    selectedSubIndex = selectedTabIndex,
                    onSelectAgenda = onSelectAgenda,
                    onSelectSubTab = { selectedTabIndex = it }
                )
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

                    // Landlord signer profile selector (Přemysl / Vojta)
                    LandlordSignerSelectorCard(
                        catalog = podpisyPronajimatele,
                        onSelectSigner = { viewModel.selectLandlordSigner(it) },
                        onManageSignatures = { showLandlordManager = true }
                    )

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
                                text = "Online podpis, osobní podpis a export PDF",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )

                            Button(
                                onClick = { showOnlineSigningDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("smlouvy_online_signing_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Odeslat k online podpisu (Mobil → Mobil)")
                            }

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
                                        val activeSigner = podpisyPronajimatele.activeSigner()
                                        PdfGenerator.generateRentalContractPdf(
                                            context = context,
                                            data = currentContractData,
                                            signatureBitmap = null,
                                            landlordSignatureBitmap = PdfGenerator.base64ToBitmap(activeSigner?.podpisBase64),
                                            landlordSignerName = activeSigner?.displayLabel.orEmpty(),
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
                                    Text("E-mail PDF", maxLines = 1)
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
                                        val activeSigner = podpisyPronajimatele.activeSigner()
                                        PdfGenerator.generateRentalContractPdf(
                                            context = context,
                                            data = currentContractData,
                                            signatureBitmap = null,
                                            landlordSignatureBitmap = PdfGenerator.base64ToBitmap(activeSigner?.podpisBase64),
                                            landlordSignerName = activeSigner?.displayLabel.orEmpty(),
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
                                    Text("WA PDF", maxLines = 1)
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
                                Text(if (attachVop) "Podepsat osobně (Tablet / Mobil) + VOP" else "Podepsat osobně (Tablet / Mobil)")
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
                                    val activeSigner = podpisyPronajimatele.activeSigner()
                                    PdfGenerator.generateRentalContractPdf(
                                        context = context,
                                        data = currentContractData,
                                        signatureBitmap = null,
                                        landlordSignatureBitmap = PdfGenerator.base64ToBitmap(activeSigner?.podpisBase64),
                                        landlordSignerName = activeSigner?.displayLabel.orEmpty(),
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
                        CompactSearchBar(
                            query = vopSearch,
                            onQueryChange = { vopSearch = it },
                            testTag = "vop_search_field"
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
                        CompactSearchBar(
                            query = savedSearch,
                            onQueryChange = { savedSearch = it },
                            testTag = "saved_contracts_search_field"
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
                                item.podpisStav == "ceka" || item.stav.contains("Čeká", ignoreCase = true) -> Color(0xFFD97706)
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
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.cisloSmlouvy.ifBlank { "Smlouva" },
                                            style = MaterialTheme.typography.labelLarge.singleLineSpaced(),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (item.souhlasVop) {
                                                Surface(
                                                    color = Color(0xFF15803D).copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "VOP ✓",
                                                        color = Color(0xFF15803D),
                                                        style = MaterialTheme.typography.labelSmall.singleLineSpaced(),
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            } else if (item.attachVop) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "+ VOP",
                                                        style = MaterialTheme.typography.labelSmall.singleLineSpaced(),
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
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
                                                    style = MaterialTheme.typography.labelSmall.singleLineSpaced(),
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = item.najemceJmeno,
                                        style = MaterialTheme.typography.titleMedium.singleLineSpaced(),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Kóje: ${item.kojeOznaceni} (${item.kojeTyp}) • Doba: ${item.dobaNajmu}",
                                        style = MaterialTheme.typography.bodySmall.singleLineSpaced()
                                    )
                                    Text(
                                        text = "Cena: ${item.cenaNajmu} • Kauce: ${item.kauce} • Datum: ${item.datumPodpisu}",
                                        style = MaterialTheme.typography.bodySmall.singleLineSpaced(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!item.podepsalZaPronajimatele.isNullOrBlank()) {
                                        Text(
                                            text = "Za pronajímatele: ${item.podepsalZaPronajimatele}",
                                            style = MaterialTheme.typography.labelSmall.singleLineSpaced(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!item.odeslanoKdy.isNullOrBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Default.MarkEmailRead, contentDescription = null, tint = Color(0xFF0369A1), modifier = Modifier.size(14.dp))
                                            Text(
                                                text = "Odesláno: ${item.odeslanoKdy} • ${item.odeslanoKanal.orEmpty()} (${item.odeslanoKam.orEmpty()})",
                                                style = MaterialTheme.typography.labelSmall.singleLineSpaced(),
                                                color = Color(0xFF0369A1),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    if (!item.podepsanoKdy.isNullOrBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF15803D), modifier = Modifier.size(14.dp))
                                            Text(
                                                text = "Podepsáno: ${item.podepsanoKdy}",
                                                style = MaterialTheme.typography.labelSmall.singleLineSpaced(),
                                                color = Color(0xFF15803D),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    if (!item.podepsano && !item.podpisToken.isNullOrBlank()) {
                                        TextButton(
                                            onClick = {
                                                OnlineSigningHelper.copyToClipboard(
                                                    context,
                                                    "MiniSklady podpis",
                                                    OnlineSigningHelper.buildSigningUrl(item.podpisToken)
                                                )
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                            contentPadding = PaddingValues(horizontal = 4.dp)
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Zkopírovat odkaz k online podpisu")
                                        }
                                    }
                                    if (!item.poznamka.isNullOrBlank()) {
                                        Text(
                                            text = "Poznámka: ${item.poznamka}",
                                            style = MaterialTheme.typography.bodySmall.singleLineSpaced(),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    HorizontalDivider(modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                                                .weight(1.1f)
                                                .defaultMinSize(minHeight = 48.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 4.dp)
                                        ) {
                                            Text("UPRAVIT", maxLines = 1)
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
                                                    landlordSignatureBitmap = PdfGenerator.base64ToBitmap(item.podpisPronajimateleBase64),
                                                    landlordSignerName = item.podepsalZaPronajimatele.orEmpty(),
                                                    vopAccepted = item.souhlasVop,
                                                    signedTimestamp = item.podepsanoKdy.orEmpty(),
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
                                                .weight(1.1f)
                                                .defaultMinSize(minHeight = 48.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 4.dp)
                                        ) {
                                            Text("E-MAIL", maxLines = 1)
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
                                                    landlordSignatureBitmap = PdfGenerator.base64ToBitmap(item.podpisPronajimateleBase64),
                                                    landlordSignerName = item.podepsalZaPronajimatele.orEmpty(),
                                                    vopAccepted = item.souhlasVop,
                                                    signedTimestamp = item.podepsanoKdy.orEmpty(),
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
                                                .weight(0.8f)
                                                .defaultMinSize(minHeight = 48.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 4.dp)
                                        ) {
                                            Text("WA", maxLines = 1)
                                        }
                                        OutlinedButton(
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
                                                    landlordSignatureBitmap = PdfGenerator.base64ToBitmap(item.podpisPronajimateleBase64),
                                                    landlordSignerName = item.podepsalZaPronajimatele.orEmpty(),
                                                    vopAccepted = item.souhlasVop,
                                                    signedTimestamp = item.podepsanoKdy.orEmpty(),
                                                    includeLetterhead = item.includeLetterhead,
                                                    attachVop = item.attachVop,
                                                    contractTemplate = snapContractTpl,
                                                    vopTemplate = snapVopTpl
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(0.8f)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("pdf_saved_contract_${item.id}"),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 4.dp)
                                        ) {
                                            Text("PDF", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { contractToDelete = item },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                .testTag("delete_saved_contract_${item.id}"),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 4.dp)
                                        ) {
                                            Text("X", fontWeight = FontWeight.Black)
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
